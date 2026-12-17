# Tech Updates iPad Layout Mockups

Three distinct iPad layout approaches for the Tech Updates app, designed for both landscape (horizontal) and portrait (vertical) orientations. All mockups use the app's actual dark theme palette and real Hacker News front-page data.

## Option A — Split View

A three-column split layout: a narrow vertical tab rail (72 px) with icons and labels for News, For you, Library, and Settings; a 380 px story list with topic chips and story cards showing rank, domain, points, comments, and age; and a reader pane that fills the remaining space with an Article/Discussion segmented control. In portrait mode, the tab rail and story list stack vertically while the reader slides over from the right at 70% width, shown open.

**Why it suits iPad landscape:** The wide horizontal space naturally accommodates three side-by-side panes. Users can scan the story list while reading the full article in the reader pane simultaneously — the classic "list + detail" pattern that iPadOS supports natively. The compact tab rail keeps navigation out of the way while remaining thumb-accessible.

**Trade-offs:** The 380 px story list is narrow enough to fit but still shows titles well. The reader pane gets the most screen space, ideal for reading. However, the three-pane layout leaves less room for the story list than a dedicated list-only view would, and users must switch between Article and Discussion tabs within the reader pane rather than having both visible.

**App screens affected:** `feed/FeedScreen.kt` (tab rail + story list), `reader/ReaderScreen.kt` (reader pane with segmented control), `comments/CommentsScreen.kt` (discussion tab content).

## Option B — Story Grid

A top tab bar with News, For you, Library, Settings, and a search field. In landscape mode, stories appear in a 3-column card grid where each card shows the title and the domain, points, comments and age (Hacker News has no story summaries, so the cards carry none). The reader opens as a large centered sheet (700 px wide) over a dimmed backdrop, showing the article title, byline and text. In portrait mode, the grid becomes 2 columns and the reader sheet appears as a bottom sheet at the bottom of the screen.

**Why it suits iPad landscape:** The card grid maximizes the use of wide horizontal space, allowing users to quickly scan many stories at a glance. Each card is visually distinct with its own border and hover state. The centered reader sheet is a natural iPadOS pattern for presenting detailed content without leaving the browsing context.

**Trade-offs:** The grid layout is visually engaging and scannable, but individual story cards are smaller than the list items in Option A, potentially making titles harder to read at a glance. The reader sheet approach keeps users in context but limits the amount of article text visible at once compared to a full-width reader. The 2-column portrait grid may feel cramped on smaller iPad models.

**App screens affected:** `feed/FeedScreen.kt` (grid layout with top bar), `reader/ReaderScreen.kt` (reader sheet overlay), `components/StoryRow.kt` (card component).

## Option C — Sidebar + Inspector

A 280 px left sidebar containing the tab bar (News, For you, Library, Settings), feed filter chips (Top, New, Ask, Show, Jobs), Library sections (Read Later, Read), and topic filters. The middle area shows the feed as a full-width list with rank, title, and metadata. A 420 px right inspector panel displays the selected story's discussion with threaded comments. In portrait mode, the sidebar collapses to a 56 px icon-only strip and the inspector becomes a bottom sheet at 45% height.

**Why it suits iPad landscape:** The three-zone layout (sidebar, feed, inspector) makes excellent use of wide horizontal space. Users can browse stories while simultaneously reading the discussion, which is ideal for the "read + discuss" workflow that Hacker News users expect. The sidebar provides deep navigation without cluttering the main content area.

**Trade-offs:** The 420 px inspector panel provides a rich discussion view but reduces the feed area width. The sidebar at 280 px is wide enough for filters and library but may feel tight on smaller iPad models. The portrait mode's icon-only sidebar loses label clarity, and the 45% bottom sheet inspector may not show enough comments for active discussions. However, the overall layout is the most feature-dense of the three options.

**App screens affected:** `feed/FeedScreen.kt` (sidebar + feed), `comments/CommentsScreen.kt` (inspector panel), `components/StoryRow.kt` (feed row component).

## Data and rendering notes (agent07 review, 2026-12-17)

- Stories, points and comment counts are the real Hacker News front page of 2026-12-14. The reader text in A and B is the real DeepSeek change log entry for that story (api-docs.deepseek.com). The discussion comments in C are sample text written for the mockup, not real HN comments.
- `render.py` renders each frame on its own (it applies the page's only-mode itself: a `?only=N` query on a `file://` URL never reached the page, so the first render saved six copies of the top of the board).
- Re-render: `uv run --with playwright python docs/mockups/ipad/render.py`.
