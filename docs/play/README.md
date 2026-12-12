# Play listing pack: Code7 Tech Updates (task 255)

| File | What it is |
|---|---|
| `listing.md` | App name, short and full description (with character counts), category, tags, contact, privacy URL, and a claims-to-code audit |
| `data-safety.md` | Code audit (hosts, permissions, storage, third-party content) and the Data safety form answered question by question |
| `content-rating.md` | IARC questionnaire answers with reasons and the expected rating |
| `privacy-policy.md` | Plain-English privacy policy, consistent with `data-safety.md` |
| `feature-graphic.png` | 1024x500 RGB PNG feature graphic |
| `feature-graphic.html` | Source for the feature graphic (render with headless Chromium at 1024x500); uses `fonts/` |
| `fonts/` | Copies of the app's Inter and JetBrains Mono fonts (SIL OFL, see `docs/licenses/`) used by the HTML |
| `icon-512.png` | 512x512 RGBA PNG of the adaptive launcher icon (background `#4F46E5` + white three-line foreground, full bleed, no mask) |

Screenshots: produced separately (docs/play/screenshots/, other task)

Open items for the owner are marked `UNVERIFIED` in the files. The main ones: the privacy URL in the app differs from the Console URL, `allowBackup` is true, and the Data safety answers rest on a judgement about third-party API traffic (see `data-safety.md` section 4).
