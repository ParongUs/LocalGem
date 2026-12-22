package com.localgem.app.web

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class WebAccessMode(val labelTr: String, val shortTr: String) {
    AUTO("Otomatik (Gerektiğinde)", "Oto"),
    ALWAYS("Her Zaman İnternet", "Açık"),
    OFF("Çevrimdışı (Kapalı)", "Kapalı");

    fun next(): WebAccessMode = when (this) {
        AUTO -> ALWAYS
        ALWAYS -> OFF
        OFF -> AUTO
    }
}

data class WebSource(
    val title: String,
    val url: String,
    val snippet: String
)

data class WebResearchResult(
    val query: String,
    val sources: List<WebSource>,
    val contextBlock: String
)

/**
 * Zero-API-key, mobile-friendly Internet Research Engine for both Local GGUF and Cloud API models.
 *
 * Capabilities:
 * 1. Auto-detects when a Turkish or English prompt requires fresh web info or contains a URL.
 * 2. Directly reads pasted http(s):// webpages (strips HTML/scripts/nav cleanly).
 * 3. Performs free live web search via DuckDuckGo HTML endpoint + Wikipedia (TR/EN) fallback.
 * 4. Caps injected context size specifically for Mi 13 Pro local GGUF context windows vs Cloud APIs.
 */
class WebResearchEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun researchForPrompt(
        userPrompt: String,
        mode: WebAccessMode,
        isCloudApi: Boolean
    ): WebResearchResult? = withContext(Dispatchers.IO) {
        if (mode == WebAccessMode.OFF) return@withContext null

        val urls = extractUrls(userPrompt)
        val needsSearch = when (mode) {
            WebAccessMode.ALWAYS -> true
            WebAccessMode.AUTO -> urls.isNotEmpty() || shouldSearchWeb(userPrompt)
            WebAccessMode.OFF -> false
        }
        if (!needsSearch) return@withContext null

        val maxContextChars = if (isCloudApi) 5500 else 2200
        val maxSources = if (isCloudApi) 5 else 4
        val sources = mutableListOf<WebSource>()

        // 1. If the user pasted explicit URL(s), read them directly!
        for (url in urls.take(2)) {
            val page = fetchWebPage(url, maxChars = if (isCloudApi) 3200 else 1500)
            if (page != null) {
                sources.add(page)
            }
        }

        // 2. Run live web search if prompt isn't purely a URL or if more info needed
        val cleanQuery = buildSearchQuery(userPrompt)
        if (cleanQuery.length >= 2 && (urls.isEmpty() || sources.isEmpty())) {
            val ddgResults = searchDuckDuckGo(cleanQuery, limit = maxSources)
            sources.addAll(ddgResults)

            // Enrich or fallback with Turkish & English Wikipedia API if DDG yielded < 2 results
            if (sources.size < 2) {
                val wikiTr = searchWikipedia(cleanQuery, lang = "tr", limit = 2)
                sources.addAll(wikiTr)
            }
            if (sources.isEmpty()) {
                val wikiEn = searchWikipedia(cleanQuery, lang = "en", limit = 2)
                sources.addAll(wikiEn)
            }

            // If we have a top search result with a short snippet and we're on Cloud API, enrich from #1 page
            if (isCloudApi && sources.isNotEmpty() && urls.isEmpty()) {
                val top = sources.first()
                if (top.snippet.length < 220 && top.url.startsWith("http")) {
                    val fetched = fetchWebPage(top.url, maxChars = 1600)
                    if (fetched != null && fetched.snippet.length > top.snippet.length) {
                        sources[0] = top.copy(snippet = fetched.snippet)
                    }
                }
            }
        }

        val distinctSources = sources.distinctBy { it.url }.take(maxSources)
        if (distinctSources.isEmpty()) return@withContext null

        val contextBlock = formatWebContext(
            query = cleanQuery.ifBlank { urls.firstOrNull().orEmpty() },
            sources = distinctSources,
            maxChars = maxContextChars
        )
        WebResearchResult(
            query = cleanQuery,
            sources = distinctSources,
            contextBlock = contextBlock
        )
    }

    private fun searchDuckDuckGo(query: String, limit: Int): List<WebSource> {
        return try {
            val body = FormBody.Builder()
                .add("q", query)
                .add("kl", "tr-tr")
                .build()
            val req = Request.Builder()
                .url("https://html.duckduckgo.com/html/")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36")
                .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
                .post(body)
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = resp.body?.string().orEmpty()
                parseDuckDuckGoHtml(html, limit)
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun searchWikipedia(query: String, lang: String, limit: Int): List<WebSource> {
        return try {
            val enc = URLEncoder.encode(query, "UTF-8")
            val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$enc&srlimit=$limit&format=json&utf8=1"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "LocalGem-Android/1.2")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = JSONObject(resp.body?.string().orEmpty())
                val arr = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
                val out = mutableListOf<WebSource>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val title = item.optString("title").trim()
                    val snippet = stripHtml(item.optString("snippet"))
                    if (title.isNotBlank() && snippet.isNotBlank()) {
                        val pageUrl = "https://$lang.wikipedia.org/wiki/${URLEncoder.encode(title.replace(' ', '_'), "UTF-8")}"
                        out.add(WebSource(title = "$title (Wikipedia)", url = pageUrl, snippet = snippet))
                    }
                }
                out
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun fetchWebPage(url: String, maxChars: Int): WebSource? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string()?.take(180_000) ?: return null
                val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(raw)?.groupValues?.getOrNull(1)?.let { decodeEntities(stripHtml(it)) }
                    ?.take(100)
                    ?.ifBlank { url }
                    ?: url
                val text = extractReadableTextFromHtml(raw).take(maxChars)
                if (text.length < 40) return null
                WebSource(title = title, url = url, snippet = text)
            }
        } catch (_: Throwable) {
            null
        }
    }

    companion object {
        private val urlRegex = Regex("""https?://[^\s<>"{}|\\^`\[\]]+""", RegexOption.IGNORE_CASE)

        private val webTriggerKeywords = listOf(
            // Turkish real-time & search triggers
            "bugün", "dün", "yarın", "güncel", "son dakika", "haber", "haberler",
            "dolar", "euro", "sterlin", "altın", "gram altın", "borsa", "bist", "bitcoin", "btc", "eth", "kripto",
            "hava durumu", "sıcaklık kaç", "maç", "skor", "puan durumu", "kim kazandı",
            "fiyatı", "fiyatları", "kaç tl", "ne kadar", "en son", "yeni sürüm", "çıktı mı",
            "internette", "internetten", "webde", "webden", "araştır", "google", "sitesi", "linki",
            "2025", "2026", "2027", "şimdi", "şu an", "deprem", "vizyonda",
            // English real-time & search triggers
            "today", "latest", "current", "news", "weather", "price", "stock", "crypto",
            "search the web", "look up", "browse", "release notes", "who won", "score"
        )

        fun extractUrls(text: String): List<String> {
            return urlRegex.findAll(text)
                .map { it.value.trimEnd('.', ',', ')', ']', ';') }
                .distinct()
                .toList()
        }

        fun shouldSearchWeb(prompt: String): Boolean {
            if (extractUrls(prompt).isNotEmpty()) return true
            val lower = prompt.lowercase(Locale("tr", "TR"))
            return webTriggerKeywords.any { lower.contains(it) }
        }

        fun buildSearchQuery(prompt: String): String {
            return prompt
                .replace(urlRegex, " ")
                .replace(Regex("""\b(internette ara|internetten bak|webde ara|araştırıp söyle|lütfen)\b""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(180)
        }

        /**
         * Pure parser for DuckDuckGo HTML search page.
         */
        fun parseDuckDuckGoHtml(html: String, limit: Int = 5): List<WebSource> {
            if (html.isBlank()) return emptyList()
            val results = mutableListOf<WebSource>()

            // Match result blocks containing result__a (title+href) and optional result__snippet
            val linkRegex = Regex(
                """<a[^>]*class="[^"]*result__a[^"]*"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            val snippetRegex = Regex(
                """class="[^"]*result__snippet[^"]*"[^>]*>(.*?)</(?:a|div|span)>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )

            val linkMatches = linkRegex.findAll(html).toList()
            val snippetMatches = snippetRegex.findAll(html).toList()

            for (i in linkMatches.indices) {
                if (results.size >= limit) break
                val m = linkMatches[i]
                val rawHref = decodeEntities(m.groupValues[1])
                val cleanUrl = unwrapDdgRedirectUrl(rawHref)
                if (!cleanUrl.startsWith("http")) continue
                if (cleanUrl.contains("duckduckgo.com/y.js")) continue // skip ads

                val title = decodeEntities(stripHtml(m.groupValues[2])).trim()
                val snippet = snippetMatches.getOrNull(i)?.groupValues?.getOrNull(1)
                    ?.let { decodeEntities(stripHtml(it)).trim() }
                    .orEmpty()

                if (title.isNotBlank()) {
                    results.add(WebSource(title = title, url = cleanUrl, snippet = snippet))
                }
            }
            return results
        }

        fun unwrapDdgRedirectUrl(rawUrl: String): String {
            val uddgMatch = Regex("""[?&]uddg=([^&]+)""").find(rawUrl)
            if (uddgMatch != null) {
                return runCatching { URLDecoder.decode(uddgMatch.groupValues[1], "UTF-8") }
                    .getOrDefault(rawUrl)
            }
            return if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
        }

        fun extractReadableTextFromHtml(html: String): String {
            var cleaned = html
            cleaned = cleaned.replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            cleaned = cleaned.replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            cleaned = cleaned.replace(Regex("<noscript[^>]*>.*?</noscript>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            cleaned = cleaned.replace(Regex("<(nav|header|footer|aside)[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            cleaned = stripHtml(cleaned)
            return decodeEntities(cleaned)
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun stripHtml(input: String): String =
            input.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()

        fun decodeEntities(input: String): String = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")

        fun formatWebContext(query: String, sources: List<WebSource>, maxChars: Int): String {
            val today = SimpleDateFormat("d MMMM yyyy", Locale("tr", "TR")).format(Date())
            val sb = StringBuilder()
            sb.appendLine("[CANLI İNTERNET ARAMA SONUÇLARI — Tarih: $today | Sorgu: $query]")
            sources.forEachIndexed { idx, src ->
                val entry = "[${idx + 1}] ${src.title} (${src.url})\n${src.snippet}\n"
                if (sb.length + entry.length <= maxChars) {
                    sb.append(entry)
                } else {
                    val remaining = (maxChars - sb.length).coerceAtLeast(0)
                    if (remaining > 80) {
                        sb.append(entry.take(remaining)).append("…\n")
                    }
                }
            }
            sb.appendLine("[TALİMAT: Yukarıdaki güncel web bilgilerini kullanarak kullanıcının sorusunu doğru ve net yanıtla, ilgili kaynakları [1], [2] şeklinde belirt.]")
            return sb.toString()
        }

        fun serializeSources(sources: List<WebSource>): String {
            val arr = JSONArray()
            sources.forEach { s ->
                arr.put(
                    JSONObject()
                        .put("title", s.title)
                        .put("url", s.url)
                        .put("snippet", s.snippet.take(180))
                )
            }
            return arr.toString()
        }

        fun deserializeSources(json: String?): List<WebSource> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val url = o.optString("url")
                        if (url.startsWith("http")) {
                            add(
                                WebSource(
                                    title = o.optString("title").ifBlank { url },
                                    url = url,
                                    snippet = o.optString("snippet")
                                )
                            )
                        }
                    }
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }
}
