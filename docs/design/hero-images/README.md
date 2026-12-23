# Hero images: mockups (task 2104)

`python3 build.py fetch` downloads the publishers' pictures to `img/` (not committed) and writes `main.html`
(`?only=N` shows screen N, 0-based). Stories, scores and the EFF article text are real, from 22 Dec 2026.

Proposed rules, for approval in task 2105:

- **List, Comfortable:** 76x54 dp picture at the right of the row. The bookmark sits on the metadata line of every
  row. Titles wrap to 3 lines at most. Nothing is drawn for a story without a usable picture.
- **List, Compact:** unchanged.
- **Article page:** 188 dp tall picture, edge to edge, above the title; it scrolls away with the article.
  Without a usable picture the page is unchanged.
- **Settings:** an Images card with "Show images" (on) and "Only on Wi-Fi" (on).
