package com.lahcen.trace

import android.util.Base64
import java.net.URLEncoder

/** How a photo gets to an engine. */
enum class Upload {
    /** Submit the engine's own upload form (the page navigates to the results). */
    FORM,
    /** Yandex: post the photo, read back the results address from JSON, then open it. */
    YANDEX_JSON,
    /** Search the public copy of the photo that the Yandex upload created, by its link. */
    VIA_HOSTED,
    /** Yandex's "sites" page for the same upload: where the image appears online. */
    YANDEX_SOURCES,
}

/** A reverse-image search engine: how to upload a photo to it, and how to search an image link. */
enum class Engine(
    val title: String,
    /** The engine's own site. The upload page runs "on" this origin so the engine accepts the post. */
    val origin: String,
    private val upload: () -> String,
    val field: String,
    val mode: Upload = Upload.FORM,
    /** true = the engine wants the photo as a base64 text field instead of a file. */
    val base64: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
    private val byUrl: (String) -> String,
) {
    GOOGLE(
        "Google Lens",
        "https://lens.google.com/",
        { "https://lens.google.com/v3/upload?hl=en&re=df&ep=subb&stcs=${System.currentTimeMillis()}" },
        field = "encoded_image",
        byUrl = { "https://lens.google.com/uploadbyurl?url=${enc(it)}" },
    ),
    BING(
        "Bing",
        "https://www.bing.com/",
        { "https://www.bing.com/images/search?view=detailv2&iss=sbiupload&FORM=SBIIDP" + (bingMarket()?.let { "&mkt=$it" } ?: "") },
        field = "imageBin",
        mode = Upload.VIA_HOSTED,
        byUrl = { "https://www.bing.com/images/search?view=detailv2&iss=sbi&form=SBIVSP&sbisrc=UrlPaste&q=imgurl:${enc(it)}" + (bingMarket()?.let { "&mkt=$it" } ?: "") },
    ),
    YANDEX(
        "Yandex",
        "https://yandex.com/",
        { yandexEndpoint() },
        field = "upfile",
        mode = Upload.YANDEX_JSON,
        byUrl = { "https://yandex.com/images/search?rpt=imageview&url=${enc(it)}" },
    ),
    /** Find the original source: the pages and sites where this image appears. */
    SOURCES(
        "Sources",
        "https://yandex.com/",
        { yandexEndpoint() },
        field = "upfile",
        mode = Upload.YANDEX_SOURCES,
        byUrl = { "https://yandex.com/images/search?rpt=imageview&cbir_page=sites&url=${enc(it)}" },
    ),
    /** TinEye: best at the exact same picture and where it first appeared. Searches the public copy by its link. */
    TINEYE(
        "TinEye",
        "https://tineye.com/",
        { "https://tineye.com/search" },
        field = "image",
        mode = Upload.VIA_HOSTED,
        byUrl = { "https://tineye.com/search?url=${enc(it)}&sort=crawl_date&order=asc" },
    );

    /** Remote settings can replace an engine's addresses if an engine changes its site. */
    private fun template(kind: String): String? = Remote.config.engineUrls[this]?.get(kind)

    fun linkSearch(imageUrl: String): String =
        template("byUrl")?.replace("{url}", enc(imageUrl)) ?: byUrl(imageUrl)

    fun uploadEndpoint(): String =
        template("upload")?.replace("{ts}", System.currentTimeMillis().toString()) ?: upload()

    /** Address the local upload page pretends to live at (same site as the engine). */
    val stubUrl get() = origin + STUB_PATH

    /**
     * A tiny page, loaded as if it were on the engine's own site, that builds the engine's
     * upload request with the photo and sends it — like picking the file on their website.
     */
    fun uploadPage(jpeg: ByteArray, width: Int, height: Int): String {
        val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        val extras = (extra + if (this == GOOGLE) mapOf("processed_image_dimensions" to "$width,$height") else emptyMap())
            .entries.joinToString("") { (k, v) -> "add('$k','$v');" }
        val send = when (mode) {
            Upload.FORM -> "f.submit();"
            Upload.YANDEX_JSON, Upload.VIA_HOSTED, Upload.YANDEX_SOURCES -> ""  // handled by the app itself (NativeUpload.kt)
        }
        return """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>
 body{margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;
      background:${css(Bg)};color:${css(Muted)};font:15px system-ui,sans-serif;text-align:center;padding:0 24px;box-sizing:border-box}
 .s{width:28px;height:28px;border:3px solid ${css(Line)};border-top-color:${css(Accent)};border-radius:50%;
    animation:r .8s linear infinite;margin-bottom:14px}
 @keyframes r{to{transform:rotate(360deg)}}
 form{display:none}
</style></head><body><div class="s" id="s"></div><div id="m">Uploading to $title…</div>
<form id="f" method="post" enctype="multipart/form-data" action="${uploadEndpoint()}"></form>
<script>
 const f = document.getElementById('f');
 function fail(e){ document.getElementById('s').remove();
   document.getElementById('m').textContent = '$title upload failed: ' + (e && e.message || e); }
 function add(n, v){ const i=document.createElement('input'); i.type='hidden'; i.name=n; i.value=v; f.appendChild(i); }
 try {
   const b64 = "$b64";
   $extras
   if ($base64) {
     add('$field', b64);
   } else {
     const bin = atob(b64); const a = new Uint8Array(bin.length);
     for (let k = 0; k < bin.length; k++) a[k] = bin.charCodeAt(k);
     const dt = new DataTransfer();
     dt.items.add(new File([a], 'image.jpg', {type: 'image/jpeg'}));
     const i = document.createElement('input'); i.type = 'file'; i.name = '$field';
     f.appendChild(i); i.files = dt.files;
   }
   $send
 } catch (e) { fail(e); }
</script></body></html>
""".trimIndent()
    }

    companion object {
        /** Marks Trace's own error page, so it is never shared or saved as a result. */
        const val ERROR_PATH = "trace-error"

        /** A friendly error page with a "Try again" button (the app catches the trace://retry link). */
        fun errorPage(title: String, detail: String?): String {
            fun esc(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            val more = detail?.takeIf { it.isNotBlank() }?.let {
                "<details><summary>Details</summary><pre>${esc(it.take(600))}</pre></details>"
            }.orEmpty()
            return """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>
 body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;
      padding:32px;box-sizing:border-box;background:${css(Bg)};color:${css(Muted)};
      font:15px system-ui,sans-serif;text-align:center;line-height:1.5}
 .i{width:56px;height:56px;border-radius:50%;background:${css(Card)};display:flex;align-items:center;
    justify-content:center;font-size:26px;color:${css(Ink)};margin-bottom:18px}
 h1{font-size:18px;color:${css(Ink)};font-weight:600;margin:0 0 6px}
 a.b{display:inline-block;margin-top:22px;padding:13px 30px;border-radius:999px;background:${css(Ink)};
     color:${css(Bg)};text-decoration:none;font-weight:600}
 details{margin-top:26px;font-size:12px;max-width:100%}
 pre{white-space:pre-wrap;word-break:break-word;text-align:left}
</style></head><body>
<div class="i">!</div><h1>${esc(title)}</h1><div>Check your connection, then try again.</div>
<a class="b" href="trace://retry">Try again</a>$more
</body></html>
""".trimIndent()
        }

        const val STUB_PATH = "trace-upload"
    }
}

/** A colour as a CSS rgba() value, for Trace's own small web pages. */
fun css(c: androidx.compose.ui.graphics.Color): String =
    "rgba(${(c.red * 255).toInt()},${(c.green * 255).toInt()},${(c.blue * 255).toInt()},${"%.2f".format(java.util.Locale.US, c.alpha)})"

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

private fun yandexEndpoint(): String =
    "https://yandex.com/images/search?rpt=imageview&format=json&request=" +
        enc("""{"blocks":[{"block":"b-page_type_search-by-image__link"}]}""")
