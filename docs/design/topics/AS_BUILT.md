# Editable topics: built screens against the mockups (task 3336)

Checked at 57c5338. Mockups: `main.html`, rendered at 2x and measured in the browser. Built screens: the reference pictures in `app/src/test/screenshots`, the sizes in the code, and pictures from the regression flows on an Android phone and tablet (API 35).

| Mockup | As built | Verdict |
|---|---|---|
| 1, 8 · News: own topic as a chip and as a tag, "Edit" at the end of the chips | The same. The chosen chip scrolls into view | Same |
| 1 · Every story in "Linux" has the tag "Linux" | A story that fits several topics has the tag of the first one in the user's order. In the mockup "Linux" is the first topic, so both agree | Same rule |
| 2 · Topics: handle, dot 9 dp, name and keywords, menu, switch; hidden topics dimmed; "Add a topic" with radius 14 dp | The same parts, order, wording and margins (16 dp) | Same |
| 2 · Row 38 dp and its padding | At least 60 dp, the handle and the menu 48 dp to touch | Different on purpose: touch size |
| 3 · Menu: Edit, Move up, Move down, Delete in red; the impossible move is disabled | The same, below the menu button | Same |
| 4 · Add a topic: name, keywords, hint, count in green, "Most popular", "Add Linux" | The same order and wording. Field radius 12 dp instead of 11, button 52 dp high instead of 48 | Same |
| 4 · Name and Keywords have the same faint border | Name had a brighter one | Gap, fixed with this page |
| 5 · Little found: count in orange, note, "Add anyway" | The same | Same |
| 6 · Settings: "Topics" under "Sources" with the first four and "and N more" | The same | Same |
| 7 · Sidebar: "Edit" beside "Topics", a new topic's row is chosen | The same, and the row scrolls into view | Same |

The back arrow, the switches and the button's text are the app's own, as on the Sources screen, and differ from the drawings a little.

Looked wrong but is not: the cut "Machine Lear..." in the sidebar on the test tablet. Its text was about twice the normal size; at the normal size the name fits.
