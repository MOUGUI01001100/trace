# Trace privacy policy

Last updated: 20 December 2026 (ad lists added)

Trace is a reverse image search app for Android. This page explains what happens to your photos and data when you use it.

## The short version

- Trace has no server and no account. Your history and saved pages stay on your phone.
- To search, Trace sends your photo (or image link) to the search engines you have switched on.
- Trace shows ads from Google AdMob. In the EU and UK you are asked for consent first.

## Photos you search

When you search a photo, Trace sends it to the engines that are on in Settings → Search engines: Google Lens, Bing, Yandex and TinEye. Before any upload, Trace redraws the photo, which removes its location, date and other hidden file data. Each engine handles the photo under its own privacy policy:

- Google: https://policies.google.com/privacy
- Microsoft Bing: https://privacy.microsoft.com/privacystatement
- Yandex: https://yandex.com/legal/confidential/
- TinEye: https://tineye.com/privacy

You can switch any engine off. Only the engines that are on receive your photo.

## What stays on your phone

- Search history (up to 100 searches) with a copy of each photo.
- Saved pages, with a small copy of the photo they were saved from.
- Your settings.

These files are in Trace's private storage. Other apps can't read them, and Android backups are switched off for Trace. Deleting a search deletes its photo. Uninstalling Trace deletes everything. Incognito mode keeps nothing in history.

## Websites you open

Results open inside Trace. Those websites see your visit like any browser visit. Trace blocks known ad and tracking servers on them (you can turn this off per site). Cookie banners are handled as set in Settings → Privacy → Cookie banners. By default Trace presses the site's refuse button, and when there is none it only hides the banner: Trace never accepts cookies for you unless you choose "Accept" there yourself.

## Ads

Trace shows ads from Google AdMob. AdMob may use your device's advertising ID and approximate location to show and measure ads. In the EU, the UK and other places that require it, Trace asks for your consent first with Google's consent form, and you can change your choice later. Google's policy: https://policies.google.com/technologies/ads

## Other connections

- Settings that change without an app update are read from Trace's GitHub repository. GitHub sees your IP address, like any website.
- Site icons in results are loaded through Google's icon service, which sees the names of the sites in your results.
- About once a week, on Wi-Fi, Trace downloads public ad-blocking lists from easylist.to and filters.adtidy.org (AdGuard). Those sites see your IP address; nothing about your searches is sent.
- When you search an image link, Trace downloads that picture and searches it like a photo (it goes to the engines as described above). The site hosting it sees your IP address, like any download.
- Text and object recognition (copy text, object dots) run on your phone with Google ML Kit; the photo is not uploaded for that.

## Crash reports

Trace never sends crash reports by itself. After a crash it offers, on the next launch, to send a report as a GitHub issue, by email or with another app. You see the report before sending it, and links in it are removed.

## Children

Trace is not meant for children under 13.

## Changes and contact

Changes to this policy are published on this page. Questions: open an issue at https://github.com/MOUGUI01001100/trace/issues
