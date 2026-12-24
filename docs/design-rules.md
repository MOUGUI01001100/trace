# Trace design rules

Five rules to decide by, so changes stop going back and forth. When a new idea breaks one, change the rule on purpose (and write why here), or drop the idea.

1. **Claude's look, one accent.** Warm neutrals, rounded shapes, one orange accent (`Ui.Accent`) for the single most important thing on a screen. Sizes, shapes and the accent come from `DesignSystem.kt` (`Ui`); never a new literal.
2. **One main action per screen, within thumb reach.** The most used button is the white pill and sits bottom-right. Everything else is secondary (grey) or in the ⋯ menu. No full-width buttons that compete with it.
3. **The whole photo by default.** Trace never guesses for the user (no auto-crop, no auto object search). The user can narrow it in one tap.
4. **Nothing on the result page that the site didn't put there, except the rail.** Trace adds only the rail (back to results, your photo). Walls, veils and banners are removed; Trace never adds its own banners over a site.
5. **Motion explains, it doesn't decorate.** Things grow out of where they came from and shrink back into it (result → website, photo → thumbnail). Springs without wobble on big surfaces. Android's "Remove animations" turns all of it off.

## Cards and text sizes

- **One card style:** `Modifier.traceCard()` (20 dp corners, `Ui.CardBg`, 16 dp inside). Notices, tips, photo access, what's new and the copied image all use it.
- **Three text sizes in cards:** title = Callout 16 semibold, body = Subhead 14, small = Footnote 13. Text in bars, pills and tips is capped at 1.3× (`barCapped`).
- **One card at a time on home,** under the greeting.

## Decisions already made (don't reopen without a new reason)

- "All photos", not "Gallery".
- The photo's ✕ on home, not a "+ New photo" pill.
- The rail sits on the right, low, near the thumb.
- Results count badge: orange, never cut.
- Ads: clearly marked (orange "Ad" badge and an outline), never over a result page or while searching.
