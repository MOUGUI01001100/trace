# Google Play: Data safety answers (draft)

A draft of the answers for Play Console → App content → Data safety, taken from [privacy.md](privacy.md).
Check each answer against Play's current form when you fill it in: the questions change from time to time.

Privacy policy link: https://github.com/MOUGUI01001100/trace/blob/main/docs/privacy.md

## Overview questions

| Question | Answer | Why |
|---|---|---|
| Does your app collect or share any of the required user data types? | Yes | Photos go to the search engines; AdMob uses device IDs |
| Is all of the user data collected by your app encrypted in transit? | Yes | Every upload and the ads use HTTPS. (Websites the user opens may be plain http, but that is the user browsing, not Trace collecting.) |
| Do you provide a way for users to request that their data is deleted? | Yes | Everything is on the phone: delete a search, clear history, or uninstall. The developer keeps nothing. |

## Data types

| Data type | Collected | Shared | Optional? | Purpose | Notes |
|---|---|---|---|---|---|
| Photos and videos → Photos | No | Yes | Required for search | App functionality | Sent to the engines the user turned on (Google, Bing, Yandex, TinEye), after removing location and date. Not kept by the developer. |
| Device or other IDs | Yes (by AdMob SDK) | Yes (Google) | Optional where consent applies | Advertising or marketing, Analytics | Advertising ID, used by AdMob |
| Location → Approximate location | Yes (by AdMob SDK) | Yes (Google) | Optional where consent applies | Advertising or marketing | From the IP address, used by AdMob |
| App activity → App interactions | Yes (by AdMob SDK) | Yes (Google) | No | Advertising or marketing, Analytics | Ad views and taps |
| App info and performance → Diagnostics | Yes (by AdMob SDK) | Yes (Google) | No | Analytics, Fraud prevention | AdMob's own diagnostics |
| Crash logs | No | No | n/a | — | Crash reports are only sent if the user chooses to, by GitHub issue or email, after seeing them |

Not collected: name, email, contacts, precise location, messages, files, browsing history, search history (kept only on the phone), financial info, health.

## Notes

- Google's own guidance for apps using AdMob lists the data the SDK collects. Check it again when you fill the form: https://developers.google.com/admob/android/privacy/play-data-disclosure
- On-device features (copy text, object dots) use ML Kit on the phone: nothing is uploaded for them.
- If Settings or ad-block list downloads count for you, they send no user data, only a normal web request (IP address seen by GitHub, easylist.to, filters.adtidy.org).
