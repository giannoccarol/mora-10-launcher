# Release 0.7.20: lighter on slow phones

Version code 72000, version name 0.7.20. Nothing looks or works differently: the same launcher,
with less to do for the phone at every frame.

## Status

Built on 28 December 2026. It was not sent to Google Play on its own: it goes there inside 0.7.21.
Measured on a BlackBerry Classic (Android 11) in the night of the 29th, and on the emulator.

## What was slow

On a Classic with 0.7.19 the Hub was the heavy one: two frames in three were late as it came in and
went. Pages and menu kept up. In all of them shadows were blurred again at every frame: each mark at
the foot of the page changes size as the pages move, and each name under an icon lands between two
pixels as the home is carried aside.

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

### On a Classic

`tools/perf.sh -s`, both versions built, signed and compiled the same way and installed in turn; all
runs added up. A frame is late when it misses its turn on the screen, which comes every 16.7 ms. Half
the frames take at most the time under "half", 95 in 100 the time under "95"; two numbers are the
lowest and the highest run.

| | late | half, ms | 95 in 100, ms | made in a run of three |
| --- | --- | --- | --- | --- |
| Hub in and out | 65 % → 41 % | 19-23 → 10-16 | 30-42 → 24-25 | 279-312 → 7-8 |
| The Hub's list | 23 % → 14 % | 7 → 7 | 23-28 → 16-20 | 0-43 → 0 |
| Menu | 0.5 % → 0 | 9 → 5-6 | 11-12 → 8 | 213-220 → 6 |
| Page turns | 3 % → 0.6 % | 7 → 6 | 10-17 → 8 | 358-376 → 0 |
| Search | 13 % → 9 % | 7-9 → 7 | 15-22 → 17-19 | 0-2 → 0-3 |
| Peek | 18 % → 21 % | 9 → 7-10 | 20-21 → 21-24 | 125 → 1 |

The Hub is the real gain, and still not always on time. Search and peek are as they were: their runs
differ from each other more than the two versions do. In the peek the shadows are gone and it made no
difference, so something else holds it back.

Twice, once with each version, one frame hung for half a second or more. In the one looked into the
launcher had done its part in 19 ms and the frame then waited in the system, which logged "RT
throttling activated" at that moment.

### On the emulator

The 720x720 one, 0.7.19 and then 0.7.20, one run of each. `work` is the processor time a frame with
the emulator running freely, drawing included, and the last two the time of a frame with it slowed
down, when more than eight frames in ten are late in both versions.

| | made | work, ms | half, ms | 95 in 100, ms |
| --- | --- | --- | --- | --- |
| Six page turns | 558 → 0 | 46.9 → 41.4 | 44 → 31 | 81 → 61 |
| Hub in and out, three times | 288 → 10 | 62.1 → 54.4 | 40 → 46 | 150 → 97 |
| The Hub's list | 77 → 0 | 43.9 → 41.1 | 48 → 44 | 97 → 85 |
| Menu, three times | 225 → 6 | 60.1 → 49.4 | 38 → 36 | 61 → 61 |
| Search, three times | 24 → 25 | 77.4 → 74.1 | 57 → 40 | 93 → 109 |
| Peek, three times | 176 → 5 | 65.4 → 63.3 | 57 → 48 | 150 → 129 |

A cold start takes 611 ms instead of 644 (medians of 16 each, taken in turn; the two ranges, 518 to
753 and 597 to 825, overlap). Memory is the same, about 46 MB.

## Checked

Ten screens of the two versions compared point by point: on the square screen at 240 dpi, dark, at
280 dpi, light, and on a tall Android 16. The home, before and after the Hub, the menu and the search,
is the same (no point differs by more than 4 in 255). In the menu, the Hub and the search of the
square screen less than 0.2 % of the points differ, where a drawing now falls on whole pixels. Also
with the animations switched off, and the Hub opened right after the start.
