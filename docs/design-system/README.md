# Snake & Math — Design System

**Source of truth:** `docs/assets/mockups/home-v3.png` and `docs/assets/mockups/mdas-gameplay-v3.png`.
These mockups govern screen styling, subject to the confirmed native Home adaptations below. The [grid prototype](../assets/game/snake-grid-gameplay-prototype.html) and [smooth-joins v3](../assets/game/path-snake/smooth-joins-v3.md) govern the approved moving snake; native wrap/body/difficulty rules supersede the browser's older behavior. See the [Android handoff](../android-prototype-handoff.md).

**Reconciled 2026-11-24:** T-004 implements the theme, bundled fonts/artwork, Home and temporary Modes/Settings routes. Preserve [DD-008's no-scroll Home](../decisions/DD-008-home-fits-without-scrolling.md), the tighter `0.8.em` two-line title and current native component details. Dev agreed [P-005](../requirements/P-005-play-mode-gameplay-flow.md), including its mode-card adaptations, inline MDAS levels and non-playable destination boundary; [T-005](../requirements/T-005-play-mode-gameplay-flow.md) is separately approved for implementation in a new Session B. Other gallery layouts and loading motion retain their proposal status. Native evidence and remaining API 23/API 36/rotation/Studio/visual gaps live in the [tracker](../task-tracker.md) and [T-004 worklog](../worklog/T-004-2026-11-22.md).
Colors were sampled from those images. Sizes are in **dp/sp** for a 390dp-wide phone (in the mockups, 1dp ≈ 1.75px).

| File | What it is |
|---|---|
| `design-system.html` | Visual reference. Open it in a browser to see swatches, type and live component specimens. |
| `tokens.json` | Machine-readable tokens: color, type, spacing, radius, elevation, sizes, board, motion. |
| `README.md` | This spec. Read it before building any screen or component. |
| `screens-prototype.html` | Seven PRD screens for phone/tablet, with gallery and click-through review. Proposed designs, awaiting review. |
| `screen-designs.md` | Screen/layout decisions, interaction scope and verification notes. |
| `previews/README.md` | Fourteen current browser-rendered screen exports; reference-only. |
| `loading-prototype.html` | Live slithering mascot/rolling-zero-apple loading motion review, for portrait phone and landscape tablet. |
| `loading-animation.md` | Loading motion contract, asset use and native handoff. |

---

## 1. Principles

1. **A glossy jungle toy box.** Deep forest backgrounds; bright lime, gold and red are the only loud colors. If everything glows, nothing does.
2. **Chunky and touchable.** Everything is rounded and thick: pill buttons, outlined lettering, 3D lips on primary actions. Touch targets are at least 48dp.
3. **Cream for reading, gold for numbers.** Text is cream (`text.primary`). Scores are gold (`text.number`). Lime marks the accent word or the primary action.
4. **The board is sacred.** Decoration lives outside the board or sits faintly at its edges, never on a playable cell with the snake or an apple. Swipe-only: no arrow buttons, ever.
5. **Math is the hero on MDAS screens.** The expression is the largest text on the screen after the logo.

---

## 2. Color

### Surfaces
| Token | Hex | Use |
|---|---|---|
| `forest-950` | `#03200F` | Vignette, deepest shadow |
| `forest-900` | `#023E21` | Game background, home edges |
| `forest-800` | `#08502B` | Home background center glow |
| `panel-800` | `#053F1C` | Stat panels, pill buttons, chips |
| `panel-900` | `#023814` | Question card |
| `panel-line` | `#195C20` | 2dp border on panels and chips |
| `foliage-600` / `foliage-500` | `#227C28` / `#429E27` | Background leaves (far / near) |
| `leaf-400` / `leaf-300` | `#58B437` / `#6CBE3B` | Board frame, leaf accents |

### Content and accents
| Token | Hex | Use |
|---|---|---|
| `cream-100` | `#F7F2BB` | Primary text, labels, icons |
| `cream-title` | `#FDF0B7` | "SNAKE" line of the logo, math expression |
| `lime-text` | `#A6DA24` | Accent words ("LEARNING", "& MATH") |
| `gold-300` | `#F7D548` | All score numbers |
| `ink-800` | `#03481A` | Text and icons on lime (PLAY) |
| `ink-900` | `#03371F` | Logo outline and extrusion |
| `red-500` | `#F9453E` | Hearts / lives |

### Primary action (lime)
Use a vertical gradient: `lime-300 #C1EB43` → `lime-400 #B1E630` → `lime-500 #9EDE1E` → `lime-600 #95DC18`. Add a 6dp bottom lip in `lime-lip #3C851B`.

### Illustration
| Token | Hex |
|---|---|
| Snake body base / edge / center (see §5) | `#8ABA16` / `#739D0D` / about `#A9D91F` |
| Snake spots / dark spots / shadow | `#72A71A` / `#649A16` / `#071611` at 40% |
| Snake face | Comes from the head region of the atlas PNG, not from tokens |
| Apple body / highlight / stem and leaf / shadow | `#D83D26` / `#F17D54` / `#749B36` / `#092019` at 40% |
| Orange body / highlight / dots | `#F28A1B` / `#FFC05C` / `#C9650C` |
| Guava skin / flesh / core / seeds | `#C5DC5A` / `#F58A94` / `#FBC3BE` / `#FFF4D3` |
| Trophy | `#FCCD20` → `#F5B10A` |
| Rock / shade | `#80776A` / `#615D57` |

**Contrast:** cream on `panel-800` is about 13:1, gold on `panel-800` about 10:1, and `ink-800` on lime about 8:1. All pass WCAG AA.

---

## 3. Typography

| Role | Font | Size / line height (sp) | Notes |
|---|---|---|---|
| `logo.home` | Baloo 2 ExtraBold | 64 / 51.2 at reference size; line height `0.8em` | Responsive type size; matching outline/fill multiline metrics, no font padding, trimmed line-height edges. 6dp `ink-900` outline, 4dp extrusion. "SNAKE" cream, "& MATH" lime gradient |
| `logo.compact` | Baloo 2 ExtraBold | 26 / 24 | The game header version of the logo, with a leaf sprig |
| `math.expression` | Baloo 2 ExtraBold | 50 / 54 | Cream. Use real `×` and `÷` glyphs |
| `button.primary` | Baloo 2 ExtraBold | 38 / 40 | Uppercase, `ink-800` |
| `number.l` | Baloo 2 ExtraBold | 34 / 36 | Gold. Best score on home |
| `number.m` | Baloo 2 ExtraBold | 26 / 28 | Gold. Score panel |
| `title.s` | Baloo 2 ExtraBold | 20 / 24 | Uppercase cream: "BEST SCORE", "FIND THE ANSWER", mode chip |
| `label.m` | Baloo 2 ExtraBold | 17 / 20 | Uppercase: pill buttons, "SWIPE TO MOVE" |
| `label.s` | Baloo 2 ExtraBold | 14 / 16 | Uppercase: "SCORE", "BEST" |
| `body.m` | Nunito Bold | 17 / 22 | Subtitle "A little game of growth" |

Static Baloo 2 ExtraBold 800 and Nunito Bold 700 are bundled in `res/font/` with licenses and [provenance](../assets/font-sources.md). Preserve offline typography; API 23 rendering still needs its recorded native check.

---

## 4. Spacing, radius, stroke, elevation

- **Spacing (4dp grid):** 4 · 8 · 12 · 16 · 20 · 24 · 32 · 40. The screen gutter is **16dp**.
- **Radius:** pill buttons, chips and lives use `999`. Stat panels use `16`. The question card and board use `24`. The icon button is a circle.
- **Stroke:** panels and chips use 2dp `panel-line`. The icon button ring is 2dp. The board frame is 6dp. Illustration outlines are about 3dp.
- **Elevation:**
  - *Primary lip:* `0 6dp 0 lime-lip`. When pressed, the button moves down 4dp and the lip shrinks to 2dp.
  - *Panel:* soft drop shadow `0 6dp 14dp rgba(0,0,0,.30)` plus a 4dp inner darkening.
  - *Board:* `0 8dp 20dp rgba(0,0,0,.35)`.

---

## 5. Components

Each entry gives the anatomy, the size, then the tokens.

### Logo lockup
- **Home:** two uppercase lines centered, using the tighter native `0.8em` line height. Scale type/spacing within the bounded Home layout rather than reserving the old fixed 150dp title box. Leaf clusters at the top-left and right of "SNAKE", and at the left of "& MATH". Expose one accessible app-name label.
- **Compact:** about 112 × 56dp, top-left of the game header, with a small sprig above the "E".

### Primary button: PLAY
- Pill, 296 × 64dp, lime gradient, 6dp lip, plus a white gloss strip about 40% opacity across the top third.
- Play triangle (28dp, rounded corners) followed by the label, both `ink-800`.
- States:
  - *pressed:* moves down 4dp.
  - *disabled:* 40% saturation, no lip.

### Secondary pill button: SETTINGS, CREDITS, RESTART, HOME
- Changed on 2026-12-24 by [DD-053](../decisions/DD-053-raised-secondary-buttons.md). The mockup's dark SETTINGS pill is out of date.
- Pill, at least 136 × 48dp including the edge. Face `#1D7A2A` to `#197126`, 2dp `#50A037` ring, 4dp `#0C4A16` edge below. When pressed, the face moves down 3dp.
- Cream icon (22dp, the Settings gear 26dp) followed by a `label.m` cream label. CREDITS has a small red heart.
- As wide as the card on cards, or two sharing a row. Keyboard focus shows a 2dp cream ring.
- Native Home has Settings, and since [T-040](../requirements/T-040-coins.md) a coin count in the top right corner. A SHOP button stands beside Settings since [T-041](../requirements/T-041-shop-and-snakes.md); do not add a THEMES action.

### Home mode card
- Since [T-049](../requirements/T-049-home-with-modes.md): one card for each mode, 116dp high on phones, 88dp on small phones, 148dp on tablets. Left the fruit in a lime-framed tile, then the name in two lines and the trophy with the gold score, then the "i" and a round play face. The whole card is the button. [Picture](home-redesign/chosen.png), [DD-069](../decisions/DD-069-modes-on-home.md).
- Sizes live in `HomeDimens`. All cards and buttons on Home share one width.

### Home stat panel: BEST SCORES (gone since T-049)
- Rounded `panel-800` surface, radius 16, border/shadow/inner darkening from the native component. Adapt height to content rather than forcing the historical single-score 78dp frame.
- Preserve the 48dp trophy and separate **Classic** / **MDAS** labels with their own gold values. The app shows the saved scores, 0 on first launch, and a dash with an accessible description if they cannot be read.

### Score panel: SCORE | BEST
- 60dp tall, radius 16. Two equal columns split by a 2dp `panel-line` divider.
- Each column: `label.s` cream over `number.m` gold.

### Icon button: Pause and Back
- 48dp circle with the face and 2dp ring of the secondary pill button, without the edge ([DD-053](../decisions/DD-053-raised-secondary-buttons.md)). The mockup showed 52dp with a 3dp ring.
- Cream glyph: two bars for Pause, an arrow for Back.

### Mode chip: MATH FRUITS
- Pill, 40dp tall, `panel-800` with a 2dp border, and a small leaf tucked at the left edge.
- Two-tone `title.s`: "MDAS" cream, "LEARNING" `lime-text`.

### Lives pill
- Pill, 40dp tall, `panel-900` fill. Holds 5 hearts at 26dp with a 4dp gap.
- A lost life is a heart outline at `status.lifeLost`. The mockup shows 5 full hearts; the lost state is our addition.
- Implemented by `LivesPill`. Screen readers hear "3 of 5 lives left".

### Question card
- Full width minus the gutters, radius 24, `panel-900` fill, 2dp border, at least 96dp tall.
- `title.s` "FIND THE ANSWER", with leaf sprigs overlapping the top-left and top-right corners.
- Below it, the `math.expression` line, then the three choices in one row, always orange, guava, apple. Each is a fruit icon (28 of the row's 32dp) and its number ([DD-055](../decisions/DD-055-fruits-for-mdas-answers.md)).
- Short screens use a compact layout. The text shrinks to stay on one line, and the board keeps its size during a round. Tablets put the card in the side rail.

### Game board
- **Frame:** 6dp, `leaf-400` with a `leaf-300` top highlight. Curls of leafy frame at all four corners.
- **Field:** living grass without grid lines since [T-039](../requirements/T-039-grass-board-trial.md) ([DD-062](../decisions/DD-062-coins-snakes-boards.md)): ground `#27863A`, blades in five greens, a few flowers, radius 24 outside and 18 inside. Grass bends away from the snake, lies flat behind it and stands up again in about 3 seconds. Colours are in `GrassTokens`. The still pictures on other screens keep the old field: `#01411E` with 1dp lines in `#0D5426`.
- **Six boards** since [T-042](../requirements/T-042-boards.md): GRASS, SNOW, DESERT, NIGHT, CANDY and STONE, each with its own ground, frame colour, trail and dent under the fruits. How each behaves is in `BoardLook`, its colours in `BoardTokens` (GRASS in `GrassTokens`). Snakes, fruits and coin must stay easy to see on all of them.
- **Around the board** since [T-044](../requirements/T-044-board-surroundings.md): the game screen with its pause and results cards takes the board's colours (`boardColors`) and scenery (`BackdropScenes`). The middle stays dark and plain, cream, gold and hearts never change, and text keeps a contrast of at least 4.5:1. All other screens stay green. Design: [Classic](surroundings/classic.png), [Math Fruits](surroundings/math.png), [cards](surroundings/cards.png).
- **App icon** since [T-048](../requirements/T-048-final-checks.md): the snake with a small sum ([DD-068](../decisions/DD-068-app-icon.md), [picture](app-icon/app-icon-fruits.png)). The files come from `app-icon/app-icon-layers.html`. The app starts on forest green.
- **Short screens:** below 520 dp of safe height, very large system text is held back on Home and in Math Fruits (`ShortScreenLayout`), so that every button and the board keep their room.
- **Fruits have weight:** a deeper shadow, pressed grass, and a short fall with a squash when they appear.
- **Mouth:** it opens about two cells before any fruit, right or wrong alike. The head keeps its shape and a lower jaw shows in front. A bump travels down the body after a bite. With the system's animations off there is no fall, swaying or bump.
- **Cells:** phones use **12 × 20** in Classic ([DD-065](../decisions/DD-065-classic-board-12x20.md)) and **12 × 16** in Math Fruits, in portrait; tablets use **20 × 16** in landscape. Fit square cells to the available board rectangle; source-canvas pixels are not Android dp. Select the profile at session creation and retain it during the round. The mockup's 8 × 9 / 44dp layout is historical.
- The prototype draws an unstyled checkerboard (`#1D3C2C` / `#203F2F`). The app uses the field above instead.
- **Decorations.** [DD-038](../decisions/DD-038-classic-ambient-board.md) specifies the V5 cricket motion. Its faint V4 grass was replaced by the grass board. The [crickets](../decisions/DD-037-classic-cricket-rewards.md) are collectibles with logical cells and ground shadows. They move by prepared poses, see [critter-motion](critter-motion/poses.png). Each board has its own food and critter ([DD-066](../decisions/DD-066-food-and-critter-per-board.md)).

### Answer apple
- Drawn procedurally inside its cell, with no image (as in the prototype). Body `#D83D26`, highlight `#F17D54`, stem and leaf `#749B36`, soft shadow `#092019` at 40%.
- MDAS answers are an orange, a guava cut in half and an apple, drawn 1.15 times larger than Classic's apple. They differ in shape, leaves and brightness, not only colour. No text on the fruit; the number is in the question card. Colours are in `GameDrawingTokens` ([DD-055](../decisions/DD-055-fruits-for-mdas-answers.md)).
- All three apples look identical. Never style the correct one differently.

### Snake — approved smooth-joins v3

Use [smooth-joins-v3.md](../assets/game/path-snake/smooth-joins-v3.md) as the renderer contract and the [current grid page](../assets/game/snake-grid-gameplay-prototype.html) as the moving visual reference. Superseded head artwork and body-pod studies are in [the deprecated archive](../archive/README.md). Only assets listed in [the approved allowlist](../assets/README.md) should be considered for Android resources.

- **Head:** original head region from `path-snake/snake_path_parts_v1.png`, cropped to visible bounds, with its rear attachment feathered over the body. Preserve the face, eyes, snout and tongue.
- **Body and tail:** one swept silhouette with continuous local cross-section shading, sparse clipped oval spots and an integrated tapered tail. No body or tail image stamps.
- **Alignment:** every part follows one rounded route derived from grid-cell centers. Interpolate visuals between logical ticks. Width is tunable; a one-cell footprint is not required.
- **Collision:** integer grid cells remain authoritative; art width and tongue do not enlarge the hit area.
- **Color:** the illustration tokens above reflect the current prototype; the exact continuous shading and spot formulas remain in its `smoothBody` function and the v3 specification.
- **Validation:** visual study approved; Android appearance and frame timing remain to be measured.

**Home mascot:** `docs/assets/game/snake_mascot_v1.png` (1254², transparent). It is a static illustration, not a gameplay sprite.

### Swipe hint
- `— SWIPE TO MOVE —` in `label.m` cream, with 28dp dashes on both sides, centered under the board.
- Fade it out after the first successful swipe.

### Board state overlay
- Centered over the board on a `forest-950` scrim at 25%. The card is `panel-900` at 93% with a 2dp `leaf-400` border, radius 18, at most 300dp wide.
- Title is `title.s` at 24sp, cream. Body is Nunito 15/24 at 75% cream.
- Copy from the prototype:

  | State | Title | Body |
  |---|---|---|
  | ready | Swipe to begin | Swipe on the board to set your direction. |
  | paused | Taking a breather | Press Resume when you're ready. |
  | over | Game over | Score N · Press Restart to try again. |
  | won | Garden complete! | Score N · Press Restart to play again. |

- Hidden while running. It never blocks swipes on the board.

### Feedback line
- A single status line under the board, announced politely to screen readers. It replaces the swipe hint once play starts.
- `label.m` in mixed case. Gold `gold-300` for gains, `red-300` for losses.
- Messages:
  - "+10 · Apple collected"
  - "+10 · Correct answer!"
  - "Not quite · the answer was N" (the app shows the solved question instead, for example "Not quite. 19 + 81 ÷ 9 = 28")
  - "You bumped into your tail." (Classic game over; MDAS body crossings need no collision feedback)
  - The historical "A fresh patch for your next apples." pose-reset message is retired for native gameplay under [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md); spawning keeps the snake in place.

### Background
- A radial glow (`forest-800` center → `forest-900` → `forest-950` edges).
- Layered leaf silhouettes on both sides (`foliage-600` far, `foliage-500` near).
- Bright leaves in the bottom corners. Nothing busy behind any text.

---

## 5b. Native gameplay rules

For native arithmetic generation, the updated [PRD Section 2.2](../snake-math-prd.md#22-mathematical-question-generation) defines child-focused difficulty profiles. Native movement also supersedes the browser: both modes wrap across borders; Classic ends only on self-hit; MDAS passes through its body and loses lives only on incorrect answers. It keeps moving without resetting its pose/question on overlap. When necessary, MDAS apples may overlap the body; render their labels above it and the head above them. Classic instructions should say "Wrap around the edges. Avoid your own body." The single question pool and collision rules below remain a historical record of the browser prototype. Difficulty-selection UI still needs to be incorporated into the prepared flow.

The [historical browser behavior notes](../assets/game/grid-gameplay-prototype.md) record what that study actually does. For Android, follow the [PRD](../snake-math-prd.md) and [handoff](../android-prototype-handoff.md):

- **Input:** swipe only; the dominant axis wins. The browser's historical 16px threshold requires native density calibration, not direct copying as an Android pixel constant.
  - Up to **2 turns are queued**. A reversal is rejected against the last queued direction.
  - Turns apply at cell boundaries. The first swipe starts the round (state `ready` → `running`).
- **Classic:** one apple; **+10** and one-cell growth per apple. Wrap at every border; only self-collision ends the round. Filling the board completes it.
- **MDAS:** 5 lives and 3 fruits with different answers: orange, guava and apple.
  - A correct answer gives **+10** and grows the snake.
  - A wrong answer costs one life, with no growth, and moves to the next question.
  - Wrap at every border and pass through the body without a penalty, pause, reset or question change from overlap alone.
  - Only incorrect answers reduce lives to zero and end the round. There's no question timer.
- **Questions:** use the selected Easy/Medium/Hard skill profile, integer operands, exact division, standard precedence and equal-precedence left-to-right evaluation. Produce one correct answer and two distinct distractors, shuffled. [DD-040](../decisions/DD-040-mdas-number-ranges.md) sets the numeric bounds. The historical ±1–9 distractor offset is not an approved native range.
- **Placement:**
  - Classic selects randomly from all unoccupied cells, with no reachability filtering or automatic relocation; the player navigates to the apple. Its vacating-tail collision exception is unchanged. [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md).
  - MDAS keeps three distinct apples away from the head, preferring body-free positions but allowing body overlap when needed. Labels render above the body; coverage never resets or ends MDAS.
- **Lifecycle:** one logical coroutine loop per real session; backgrounding pauses and return requires explicit resume, with no catch-up burst. Interpolation is visual only. Separate mode bests will use DataStore when that later integration is approved; no persistence exists in the current shell.

---

## 6. Screen layouts (phone, 390 × 844dp)

**Native Home**, top to bottom, within the safe drawing area without scrolling:
- status bar
- tighter responsive two-line logo (`0.8em` line height)
- mascot hero using the height left after controls/text are measured
- responsive spacing on the 4dp grid
- the Classic Apple card and the Math Fruits card
- responsive spacing
- SHOP and SETTINGS
- bottom inset

Preserve 16dp gutters and at least 48dp controls. Compact native spacing/type on constrained layouts supersedes the old fixed gaps and fixed mascot dimensions; tablet Home keeps its implemented two-column composition, with broader visual acceptance still pending. The Modes-only scrolling permission does not apply to Home.

**Modes screen (from T-033 to T-048, gone since T-049):** two cards, stacked on phones and side by side from 840dp. Each has a still board picture, the name in cream and lime, one line of description, an info button, the trophy with the best score, and PLAY. When space is short the description goes first, then the answers in the picture, then the picture. Buttons keep their touch size. The MDAS level is chosen on its own screen. See the [designs](modes-redesign/phone.png) and [DD-056](../decisions/DD-056-modes-screen-cards.md).

**Level screen (since T-034):** three cards, stacked on phones and side by side from 840dp. Each has a radio mark, the name, the ages, a still board with a snake and an example question, a short text and the four signs, faded when unused. The chosen card has a lime border. When space is short the snakes go first, then the examples. See the [design](level-redesign/phone.png) and [DD-057](../decisions/DD-057-level-cards.md).

**Results card (since T-036):** title, mode chip, a box with score and best, an explanation, TRY AGAIN in lime and HOME in green. A new best or a full board has a gold edge and a trophy. The Classic picture goes first when space is short, then the card scrolls. See the [design](results-redesign/phone.png) and [DD-059](../decisions/DD-059-results-cards.md).

**Pause card (since T-037):** title, mode chip, a still snake, SCORE with BEST or LIVES, RESUME in lime, RESTART and HOME sharing a row, then SOUND and MUSIC switches. The picture goes first when space is short, then the card scrolls. Large text shrinks the button words. See the [design](pause-redesign/phone.png) and [DD-060](../decisions/DD-060-pause-card.md).

**Settings (since T-038):** a still snake with music notes, one card for each setting, a volume tip and CREDITS. A whole card is one switch. Cards that are on have a brighter edge and icon. Side by side from 840dp. The picture is left out when it has less than 120dp. With very large text the icons go when a name would become smaller than its description. See the [design](settings-redesign/phone.png) and [DD-061](../decisions/DD-061-settings-cards.md).

**MDAS gameplay**, top to bottom:
- header row: compact logo · score panel · pause, with a 12dp gap
- 12dp gap
- mode chip · lives pill
- 12dp gap
- question card
- 12dp gap
- board (fills the remaining height, snapped to whole cells)
- 16dp gap
- swipe hint
- bottom inset

**Classic gameplay** is the same without the MDAS question card and lives pill. Keep the selected device profile consistent between modes: 12 × 16 for phones or 20 × 16 for tablets.

---

### Tablet layout and orientation policy

All seven main phone screens and the loading state are portrait only; all seven main tablet screens and the loading state are landscape only. The browser review uses fixed design frames; native orientation enforcement is pending Android implementation.

In landscape gameplay, use a compact left rail for mode, lives and the persistent MDAS question. Expand the board to **20 × 16**, with square cells; at the 1024 × 768 reference size the outer board is approximately 704 × 566px. Keep the same snake proportions and shading. Pause/results preserve the wider field beneath their overlays. Home, mode selection and Settings retain the tablet layouts in the screen gallery.

---

## 7. Jetpack Compose mapping (for implementation)

| Token group | Compose home |
|---|---|
| `color.raw` + `color.semantic` | `core/ui/theme/Color.kt`, exposed through a `SnakeMathColors` `CompositionLocal`. These colors don't map cleanly to Material roles, so don't force them into a Material3 `ColorScheme` |
| `typography.scale` | `core/ui/theme/Type.kt`, as a `SnakeMathTypography` data class with `TextStyle`s |
| `spacing`, `radius`, `size` | `core/ui/theme/Dimens.kt` |
| Components | `core/ui/components/` (`PrimaryButton`, `PillButton`, `StatPanel`, `ScorePanel`, `RoundIconButton`, `ModeChip`, `LivesPill`, `QuestionCard`) |
| Board, snake, apple | `core/ui/drawing/`, drawn on Compose `Canvas` from the `board` and `illustration` tokens. The renderer reads an engine snapshot plus a render fraction (0–1 within the tick) |
| Snake head | Atlas `path-snake/snake_path_parts_v1.png` → `res/drawable-nodpi/`. Load it once as an `ImageBitmap`, pre-feather the head region once, then draw it with `DrawScope.drawImage(image, srcOffset, srcSize, dstOffset, dstSize)` inside `withTransform { translate; rotate }` |
| Game rules and question evaluator | Plain Kotlin in `core/game` and `core/math`, ported from the prototype's engine (no Compose dependency) |
| Mascot, background | Approved PNGs from `docs/assets/game/` → `res/drawable-nodpi/` (keep alpha and aspect ratio) |
| Leaves, rocks, trophy, icons | Vector drawables (`res/drawable/*.xml`) |

Outlined, extruded lettering (logo) is not a plain `Text` style. Draw it twice: first a `drawStyle = Stroke(...)` pass in `ink-900`, then the fill pass on top. Or ship the logo as a vector drawable.

---

## 8. Open items

- **THEMES** is retained in the historical home mockup; the approved shop replaces it: see the [live preview](shop/prototype.html) and [DD-062](../decisions/DD-062-coins-snakes-boards.md). The snakes (T-041) and the boards (T-042) are built. Settings remains in product scope.
- **Device calibration:** verify phone 12 × 16 portrait and tablet 20 × 16 landscape, including orientation behavior, cell size, answer readability, swipe feel and snake scale on devices before release.
- **Screen review:** [P-005](../requirements/P-005-play-mode-gameplay-flow.md) agrees the written Modes adaptation of the [seven-screen gallery](screens-prototype.html), pending T-005 implementation/validation. Other gallery screens and tablet Home visual acceptance remain under review; no whole-gallery approval is implied.
- **The prototype's chrome is unstyled.** Its HUD, buttons and fonts are placeholders. When building, use the components in §5, not the prototype's HTML styling.
- **Art status** (`docs/assets/game/`): the final gameplay snake appearance is approved; its atlas, mascot and background are review masters. The apple is procedural in the prototype; Classic crickets follow DD-038. Production logo, icons and other decorations remain pending. Reference-based generated art provenance is recorded in the asset notes. Visual approval is not publication rights clearance.
