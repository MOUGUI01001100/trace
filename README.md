# Trace — reverse image search for Android

Pick a photo, take one, paste an image link, or **share any image to Trace** from Gallery, WhatsApp, Chrome, etc. — then flip between results from:

- Google Lens
- Bing Visual Search
- Yandex Images
- TinEye
- SauceNAO (anime / art sources)

Results open inside the app (one tab per engine, each keeps its page), with buttons to search again, share the results link, or open it in your browser.

## How it works
No API keys and no server. For a photo, the app shrinks it to ≤1600 px, then builds each engine's own upload form in a tiny local page and submits it — the same request the engine's website makes when you pick a file. For a link, it opens each engine's search-by-URL address.

## Build
Every push runs GitHub Actions → a release named `Trace build N` with `Trace.apk` you can download on your phone.

Android 13+ (minSdk 33). Package: `com.lahcen.trace`.
