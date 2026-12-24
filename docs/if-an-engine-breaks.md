# If a search engine stops working (plan B)

Engines (Google Lens, Bing, Yandex, TinEye) are other companies' websites. They can change or block Trace any day. This is what already protects users, and what to do, mostly without a new APK.

## What happens by itself

- The other engines keep working: each engine runs on its own page, so one failing never stops the others.
- A failed engine shows Trace's own card ("Other engine" / "Try again"), not a broken page.
- No internet: one calm "You're offline" card.
- The daily engine check (GitHub Actions, `engine-check.yml`) tells you within a day when an engine stops giving results.
- Failures are kept in the phone's problem list (Settings → Report a problem), so testers' reports show what failed.

## What you do (no APK needed)

Edit `config/remote.json` on GitHub. Phones pick it up within about 10 minutes.

1. **Hide the broken engine** so users don't see a failing tab: add it to `"hiddenEngines"`, e.g. `["SOURCES", "GOOGLE"]`.
2. **Tell users** with the banner: set `"banner": {"id": "lens-down-1", "text": "Google Lens is having trouble. Bing and Yandex still work.", "url": ""}` (change the id each time so it shows again).
3. **If only the address changed**, point the engine to the new one in `"engineUrls"` (`upload` and/or `byUrl` templates).
4. **Put the order back** in `"engineOrder"` once it's fixed, remove it from `"hiddenEngines"`, and clear the banner.

## When an APK is needed

When the engine's page itself changed (how results are read, the upload form, the Lens box), the fix is in the code: fix, check on the test phones, then build.
