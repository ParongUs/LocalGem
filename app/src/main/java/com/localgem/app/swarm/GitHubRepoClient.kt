package com.localgem.app.swarm

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GitHubRepoSummary(
    val fullName: String,       // "owner/repo"
    val defaultBranch: String,
    val isPrivate: Boolean,
    val description: String,
    val language: String
)

data class GitHubAuthResult(
    val username: String,
    val repos: List<GitHubRepoSummary>
)

data class GitHubRepoTreeSnapshot(
    val ownerRepo: String,
    val branch: String,
    val defaultBranch: String,
    val availableBranches: List<String>,
    val description: String,
    val language: String,
    val isPrivate: Boolean,
    val filePaths: List<String>
)

data class GitHubProposedFileEdit(
    val path: String,
    val content: String
)

data class GitHubPrResult(
    val branchName: String,
    val prUrl: String,
    val prNumber: Int,
    val committedFiles: List<String>
)

/**
 * Pure-Kotlin GitHub REST API v3 client so Swarm agents can work directly on off-device
 * GitHub repositories (public without a token, or private + branch/commit/PR with a PAT)
 * with 0 MB local git clone overhead on Android.
 */
class GitHubRepoClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun buildRequest(url: String, token: String?): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "LocalGem-Android/1.9")
        val cleanToken = token?.trim().orEmpty()
        if (cleanToken.isNotEmpty()) {
            builder.header("Authorization", "Bearer $cleanToken")
        }
        return builder
    }

    /**
     * Verifies a GitHub Personal Access Token (ghp_... / github_pat_...) and lists
     * up to 60 recently updated repositories accessible to the user.
     */
    suspend fun verifyTokenAndListRepos(token: String): Result<GitHubAuthResult> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("GitHub token boş olamaz."))
        }
        try {
            val userReq = buildRequest("$API_BASE/user", clean).get().build()
            val username = client.newCall(userReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(formatGitHubError(resp.code, body)))
                }
                JSONObject(body).optString("login").ifBlank { "github-user" }
            }

            val reposReq = buildRequest(
                "$API_BASE/user/repos?sort=updated&per_page=60&affiliation=owner,collaborator,organization_member",
                clean
            ).get().build()

            val repos = client.newCall(reposReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(formatGitHubError(resp.code, body)))
                }
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val full = obj.optString("full_name")
                        if (full.isBlank()) continue
                        add(
                            GitHubRepoSummary(
                                fullName = full,
                                defaultBranch = obj.optString("default_branch", "main").ifBlank { "main" },
                                isPrivate = obj.optBoolean("private", false),
                                description = obj.optString("description", "").takeIf { it != "null" }.orEmpty(),
                                language = obj.optString("language", "").takeIf { it != "null" }.orEmpty()
                            )
                        )
                    }
                }
            }
            Result.success(GitHubAuthResult(username = username, repos = repos))
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("GitHub bağlantısı kurulamadı: ${t.message ?: "Ağ hatası"}"))
        }
    }

    /**
     * Connects to any off-device GitHub repo ("owner/repo" or GitHub URL), fetches branches
     * and the recursive code file tree. Works without a token for public repositories!
     */
    suspend fun fetchRepoTree(
        repoInput: String,
        requestedBranch: String? = null,
        token: String? = null
    ): Result<GitHubRepoTreeSnapshot> = withContext(Dispatchers.IO) {
        val ownerRepo = parseOwnerRepo(repoInput)
            ?: return@withContext Result.failure(IllegalArgumentException("Geçersiz repo formatı. Örnek: sahip/repo veya https://github.com/sahip/repo"))

        try {
            val metaReq = buildRequest("$API_BASE/repos/$ownerRepo", token).get().build()
            val meta = client.newCall(metaReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(formatGitHubError(resp.code, body)))
                }
                JSONObject(body)
            }

            val defaultBranch = meta.optString("default_branch", "main").ifBlank { "main" }
            val activeBranch = requestedBranch?.trim()?.ifBlank { null } ?: defaultBranch
            val isPrivate = meta.optBoolean("private", false)
            val description = meta.optString("description", "").takeIf { it != "null" }.orEmpty()
            val language = meta.optString("language", "").takeIf { it != "null" }.orEmpty()

            // Fetch branch list (best-effort)
            val branches = runCatching {
                val brReq = buildRequest("$API_BASE/repos/$ownerRepo/branches?per_page=25", token).get().build()
                client.newCall(brReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use listOf(activeBranch)
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    buildList {
                        for (i in 0 until arr.length()) {
                            val name = arr.optJSONObject(i)?.optString("name").orEmpty()
                            if (name.isNotBlank()) add(name)
                        }
                    }.ifEmpty { listOf(activeBranch) }
                }
            }.getOrDefault(listOf(activeBranch))

            // Fetch recursive file tree
            val encodedBranch = encodePathSegments(activeBranch)
            val treeReq = buildRequest("$API_BASE/repos/$ownerRepo/git/trees/$encodedBranch?recursive=1", token).get().build()
            val filePaths = client.newCall(treeReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(formatGitHubError(resp.code, body)))
                }
                val root = JSONObject(body)
                val treeArr = root.optJSONArray("tree") ?: JSONArray()
                buildList {
                    for (i in 0 until treeArr.length()) {
                        val node = treeArr.optJSONObject(i) ?: continue
                        if (node.optString("type") != "blob") continue
                        val path = node.optString("path")
                        val size = node.optLong("size", 0L)
                        if (path.isNotBlank() && size <= MAX_SINGLE_FILE_BYTES && isTextCodePath(path)) {
                            add(path)
                        }
                    }
                }.sorted()
            }

            Result.success(
                GitHubRepoTreeSnapshot(
                    ownerRepo = ownerRepo,
                    branch = activeBranch,
                    defaultBranch = defaultBranch,
                    availableBranches = (listOf(activeBranch) + branches).distinct(),
                    description = description,
                    language = language,
                    isPrivate = isPrivate,
                    filePaths = filePaths
                )
            )
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Repo ağacı okunamadı: ${t.message ?: "Ağ hatası"}"))
        }
    }

    /**
     * Downloads remote text/code files via GitHub Contents API with strict size budgets
     * so free-tier and local LLMs receive clean, sharp context.
     */
    suspend fun fetchFileContents(
        ownerRepo: String,
        branch: String,
        paths: List<String>,
        token: String? = null,
        maxTotalChars: Int = 44_000
    ): LinkedHashMap<String, String> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, String>()
        var totalChars = 0
        for (path in paths.distinct().take(12)) {
            if (totalChars >= maxTotalChars) break
            val encodedPath = encodePathSegments(path)
            val encodedRef = URLEncoder.encode(branch, "UTF-8")
            val url = "$API_BASE/repos/$ownerRepo/contents/$encodedPath?ref=$encodedRef"
            val text = runCatching {
                val req = buildRequest(url, token).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val encoding = obj.optString("encoding")
                    val rawContent = obj.optString("content")
                    if (encoding == "base64" && rawContent.isNotBlank()) {
                        val cleaned = rawContent.replace("\n", "").replace("\r", "")
                        String(Base64.decode(cleaned, Base64.DEFAULT), Charsets.UTF_8)
                    } else null
                }
            }.getOrNull() ?: continue

            val remaining = (maxTotalChars - totalChars).coerceAtLeast(1000)
            val capped = if (text.length > MAX_CHARS_PER_FILE || text.length > remaining) {
                val limit = minOf(MAX_CHARS_PER_FILE, remaining)
                text.take(limit) + "\n// ... [truncated for Swarm context]"
            } else {
                text
            }
            result[path] = capped
            totalChars += capped.length
        }
        result
    }

    /**
     * Creates a new safe feature branch from [baseBranch], commits every file edit via
     * GitHub Contents API, and opens a Pull Request against [baseBranch].
     */
    suspend fun commitEditsAndCreatePr(
        ownerRepo: String,
        baseBranch: String,
        newBranch: String,
        commitMessage: String,
        prTitle: String,
        prBody: String,
        edits: List<GitHubProposedFileEdit>,
        token: String
    ): Result<GitHubPrResult> = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Branch ve PR göndermek için GitHub Token bağlayın."))
        }
        if (edits.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Gönderilecek dosya değişikliği bulunamadı."))
        }
        val safeBranch = sanitizeBranchName(newBranch)

        try {
            // 1. Resolve base branch HEAD SHA
            val baseRefReq = buildRequest(
                "$API_BASE/repos/$ownerRepo/git/ref/heads/${encodePathSegments(baseBranch)}",
                cleanToken
            ).get().build()
            val baseSha = client.newCall(baseRefReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Base branch okunamadı: ${formatGitHubError(resp.code, body)}"))
                }
                JSONObject(body).getJSONObject("object").getString("sha")
            }

            // 2. Create new branch ref (fails gracefully if already exists -> append random suffix)
            var activeBranch = safeBranch
            val createRefPayload = JSONObject()
                .put("ref", "refs/heads/$activeBranch")
                .put("sha", baseSha)
            val createRefReq = buildRequest("$API_BASE/repos/$ownerRepo/git/refs", cleanToken)
                .post(createRefPayload.toString().toRequestBody(JSON_MEDIA))
                .build()
            val refCreated = client.newCall(createRefReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    true
                } else if (resp.code == 422) {
                    // Branch already exists -> create unique suffix
                    activeBranch = "$safeBranch-${(System.currentTimeMillis() % 10000)}"
                    false
                } else {
                    val body = resp.body?.string().orEmpty()
                    return@withContext Result.failure(IllegalStateException("Branch oluşturulamadı: ${formatGitHubError(resp.code, body)}"))
                }
            }
            if (!refCreated) {
                val retryPayload = JSONObject()
                    .put("ref", "refs/heads/$activeBranch")
                    .put("sha", baseSha)
                val retryReq = buildRequest("$API_BASE/repos/$ownerRepo/git/refs", cleanToken)
                    .post(retryPayload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(retryReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        return@withContext Result.failure(IllegalStateException("Branch oluşturulamadı: ${formatGitHubError(resp.code, body)}"))
                    }
                }
            }

            // 3. Commit each file via PUT /repos/{owner}/{repo}/contents/{path}
            val committedPaths = mutableListOf<String>()
            for (edit in edits) {
                val normalizedPath = edit.path.trim().trimStart('/')
                if (normalizedPath.isBlank() || ".." in normalizedPath) continue
                val encodedPath = encodePathSegments(normalizedPath)
                val encodedBranchRef = URLEncoder.encode(activeBranch, "UTF-8")

                // Check if file already exists to obtain its current blob SHA
                val existingSha = runCatching {
                    val getReq = buildRequest(
                        "$API_BASE/repos/$ownerRepo/contents/$encodedPath?ref=$encodedBranchRef",
                        cleanToken
                    ).get().build()
                    client.newCall(getReq).execute().use { resp ->
                        if (resp.isSuccessful) JSONObject(resp.body?.string().orEmpty()).optString("sha").ifBlank { null }
                        else null
                    }
                }.getOrNull()

                val base64Content = Base64.encodeToString(edit.content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                val putPayload = JSONObject()
                    .put("message", "$commitMessage ($normalizedPath)")
                    .put("content", base64Content)
                    .put("branch", activeBranch)
                if (existingSha != null) {
                    putPayload.put("sha", existingSha)
                }

                val putReq = buildRequest("$API_BASE/repos/$ownerRepo/contents/$encodedPath", cleanToken)
                    .put(putPayload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(putReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Dosya commit edilemedi ($normalizedPath): ${formatGitHubError(resp.code, body)}")
                        )
                    }
                }
                committedPaths.add(normalizedPath)
            }

            if (committedPaths.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Hiçbir geçerli dosya commit edilemedi."))
            }

            // 4. Open Pull Request against baseBranch
            val prPayload = JSONObject()
                .put("title", prTitle.trim().ifBlank { "🐝 LocalGem Swarm: $commitMessage" })
                .put("body", prBody)
                .put("head", activeBranch)
                .put("base", baseBranch)
            val prReq = buildRequest("$API_BASE/repos/$ownerRepo/pulls", cleanToken)
                .post(prPayload.toString().toRequestBody(JSON_MEDIA))
                .build()
            val (prUrl, prNumber) = client.newCall(prReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Commitler '$activeBranch' dalına gönderildi ancak PR açılamadı: ${formatGitHubError(resp.code, body)}")
                    )
                }
                val json = JSONObject(body)
                json.optString("html_url") to json.optInt("number", 0)
            }

            Result.success(
                GitHubPrResult(
                    branchName = activeBranch,
                    prUrl = prUrl,
                    prNumber = prNumber,
                    committedFiles = committedPaths
                )
            )
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("GitHub PR gönderilemedi: ${t.message ?: "Ağ hatası"}"))
        }
    }

    companion object {
        private const val API_BASE = "https://api.github.com"
        private const val MAX_SINGLE_FILE_BYTES = 250_000L
        private const val MAX_CHARS_PER_FILE = 12_000
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        private val IGNORED_DIR_PREFIXES = listOf(
            ".git/", "node_modules/", "build/", "dist/", "target/", ".gradle/",
            "__pycache__/", ".venv/", "venv/", ".idea/", "vendor/"
        )

        private val BINARY_EXTENSIONS = setOf(
            "png", "jpg", "jpeg", "gif", "webp", "ico", "bmp", "svgz",
            "mp3", "mp4", "wav", "ogg", "mov", "avi", "mkv",
            "zip", "tar", "gz", "7z", "rar", "jar", "aar", "apk", "aab",
            "so", "dll", "exe", "bin", "o", "a", "class", "dex",
            "pdf", "ttf", "otf", "woff", "woff2", "gguf", "safetensors", "ckpt", "pt", "onnx"
        )

        /**
         * Parses either "owner/repo" or "https://github.com/owner/repo(.git|/tree/branch)" into "owner/repo".
         */
        fun parseOwnerRepo(input: String): String? {
            val trimmed = input.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .removePrefix("github.com/")
                .removeSuffix(".git")
                .trim('/')
            val parts = trimmed.split("/").filter { it.isNotBlank() }
            if (parts.size < 2) return null
            val owner = parts[0]
            val repo = parts[1].removeSuffix(".git")
            val validRegex = Regex("^[A-Za-z0-9._-]+$")
            if (!validRegex.matches(owner) || !validRegex.matches(repo)) return null
            return "$owner/$repo"
        }

        fun isTextCodePath(path: String): Boolean {
            val lower = path.lowercase()
            if (IGNORED_DIR_PREFIXES.any { lower.startsWith(it) || "/$it" in lower }) return false
            val fileName = lower.substringAfterLast('/')
            if (fileName == "package-lock.json" || fileName == "yarn.lock" || fileName == "pnpm-lock.yaml") return false
            val ext = fileName.substringAfterLast('.', "")
            if (ext.isNotEmpty() && ext in BINARY_EXTENSIONS) return false
            return true
        }

        /**
         * Automatically selects the most relevant files from a remote GitHub repo tree
         * based on keywords in the user's Swarm prompt plus core project entry points.
         */
        fun selectRelevantFiles(
            filePaths: List<String>,
            taskPrompt: String,
            maxFiles: Int = 8
        ): List<String> {
            if (filePaths.isEmpty()) return emptyList()
            val keywords = taskPrompt.lowercase()
                .split(Regex("[^a-z0-9_./-]+"))
                .filter { it.length >= 3 }
                .distinct()

            val scored = filePaths.map { path ->
                val lower = path.lowercase()
                val fileName = lower.substringAfterLast('/')
                var score = 0
                for (kw in keywords) {
                    if (lower == kw || fileName == kw) score += 80
                    else if (fileName.contains(kw)) score += 35
                    else if (lower.contains(kw)) score += 18
                }
                // Give small priority to root docs & build manifests so Swarm understands the stack
                when (fileName) {
                    "readme.md" -> score += 14
                    "package.json", "build.gradle.kts", "build.gradle", "pyproject.toml", "cargo.toml", "go.mod", "pom.xml" -> score += 12
                    "main.kt", "mainactivity.kt", "app.tsx", "index.ts", "main.py", "main.rs", "main.go" -> score += 8
                }
                // Slightly prefer shallower files when tied
                val depthPenalty = lower.count { it == '/' }
                path to (score * 10 - depthPenalty)
            }
            return scored
                .sortedByDescending { it.second }
                .take(maxFiles)
                .map { it.first }
        }

        /**
         * Formats the remote GitHub repository tree + fetched source files into a structured
         * context block for all Swarm workers and the Coordinator.
         */
        fun buildRepoContextBlock(
            ownerRepo: String,
            branch: String,
            allPaths: List<String>,
            fileContents: Map<String, String>,
            isEnglish: Boolean
        ): String {
            val sb = StringBuilder()
            sb.append(
                if (isEnglish) "### REMOTE GITHUB REPOSITORY CONTEXT (OFF-DEVICE WORKSPACE)\n"
                else "### UZAK GITHUB REPO BAĞLAMI (CİHAZ DIŞI ÇALIŞMA ALANI)\n"
            )
            sb.append("Repository: `https://github.com/$ownerRepo` (branch: `$branch`)\n")
            sb.append("Total indexed code files: ${allPaths.size}\n\n")

            sb.append(if (isEnglish) "#### Repository File Tree (Sample)\n```\n" else "#### Repo Dosya Ağacı (Özet)\n```\n")
            allPaths.take(120).forEach { sb.append(it).append("\n") }
            if (allPaths.size > 120) {
                sb.append("... (+${allPaths.size - 120} more files)\n")
            }
            sb.append("```\n")

            if (fileContents.isNotEmpty()) {
                sb.append(if (isEnglish) "\n#### Fetched Remote Files\n" else "\n#### Okunan Uzak Repo Dosyaları\n")
                fileContents.forEach { (path, content) ->
                    sb.append("\n--- FILE: `$path` ---\n```\n")
                    sb.append(content.trimEnd()).append("\n```\n")
                }
            }

            sb.append(
                if (isEnglish) {
                    "\n#### Remote Edit Format\nWhen creating or updating files in this repository, output each complete file inside a fenced block tagged with `file:<relative/path>` like:\n```file:src/example.kt\n// full file content\n```\nThis allows the user to push your changes as a GitHub Branch & Pull Request in 1 tap."
                } else {
                    "\n#### Uzak Repo Düzenleme Formatı\nBu repoda dosya oluştururken veya güncellerken, her dosyanın tam içeriğini `file:<goreli/yol>` etiketli kod bloğu içinde ver:\n```file:src/example.kt\n// tam dosya içeriği\n```\nBöylece kullanıcı değişikliklerini tek tıkla GitHub Branch + Pull Request olarak gönderebilir."
                }
            )
            return sb.toString()
        }

        /**
         * Extracts all ```file:path/to/File.ext ... ``` blocks emitted by Swarm agents.
         * Later blocks for the same path overwrite earlier ones so Coordinator's final version wins.
         */
        fun parseProposedFileEdits(markdown: String): List<GitHubProposedFileEdit> {
            if (markdown.isBlank()) return emptyList()
            val regex = Regex("```file:([^\\r\\n`]+)\\r?\\n([\\s\\S]*?)```")
            val byPath = LinkedHashMap<String, String>()
            regex.findAll(markdown).forEach { match ->
                val rawPath = match.groupValues[1].trim().trimStart('/').trim('`', '"', '\'')
                val content = match.groupValues[2]
                if (rawPath.isNotBlank() && ".." !in rawPath && !rawPath.startsWith("http")) {
                    byPath[rawPath] = content
                }
            }
            return byPath.entries.map { GitHubProposedFileEdit(path = it.key, content = it.value) }
        }

        fun sanitizeBranchName(raw: String): String {
            val cleaned = raw.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9/_-]+"), "-")
                .replace(Regex("-{2,}"), "-")
                .trim('-', '/', '.')
            return cleaned.ifBlank { "swarm/update-${System.currentTimeMillis() / 1000}" }
        }

        private fun encodePathSegments(path: String): String {
            return path.split("/").joinToString("/") { seg ->
                URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
            }
        }

        private fun formatGitHubError(code: Int, body: String): String {
            val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
            return when (code) {
                401 -> "GitHub HTTP 401: Token geçersiz veya süresi dolmuş. Yeni bir PAT (repo izniyle) girin."
                403 -> "GitHub HTTP 403: İzin yetersiz veya rate-limit aşıldı (${msg.ifBlank { "repo iznini kontrol edin" }})."
                404 -> "GitHub HTTP 404: Repo veya branch bulunamadı (özel repo ise GitHub Token bağlayın)."
                422 -> "GitHub HTTP 422: İşlem doğrulanamadı (${msg.ifBlank { "geçersiz istek" }})."
                else -> "GitHub HTTP $code: ${msg.ifBlank { body.take(180) }}"
            }
        }
    }
}
