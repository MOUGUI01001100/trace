# Trace – Google Lens whole-photo debugging (handoff)

Owner: Lahcen. App: **Trace**, native Android reverse image search, package `com.lahcen.trace`.
Repo: https://github.com/MOUGUI01001100/trace (work on branch `features`; `main` builds APKs via GitHub Actions).
Phone: Samsung Galaxy, USB debugging on, connected to this Windows laptop.
adb: `.\platform-tools\adb.exe` in this folder.

## Rules from Lahcen
- Never start an APK build (merge features → main) unless he says "build". Small config changes go OTA via `config/remote.json` on `main`.
- Ship small fixes fast; avoid long fixed waits.

## The problem
Trace loads Google Lens results in an off-screen WebView (Results.kt / EnginePages.kt). Lens auto-selects
part of the photo (white corner-bracket box) instead of the whole photo. Goal: Lens must search the **whole photo**, fast.

## What is known
- Lens results URL (google.com/search, udm=26, lns_mode=un) carries `vsint` = base64url protobuf.
  Field 7.1 = region floats: 1 = centre x, 2 = centre y, 3 = width, 4 = height (fractions). Whole photo = 0.5, 0.5, 1, 1.
  7.2 / 7.3 = image width/height (matches `vsdim`).
- `LensWhole.kt` rewrites that region to whole; used in `safeOnce` (shouldOverrideUrlLoading / onPageStarted)
  and in `doUpdateVisitedHistory` (address change without page load). Build 95 still showed a partial box on device.
- Old fallback: `expandLensBox` drags the box corners with synthetic MotionEvents (slow, unreliable).
- Test notes: `texts.lensDebug = "on"` in remote.json shows grey "Address: …" / "Lens: …" lines in Trace's Google list.
- New (needs a build ≥ 96): `features.webDebug = true` in remote.json enables WebView remote debugging
  and logs Lens addresses to logcat with tag `TraceLens`.

## Found 2026-12-19 (Chrome DevTools on the phone, same upload as Trace)
- The first results address is ALREADY whole (vsint 0.5,0.5,1,1) but Lens still searches only its own pick.
  An exactly whole region = "not chosen". Reloading with any edited vsint changes nothing (box or results):
  the searched part belongs to `vsrid` (field 2 = step, 2 on first page; field 4 = request UUID). So LensWhole.rewrite never fired.
- Lens's box drag: GET `lens.google.com/processimage?vsrid=<step+1, new UUID>&gsessionid=<lsessionid>&vsint=<region>&s=26`
  then replaceState to search with `vsrid=<step+2>`. Must run inside the page (from outside → 404).
- Same from the page with region 0.5,0.5,0.999,0.999 → whole photo searched (~0.5 s). Lens's drawn box stays as its
  old pick after the reload (only a picture). Fix = commit 8534ec1 on `features` (LensWhole.JS); needs a build.
- Test tools: scratchpad cdp.ps1 / eval.ps1 drive phone Chrome via `adb forward tcp:9222 localabstract:chrome_devtools_remote`;
  the upload is served as https://lens.google.com/trace-upload via Fetch interception (posting from another site gives 403).

## How to debug precisely
1. `adb logcat -s TraceLens` while searching a photo → every Lens address and its area.
2. WebView DevTools: `adb shell cat /proc/net/unix | findstr webview_devtools_remote` →
   `adb forward tcp:9222 localabstract:webview_devtools_remote_<pid>` → `http://localhost:9222/json`
   (or Chrome `chrome://inspect`). Watch Network/URL changes and the box DOM on the Lens page.
3. Find out: is the first results URL already whole? When/how does Lens switch to a partial area
   (pushState, XHR, a new navigation)? Does loading a URL with a whole `vsint` region keep the whole photo?
Then fix in the repo, push to `features`, check `check.yml` CI, and wait for Lahcen's "build".
