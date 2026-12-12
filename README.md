# Trace — reverse image search for Android

Pick a photo, take one, paste an image link, or **share any image to Trace** from Gallery, WhatsApp, Chrome, etc. — then flip between results from:

- Google Lens
- Bing Visual Search
- Yandex Images
- Sources (pages where the image appears, via Yandex)

Results open inside the app (one tab per engine, each keeps its page).

## Features
- Crop a photo to search just one object
- Search history (with thumbnails) and favorites in named collections
- Quick Settings tile "Search screenshot" and a home screen widget
- Pick a frame from a video
- In-app camera viewfinder (nothing saved to the gallery)
- Search several photos one after another
- "Sources" tab: where the image appears online
- Copy text from a photo (on-device ML Kit) and translate it
- Translate results pages (Arabic, French or English)
- Location and all metadata removed before upload
- Choose, reorder and hide engines; pick the first tab
- Offers to search an image or image link you just copied
- Tap-to-search object dots on photos and live in the camera (on-device ML Kit)
- "Looks like…" labels, swipe between engines, all engines preload, pull to refresh
- Light/dark/system theme, wallpaper colours, haptics, smooth transitions, onboarding
- Undo for deletions, long-press menus, app icon shortcuts, crash reports you choose to send
- Play Store listing text and feature graphic in `docs/play-store/`

## How it works
No API keys and no server. For a photo, the app shrinks it to ≤1600 px, then builds each engine's own upload form in a tiny local page and submits it — the same request the engine's website makes when you pick a file. For a link, it opens each engine's search-by-URL address.

## Build
Every push runs GitHub Actions → a release named `Trace build N` with `Trace.apk` you can download on your phone.

Android 13+ (minSdk 33). Package: `com.lahcen.trace`.
