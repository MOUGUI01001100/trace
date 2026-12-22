"""Daily engine check: opens Google Lens, Bing and Yandex with a test picture (by its web address) in a real
browser, runs Trace's own result reader (DEFAULT_JS from NativeResults.kt) on each page, and fails when an engine
gives fewer results than expected. A failed run makes GitHub email the repo owner, so a broken engine is known
before users meet it. Note: search pages can differ a little for GitHub's servers (country, cookie screens)."""
import re, sys, json, urllib.parse
from pathlib import Path
from playwright.sync_api import sync_playwright

SRC = Path(__file__).resolve().parents[1] / "app/src/main/java/com/lahcen/trace/NativeResults.kt"
JS = re.search(r'private val DEFAULT_JS = """(.*?)"""\.trimIndent\(\)', SRC.read_text(), re.S).group(1)
IMG = "https://images.unsplash.com/photo-1502602898657-3e91760cbb34?w=640&q=80"  # a famous photo every engine knows
q = urllib.parse.quote(IMG, safe="")
ENGINES = {
    "Google Lens": f"https://lens.google.com/uploadbyurl?url={q}&hl=en",
    "Bing": f"https://www.bing.com/images/search?view=detailv2&iss=sbi&form=SBIVSP&sbisrc=UrlPaste&q=imgurl:{q}",
    "Yandex": f"https://yandex.com/images/search?rpt=imageview&url={q}",
}
MIN = 3
UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

def main():
    bad = []
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, url in ENGINES.items():
            ctx = b.new_context(user_agent=UA, viewport={"width": 412, "height": 915}, locale="en-US")
            pg = ctx.new_page()
            n, err = 0, ""
            try:
                pg.goto(url, wait_until="domcontentloaded", timeout=45000)
                # Cookie screens: accept/refuse buttons commonly used by the engines.
                for t in ["Reject all", "Accept all", "I agree", "Accept", "Allow all"]:
                    try:
                        pg.get_by_role("button", name=t).first.click(timeout=1500); break
                    except Exception:
                        pass
                for _ in range(3):
                    pg.wait_for_timeout(3500)
                    raw = pg.evaluate(JS)
                    n = len(json.loads(raw)) if raw else 0
                    if n >= MIN: break
            except Exception as e:
                err = str(e).splitlines()[0][:160]
            info = ""
            if n < MIN:
                try: info = " | page: " + pg.title()[:60] + " | " + pg.url[:90] + " | " + pg.inner_text("body")[:160].replace("\n", " ")
                except Exception: pass
            print(f"{name}: {n} results {('— ' + err) if err else ''}{info}")
            # Google often shows its "unusual traffic" check to GitHub's servers: that says nothing about Trace,
            # so it's reported as skipped instead of failing the check.
            if n < MIN and "/sorry/" in pg.url:
                print(f"::warning::{name} couldn't be checked from GitHub's servers (robot check)")
            elif n < MIN:
                bad.append(name)
            ctx.close()
        b.close()
    if bad:
        print("::error::Engines with too few results: " + ", ".join(bad))
        sys.exit(1)

main()
