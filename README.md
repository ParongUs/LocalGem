# LocalGem — Xiaomi 13 Pro Yerel AI Uygulaması

Xiaomi 13 Pro (**12 GB LPDDR5X RAM**, **Snapdragon 8 Gen 2**, **HyperOS / Temp Root**) için özel olarak geliştirilmiş, Gemini arayüzlü, çökme ve ısınma korumalı yerel yapay zeka (GGUF / `llama.cpp`) Android uygulaması.

## Öne Çıkan Özellikler
- **İzole Motor Süreci (`:llm_engine`):** `llama.cpp` + ARMv9/KleidiAI motoru ayrı bir Android sürecinde çalışır. Olası OOM durumunda HyperOS Sistem Arayüzü (SystemUI) ve sohbet arayüzü asla çökmez.
- **12 GB RAM & HyperOS Koruma Bekçisi:** Sistem Arayüzü için varsayılan 2.8 GB dokunulmaz rezerv, `LLAMA_LOAD_MODE_MMAP` + `LLAMA_LAZY_MODE_AUTO` (asla `mlock` yok), `Q8_0` KV cache sıkıştırması, Flash Attention ve otomatik boşaltma.
- **Termal Koruma:** Snapdragon 8 Gen 2 için dinamik çekirdek kısma (4 çekirdek varsayılan) ve sıcaklık eşiklerinde soğutma beklemesi.
- **Güvenli Temp-Root Yardımcısı:** Sistem dosyalarına dokunmadan yalnızca çalışma anında `:llm_engine` için `oom_score_adj=+350` ve isteğe bağlı `drop_caches` desteği.
- **Gemini Tarzı Arayüz:** Koyu/açık tema, canlı boş RAM & sıcaklık göstergesi, sohbet geçmişi, kod blokları ve Qwen3 / DeepSeek-R1 açılır `<think>` kartları.
- **Otomatik Yönlendirme (Auto-Router):** Türkçe/İngilizce soruya ve anlık sıcaklık/RAM durumuna göre en uygun AI'yi sıfır ek RAM ile seçer.
- **AI Lakapları & Kişilik Klonlama:** Her modele özel lakap, emoji, sistem istemi ve uzmanlık kategorisi atama; aynı `.gguf` dosyasıyla 0 MB ek alan harcayarak birden fazla lakaplı AI oluşturma.
- **Doğrulanmış Sansürsüz GGUF Kataloğu:** Mi 13 Pro 12 GB RAM'e uygun (2.2 GB – 4.9 GB) hazır Hugging Face linkleri + kaldığı yerden devam eden indirici + özel URL / yerel `.gguf` içe aktarma.

## Kurulum (Hazır APK)
**Releases** bölümünden `LocalGem-mi13pro-arm64.apk` dosyasını telefonunuza indirip kurun.

## Kaynaktan Derleme
```bash
git clone https://github.com/ParongUs/LocalGem.git
cd LocalGem
git clone --depth 1 https://github.com/ggml-org/llama.cpp.git llama.cpp
gradle assembleDebug
```
