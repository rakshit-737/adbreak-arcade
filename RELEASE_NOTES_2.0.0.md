# AdBreak Arcade v2.0.0 — Premium Arcade Edition

![AdBreak Arcade v2.0.0 — Tactile graphics. Living motion.](https://raw.githubusercontent.com/rakshit-737/adbreak-arcade/v2.0.0/website/public/banners/release-v2-banner.png)

AdBreak Arcade 2.0.0 elevates the entire product — native Android launcher,
adaptive icon, notification `RemoteViews`, all 25 offline game models, bespoke
editorial banners, and the interactive companion website — into a cohesive,
tactile handheld-arcade experience while preserving every privacy and platform
boundary.

## Highlights

### Brand, icons, and bespoke banners

- Replaced the legacy violet launcher icon with a **bespoke Android adaptive
  icon** (`mipmap-anydpi-v26`) plus a **themed monochrome icon** for Android 13+,
  featuring the signature pause-notch pill gamepad in vermilion orange, cream
  paper, charcoal, and olive.
- Updated `favicon.svg`, `apple-touch-icon.png`, `og-image.svg`, and generated
  high-resolution `og-image.png` (1200×630), `readme-banner.png`,
  `catalogue-showcase.png`, and `release-v2-banner.png`.
- Added three lightweight WebP hardware banners embedded inside the Android app
  Home, Library, and About screens (+48 KB total).

### Native Android launcher UI and motion

- Added **vector icons** to the bottom navigation bar with hairline framing and
  active vermilion tinting.
- Added **staggered screen entrance animations**, smooth **animated XP &
  objective progress bars**, a **pulsing live-status dot** on the Home hero
  banner, and subtle **press bounce + haptic feedback** (automatically skipped
  when system reduced motion is enabled).
- Upgraded the **Scores dashboard** with a KPI summary strip (Records, Actions,
  Favorites) and family-colored motif badges.
- Refined Library search, family filter chips, Settings theme cards, and WCAG AA
  contrast across light and dark palettes.

### Notification `RemoteViews` v2

- Styled expanded and compact notifications with custom pill badges, subtle
  card borders, a family-colored header accent stripe, rounded determinate
  progress bars, and tactile primary/secondary/cell tile drawables.
- Fixed TalkBack `cellContentDescription` handling for `"OFF"`, `"●"`, `"○"`,
  `"✕"`, `"▪"`, `"◆"`, `"▲"`, `"★"`, `"❄"`, `"╱"`, and `"╲"`.
- Preserved strict `RemoteViews` compatibility, session-safe immutable
  `PendingIntent` envelopes, and large-font row paging.

### Visual polish across all 25 offline games

- **Nim**: grouped stone tray (`●●●● · ●●●● · ...`), fixed duplicate terminal
  text, singular grammar fix, and live mod-4 strategy indicator.
- **Connect Three**: crisp `✕`/`○`/`·` grid, column height pips, deduplicated
  terminal summary.
- **Lights Out Mini**: `●`/`○` lit tiles, `/6` puzzle indicator, shortened
  single-line feedback that avoids board-layout clipping.
- **Rock Paper Scissors**: `🪨`/`📄`/`✂️` buttons and matchup feedback with throw
  pips.
- **Anagram Challenge**: spaced letter slots, `♥` retry pips, clean terminal
  header.
- **Starship Survival**: surfaced `Event.prompt` hazard hints, `+` sign on
  positive net repair, resource glyphs.
- **Cipher Vault**: kept single-line clue crisp and prevented duplicate status
  messages on board layouts.
- **Cyber Heist & Pocket Dungeon**: compact two-line action buttons with
  resource/reward forecasts, alarm bar, enemy max HP, and `♥`/`🧪`/`⛨` icons.
- **Neon Tactics & Micro Tower Command**: compacted single-line telemetry,
  added `❄` indicator for slowed enemies, and cleaner two-line tactical cells.
- **Prism Protocol**: level names, direction arrows, and `╱`/`╲` mirror tiles.
- **Tap Counter, Quick Math, Tic-Tac-Toe, Higher or Lower, Memory Challenge,
  Word Scramble, Number Sequence, Odd One Out, Emoji Decode, Trivia Blitz,
  Mastermind Mini, Guess the Pattern, and Pulse Reactor**: live combo
  multipliers, progress/try pips, streak badges, `●`/`◐` Mastermind clues, and
  cleaner compact copy.

### Interactive website v2.0.0

- Upgraded **Vite** to patch the critical dev-server advisory (0 npm audit
  vulnerabilities).
- Expanded the live browser arcade from 8 to **10 cabinets** by adding **Nim**
  and **Cipher Vault**, plus real **Memory Challenge** flash playback,
  **Tic-Tac-Toe** winning-line glow, **Tap Counter** combo tiers, score-pop
  animations, and keyboard shortcuts (`Space` / `R`).
- Added synthesized **Web Audio API** tactile sound effects with a mute toggle
  (zero external audio files).
- Added a **live `localStorage` browser profile card**, persisted favourites,
  scroll-progress rail, editorial marquee strip, and integrated hardware banners.

## Validation

- Website `typecheck`, `vitest` (11 tests), production `vite build`, and
  `npm audit` (0 vulnerabilities) pass locally.
- Android JVM unit tests, lint, check, debug assembly, and minified release
  assembly run in the GitHub release workflow on JDK 17 / Android SDK 36.
- No physical Android device or emulator was attached in this environment, so
  OEM notification rendering, TalkBack, and font-scale device verification remain
  environment-dependent.

## Artifacts

- `adbreak-arcade-v2.0.0-debug.apk` — installable testing build (signed with
  the standard Android debug key).
- `adbreak-arcade-v2.0.0-release-unsigned.apk` — minified, resource-shrunk
  validation output (not directly installable until signed).
- `SHA256SUMS.txt` — SHA-256 checksums for both APKs.
