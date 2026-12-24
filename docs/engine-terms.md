# Search engines' terms: what they say about apps like Trace

Short notes, checked December 2026. Not legal advice: read the full terms yourself (links below) before publishing, and ask a lawyer if Trace earns real money.

## How Trace uses the engines

Trace opens each engine's normal web page inside the app (like a browser), uploads the user's photo there when the user asks, reads the results from the page and shows them in Trace's own list, with ads from AdMob. It does not use the engines' paid APIs.

## Google (Lens)

- Google's terms forbid using automated means to access its services against the instructions in its pages (such as robots.txt).
- Trace's searches start from a person's tap, but reading the results and showing them in another layout is close to what these rules are about.
- Risk: Google can block or change Lens at any time; there is no official Lens API for apps.
- Terms: https://policies.google.com/terms

## Microsoft (Bing)

- Microsoft says automated crawling of its sites by third parties is generally disallowed, and points apps to the paid Bing Search APIs instead.
- Risk: blocks without warning. The Bing Visual Search API exists for this, but costs money.
- Policy: https://about.ads.microsoft.com/en-us/resources/policies/web-crawling

## Yandex

- Yandex's own search terms say automated requests by other means than its API are prohibited unless Yandex approves them, and its API forbids changing the order of results.
- Trace re-orders results in "All" (merged ranking), which its API terms don't allow either.
- Terms: https://yandex.com/legal/termsofuse/ and https://yandex.com/legal/xml/

## TinEye

- TinEye is free for non-commercial use only; commercial use needs the paid TinEye API.
- An app with ads counts as commercial. Keep TinEye off (it is hidden now) unless you pay for its API.
- https://help.tineye.com/article/239-is-tineye-free-to-use

## What this means for Trace

1. None of the engines clearly allow what Trace does; Google is the vaguest, Bing and Yandex the clearest "no".
2. The safest path is the official APIs (Bing Visual Search, Yandex Search API, TinEye API), but they cost money and need a server to keep the keys secret.
3. If you launch as is: keep the plan B ready (`docs/if-an-engine-breaks.md`), keep TinEye off, and be ready for an engine to stop working.
