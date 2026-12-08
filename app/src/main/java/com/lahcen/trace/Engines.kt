package com.lahcen.trace

import android.util.Base64
import java.net.URLEncoder

/** A reverse-image search engine: how to upload a photo to it, and how to search an image link. */
enum class Engine(
    val title: String,
    private val upload: () -> String,
    val field: String,
    /** true = the engine wants the photo as a base64 text field instead of a file. */
    val base64: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
    private val byUrl: (String) -> String,
) {
    GOOGLE(
        "Google Lens",
        { "https://lens.google.com/v3/upload?hl=en&re=df&ep=gisbubb&st=${System.currentTimeMillis()}" },
        field = "encoded_image",
        byUrl = { "https://lens.google.com/uploadbyurl?url=${enc(it)}" },
    ),
    BING(
        "Bing",
        { "https://www.bing.com/images/search?view=detailv2&iss=sbiupload&FORM=SBIIDP" },
        field = "imageBin",
        base64 = true,
        extra = mapOf("cbir" to "sbi"),
        byUrl = { "https://www.bing.com/images/search?view=detailv2&iss=sbi&q=imgurl:${enc(it)}" },
    ),
    YANDEX(
        "Yandex",
        { "https://yandex.com/images/search?rpt=imageview" },
        field = "upfile",
        byUrl = { "https://yandex.com/images/search?rpt=imageview&url=${enc(it)}" },
    ),
    TINEYE(
        "TinEye",
        { "https://tineye.com/search" },
        field = "image",
        byUrl = { "https://tineye.com/search?url=${enc(it)}" },
    ),
    SAUCENAO(
        "SauceNAO",
        { "https://saucenao.com/search.php" },
        field = "file",
        byUrl = { "https://saucenao.com/search.php?url=${enc(it)}" },
    );

    fun linkSearch(imageUrl: String) = byUrl(imageUrl)

    /**
     * A tiny local page that builds the engine's own upload form, drops the photo into it
     * and submits it — exactly as if you had picked the file on the engine's website.
     */
    fun uploadPage(jpeg: ByteArray): String {
        val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        val extras = extra.entries.joinToString("") { (k, v) -> "add('$k','$v');" }
        return """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>
 body{margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;
      background:#0A0B0E;color:#8A93A6;font:15px system-ui,sans-serif}
 .s{width:28px;height:28px;border:3px solid #232733;border-top-color:#9DB8FF;border-radius:50%;
    animation:r .8s linear infinite;margin-bottom:14px}
 @keyframes r{to{transform:rotate(360deg)}}
</style></head><body><div class="s"></div>Uploading to $title…
<form id="f" method="post" enctype="multipart/form-data" action="${upload()}"></form>
<script>
 const f = document.getElementById('f');
 const b64 = "$b64";
 function add(n, v){ const i=document.createElement('input'); i.type='hidden'; i.name=n; i.value=v; f.appendChild(i); }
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
 f.submit();
</script></body></html>
""".trimIndent()
    }

    companion object {
        /** Origin of the local upload page; lets the app recognise it in the back stack. */
        const val STUB_ORIGIN = "https://trace.local/"
    }
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
