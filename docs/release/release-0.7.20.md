# Release 0.7.20: lighter on slow phones

Version code 72000, version name 0.7.20. Nothing looks or works differently: the same launcher,
with less to do for the phone at every frame.

## Status

Built on 28 December 2026. Not on Google Play. Measured on the emulator, slowed down to about the
pace of a BlackBerry Classic; not yet measured on the phone itself.

## What was slow

Read on a Classic with 0.7.19, during page turns: the launcher's own code took 0.8 ms a frame, the
graphics card more than 25, and two frames in three were late. On the emulator Android counts what
the card is given to do, and most of it was shadows. Each mark at the foot of the page changes size
as the pages move, and each name under an icon lands between two pixels as the home is carried
aside; in both cases the shadow is blurred again, at every frame.

## What changed from 0.7.19

- **Shadows** of the page marks, the names, the two keys of the bottom row and the strip of the peek
  are blurred once and kept as pictures (`Shade`).
- **What slides stops on whole pixels**: the Hub, the menu, the conversation, the agenda, the
  accounts, the sheets, the search.
- **What moves goes by as one picture**: pages as they turn, the pages behind the Hub, the menu, the
  peek and the search, the Hub as it comes in, a folder as it opens.
- **The Hub is made after the home** has been drawn. It took two thirds of the time the home needed
  to get ready, out of sight.
- **Pages not seen yet** are got ready a few icons at a time while nothing moves.
- The veil over the wallpaper is what the surface is wiped with, not one more coat of paint.

## Measures

On the 720x720 emulator, `tools/perf.sh`, 0.7.19 and then 0.7.20. The counts change a little from one
run to the next; these are from one run of each. `made` is the shapes made anew during the movement,
`work` the processor time a frame with the emulator running freely, drawing included, and the last
two the time of a frame, half of them and 95 in 100, with the emulator slowed down.

| | made | work, ms | half, ms | 95 in 100, ms |
| --- | --- | --- | --- | --- |
| Six page turns | 558 → 0 | 46.9 → 41.4 | 44 → 31 | 81 → 61 |
| Hub in and out, three times | 288 → 10 | 62.1 → 54.4 | 40 → 46 | 150 → 97 |
| The Hub's list | 77 → 0 | 43.9 → 41.1 | 48 → 44 | 97 → 85 |
| Menu, three times | 225 → 6 | 60.1 → 49.4 | 38 → 36 | 61 → 61 |
| Search, three times | 24 → 25 | 77.4 → 74.1 | 57 → 40 | 93 → 109 |
| Peek, three times | 176 → 5 | 65.4 → 63.3 | 57 → 48 | 150 → 129 |

Slowed down, more than eight frames in ten are late in both versions. That emulator pays for every
pixel and hardly for blurs, so it cannot show what the missing blurs are worth on a Classic.

A cold start takes 611 ms instead of 644 (medians of 16 each, taken in turn; the two ranges, 518 to
753 and 597 to 825, overlap). Memory is the same, about 46 MB.

## Checked

Ten screens of the two versions compared point by point: on the square screen at 240 dpi, dark, at
280 dpi, light, and on a tall Android 16. The home, before and after the Hub, the menu and the search,
is the same (no point differs by more than 4 in 255). In the menu, the Hub and the search of the
square screen less than 0.2 % of the points differ, where a drawing now falls on whole pixels. Also
with the animations switched off, and the Hub opened right after the start.
