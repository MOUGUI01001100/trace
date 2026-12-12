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
        { "https://www.bing.com/images/search?view=detailv2&iss=sbiupload&FORM=SBIIDP" },
        field = "imageBin",
        mode = Upload.VIA_HOSTED,
        byUrl = { "https://www.bing.com/images/search?view=detailv2&iss=sbi&form=SBIVSP&sbisrc=UrlPaste&q=imgurl:${enc(it)}" },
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
    );

    fun linkSearch(imageUrl: String) = byUrl(imageUrl)

    fun uploadEndpoint() = upload()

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
      background:#0A0B0E;color:#8A93A6;font:15px system-ui,sans-serif;text-align:center;padding:0 24px;box-sizing:border-box}
 .s{width:28px;height:28px;border:3px solid #232733;border-top-color:#9DB8FF;border-radius:50%;
    animation:r .8s linear infinite;margin-bottom:14px}
 @keyframes r{to{transform:rotate(360deg)}}
 form{display:none}
</style></head><body><div class="s" id="s"></div><div id="m">Uploading to $title…</div>
<form id="f" method="post" enctype="multipart/form-data" action="${upload()}"></form>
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
        /** A plain message page, e.g. when an upload fails. */
        fun messagePage(text: String): String {
            val safe = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>" +
                "<style>body{margin:0;padding:40px 24px;background:#0A0B0E;color:#C9CFDB;" +
                "font:15px system-ui,sans-serif;line-height:1.5;word-break:break-word;white-space:pre-wrap}</style></head>" +
                "<body>$safe</body></html>"
        }

        const val STUB_PATH = "trace-upload"
    }
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

private fun yandexEndpoint(): String =
    "https://yandex.com/images/search?rpt=imageview&format=json&request=" +
        enc("""{"blocks":[{"block":"b-page_type_search-by-image__link"}]}""")
