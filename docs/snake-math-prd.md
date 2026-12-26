# Snake & Math — Android Game Project Handoff

**Document type:** Project Handoff  
**Project:** Snake & Math ([final name](decisions/DD-067-final-app-name.md))  
**Platform:** Native Android  
**Language:** Kotlin  
**UI Framework:** Jetpack Compose

**Requirements reconciled:** 2026-11-24

**Status:** Product requirements and native handoff. The Android foundation, Home and navigation shell now exist; implementation progress, approvals and exact verification gaps belong in the [task tracker](task-tracker.md) and linked worklogs. Browser approval establishes the visual/gameplay reference only, not native gameplay or performance acceptance.

**Subsequent native rule updates, 2026-11-20:** both modes wrap across board edges. Classic ends only on self-collision; MDAS passes through its own body and loses lives only on incorrect answers. Section 2.2 defines selectable child-focused difficulty. The existing browser prototype retains earlier collision/question rules and is a historical reference for those behaviors.

## Start here

- [Android prototype handoff](android-prototype-handoff.md): approved references, renderer contract, implementation sequence and acceptance checks for the next session.
- [Playable grid prototype](assets/game/snake-grid-gameplay-prototype.html): approved moving-snake appearance and historical browser gameplay; the native wrap/body/difficulty rules below supersede its older behavior.
- [Design system](design-system/README.md): home/gameplay screen styling and typography. The static mockups guide screen styling; the current playable prototype takes precedence for the moving snake.
- [Final snake joins](assets/game/path-snake/smooth-joins-v3.md): approved continuous body/tail and blended head attachment.
- [Approved assets](assets/README.md): explicit runtime sources and reference-only images; deprecated material is archived separately.

---

# PART 1 — PROJECT OVERVIEW

## 1.1 Project Description

Snake & Math is a 2D Snake mobile game with two different gameplay modes:

1. **Classic Apple Mode** — Traditional Snake gameplay where the player collects apples to grow the snake and increase their score.
2. **Math Fruits** (called MDAS Learning until 2026-12-24, [DD-058](decisions/DD-058-math-fruits-name.md); "MDAS" below means this mode) — An educational game that combines Snake mechanics with mathematical problem-solving. Players solve arithmetic questions and collect the correct answer from three apples.

The game will have a cute, playful cartoon visual identity featuring a green snake mascot.

The project is intended to be both a personal game and a portfolio project demonstrating Android development, software architecture, game logic, and UI development.

## 1.2 Confirmed Technology Decisions

| Component               | Technology               |
| ----------------------- | ------------------------ |
| Platform                | Android only             |
| Programming language    | Kotlin                   |
| IDE                     | Android Studio           |
| UI Framework            | Jetpack Compose          |
| Game rendering          | Compose Canvas           |
| Architecture            | MVVM                     |
| State management        | StateFlow                |
| Asynchronous operations | Kotlin Coroutines        |
| Local persistence       | Preferences DataStore    |
| Unit testing            | JUnit                    |
| UI testing              | Compose UI Testing       |
| Backend                 | None for initial release |

**Important:** Do not use React Native, Expo, or Flutter. The project will be developed as a native Android application using Kotlin.

## 1.3 Device Layout and Orientation

- **Phones:** portrait only, with a **12-column × 16-row** board in both Classic and MDAS.
- **Tablets:** landscape/horizontal only, with a **20-column × 16-row** board in both modes. The wider field uses tablet space while retaining square cells and the approved snake appearance.
- These orientation requirements apply to all seven screens, including Home and Settings. The foundation requests orientation using stable phone/tablet classification; full native enforcement across supported APIs, navigation and rotation still requires the device checks recorded in the tracker. A request alone is not proof that the platform honors it.
- Choose the board profile at session creation. Resizing a window must not change the number of cells during a running round.

## 1.4 Controls

The game will use **swipe gestures exclusively**.

- Swipe up to move upward.
- Swipe down to move downward.
- Swipe left to move left.
- Swipe right to move right.

There should be no directional buttons, virtual D-pad, or on-screen arrow controls.

A small instructional hint such as "SWIPE TO MOVE" can be displayed when the player starts.

---

# PART 2 — PRODUCT REQUIREMENTS DOCUMENT (PRD)

## 2.1 Game Modes

### Mode 1: Classic Apple

Traditional Snake gameplay.

**Initial length:** Fresh Classic rounds and Restart/Retry start with three cells: one head, one body cell and one tail, on both phone and tablet. Dev agreed to this change on 2026-11-30 in [P-011](requirements/P-011-targeted-renderer-performance.md); [DD-021](decisions/DD-021-three-cell-classic-start.md) supersedes the earlier six-cell start. Movement stays at 240 ms per cell.

**Gameplay:**

1. The snake moves continuously on a grid.
2. The player changes direction using swipe gestures.
3. An apple appears at a random unoccupied position, regardless of whether the current body blocks a path to it. It stays there until collected or the round ends. Spawning keeps the snake in place; the player must navigate to the apple. [DD-015](decisions/DD-015-classic-spawning-without-relocation.md) rejects automatic relocation or pose resets.
4. The player guides the snake toward the apple.
5. When the snake eats an apple:
   - The apple awards 10 points and one cell of growth.
   - Unless the board is full, a replacement appears without resetting the snake or its turn queue.
6. Crossing any board edge wraps the snake to the opposite edge; borders never end the round.
7. The game ends only when the snake collides with its own body. Filling the board completes the round successfully.

**Collectible crickets.** [DD-037](decisions/DD-037-classic-cricket-rewards.md) and [DD-038](decisions/DD-038-classic-ambient-board.md) extend regular Classic on both profiles. The apple remains available throughout the chase.

- Start counting active play on the first valid swipe. Every 15 seconds, roll a 50% chance of appearance. On success choose one cricket 80% of the time or two 20% of the time. Use distinct cells outside the snake and apple. Limit the count to available space. Survivors expire after a 10-second window. Early catches never reset the schedule.
- Process deadlines on movement boundaries, honoring the current move before expiry. Stop the clock during pause or background. Resume explicitly. Restart or retry resets the clock, crickets and pending growth. No bursts after a delay.
- Crickets hop in eight directions within the board. Catch one when the wrapped head reaches its logical cell. Use the departure cell during the first flight tick and the target on landing. A miss has no penalty.
- Each catch awards **20 points and two cells of growth** ([DD-064](decisions/DD-064-cricket-points.md)). Hold the tail for one cell on the catch and one on the next successful move. Accumulate rewards and spend at most one growth unit per move. Retain earned points if the round ends early. Only apple collection replaces the apple. Apple placement takes priority over crickets. Grass is decorative and cannot block movement or spawning.
- Each board shows its own food and critter in Classic, for example orange and iguana on DESERT ([DD-066](decisions/DD-066-food-and-critter-per-board.md)). Only the look differs: some jump, the firefly flies, and the iguana, ant and snail crawl ([T-047](requirements/T-047-critter-motion.md)). "Apple" and "cricket" in these rules mean the food and critter of the board.

**Features:**

- Score tracking.
- Best score tracking.
- Pause and resume.
- Restart.
- Game-over screen.
- Local high-score persistence.

### Mode 2: Math Fruits

An educational Snake game that teaches mathematical operations.

MDAS stands for:

- M — Multiplication
- D — Division
- A — Addition
- S — Subtraction

**Initial lives: 5**

**Gameplay flow:**

1. The player starts the MDAS game with five lives.
2. The game generates a mathematical question.
3. The question is displayed on the screen.
4. Three apples appear on the game board.
5. Each fruit (orange, guava or apple) stands for one numerical answer.
6. One apple contains the correct answer.
7. The other two apples contain incorrect answers.
8. The player controls the snake through swipe gestures to collect an answer apple.
9. The game evaluates the selected answer.

**Correct answer:**

- Increase the player's score.
- Grow the snake by one cell.
- Proceed to the next mathematical question.
- Generate three new answer apples.

**Incorrect answer:**

- Deduct one life.
- Generate the next question and three new answer apples; do not grow the snake.
- Continue while the player has remaining lives.

**Game over:**

- The game ends when the player loses all five lives through incorrect answers.
- Display the final score and a retry option.

**Movement and body overlap:**

- Crossing any board edge wraps the snake to the opposite edge.
- The snake passes through its own body without a penalty, pause or position reset.
- Body overlap alone leaves the current question, apples, score and lives unchanged; collecting an answer apple still applies the normal correct/incorrect-answer rule.
- MDAS lives measure incorrect answers only, allowing children to focus on solving the question.

### Native MDAS Rules

These user-confirmed rules supersede the earlier browser prototype's wall/self-collision penalties. Numerical tuning remains adjustable; automatic difficulty progression is future work.

| Situation              | Native behavior                           |
| ---------------------- | ----------------------------------------- |
| Correct answer         | Increase score, grow and generate next question |
| Incorrect answer       | Lose one life and generate next question  |
| Cross a border         | Wrap to the opposite edge; no penalty     |
| Pass through own body  | Continue normally; no life loss or reset  |
| Lives reach zero       | Game over                                 |
| Question timer         | No timer initially                        |
| Answer apple placement | Three distinct reachable cells, excluding the head; prefer clear cells, with body overlap allowed if needed |
| Starting lives         | 5                                         |

The mathematical question should remain visible while the player controls the snake.

The three answer apples should be placed in positions that the snake can reasonably reach.

### Coins in both modes

Coins come only from playing ([DD-062](decisions/DD-062-coins-snakes-boards.md)). A Classic apple gives 1. A right answer in Math Fruits gives 1 on Easy, 2 on Medium and 3 on Hard. Crickets and wrong answers give none. A gold coin may appear on a free cell: one check every 20 seconds of play, a chance of one in two, and it stays 8 seconds. It gives 5 coins, no points and no growth, and it is not an answer. Coins are saved as they are earned and are kept when a round is left or lost.

### Shop

Coins buy snakes and boards ([DD-062](decisions/DD-062-coins-snakes-boards.md)): LEAFY is free, BERRY 100, TIGER 150, LOLLY 200, CORAL 300, GALAXY 400. Boards: GRASS is free, SNOW 100, DESERT 150, NIGHT 200, CANDY 250, STONE 300. Both change only the look, never the rules. The shop has a SNAKES and a BOARDS tab. A tap on a card shows the thing. Buying takes the coins and gives the thing in one saved step and does not put it in use. The chosen snake and board appear in both modes from the next round opened. The mascot on Home stays green. The game screen with its pause and results cards takes the colours and scenery of the board in use; all other screens stay green (T-044).

## 2.2 Mathematical Question Generation

**Target audience:** Children aged **6–12** learning and practicing foundational arithmetic. MDAS uses three selectable difficulty levels aligned with the age bands below. Ages are guidance; players can choose a level that matches their current skills without entering their age.

The MDAS engine must follow standard mathematical precedence whenever a question contains multiple operators.

Example:

`5 + 3 × 2`

Correct answer: `11`

Multiplication and division must be evaluated before addition and subtraction.

Operators with equal precedence must be evaluated from left to right.

For the first release:

- Use integer operands.
- Use exact integer division in generated questions.
- Avoid ambiguous expressions.
- Generate exactly one correct answer.
- Generate two distinct incorrect answers.
- Randomize the position of the correct answer.
- Validate every generated question before displaying it.

### Difficulty levels

| Difficulty | Suggested ages | Learning focus | Operators per question | Examples |
| ---------- | -------------- | -------------- | ---------------------- | -------- |
| Easy | 6–7 | Small-number addition and subtraction | Exactly one: `+` or `−` | `8 + 5`, `14 − 6` |
| Medium | 8–9 | Larger addition/subtraction, multiplication tables and exact division | Exactly one: `+`, `−`, `×` or `÷` | `35 + 12`, `6 × 4`, `24 ÷ 6` |
| Hard | 10–12 | Mixed operations and order of operations using manageable numbers | One or two: `+`, `−`, `×` or `÷` | `5 + 3 × 2`, `18 ÷ 3 + 4` |

- Choose the MDAS difficulty before starting a round and retain it for that round. Retry/restart keeps the selected level.
- Difficulty describes arithmetic skills, not a restriction based on a child's age. No age entry or age verification is required.
- Define operand, intermediate-result, final-answer and distractor bounds for each level before implementing the generator. Age bands and digit counts alone do not establish suitable questions; the examples above illustrate the intended skills rather than specifying every allowed value.
- Three-digit operands are no longer a blanket Hard-level rule. Number ranges should support mental arithmetic while the player steers.
- These profiles supersede the browser prototype's single mixed-operation question pool for the native application. The prototype remains a reference for gameplay and rendering.
- Manual difficulty selection is in scope; automatic progression or adaptive difficulty remains future work.

**Agreed selection, 2026-11-24:** [P-005](requirements/P-005-play-mode-gameplay-flow.md) / [DD-010](decisions/DD-010-mdas-entry-difficulty.md) place Easy/Medium/Hard inline in the MDAS card, initially Easy on a fresh Modes visit. Changing level does not navigate; PLAY MDAS carries the selected level. Retain it while returning from either placeholder and through ordinary Activity recreation; leaving for Home discards it. No last-used preference is persisted. [DD-011](decisions/DD-011-shell-process-restoration.md) starts a new process at Home, including saved-task relaunch, with Easy on the next visit. T-005 is separately approved; implementation belongs in a new Session B. [DD-040](decisions/DD-040-mdas-number-ranges.md) sets the operand, result and wrong-answer limits; no numerical bounds are approved by these entry decisions.

## 2.3 Main Screens

### Loading State

Proposed visual treatment: a snake in the home mascot's design slithers after a rolling apple containing the numeral **0**, moving left to right in a loop. The long body bends in a travelling S-wave; moving the whole coiled mascot image does not satisfy this motion requirement. Use the same phone-portrait / tablet-landscape policy. Transition to Home when startup is ready; show no artificial progress percentage or minimum loading delay. See [the motion review](design-system/loading-prototype.html) and [specification](design-system/loading-animation.md). This motion proposal awaits visual approval.

### Home Screen

- Snake & Math title.
- Cartoon snake mascot.
- One card for each mode with its fruit, name, best score and play button ([DD-069](decisions/DD-069-modes-on-home.md)). Classic starts at once, Math Fruits opens the levels.
- An "i" on each card that explains the mode.
- Settings.

Show the saved best score on each card. If they cannot be read, show a dash with an accessible description, never a made-up zero. The coin count stands in the top right corner. A SHOP button stands beside Settings ([DD-062](decisions/DD-062-coins-snakes-boards.md)).

Home must fit its title, mascot, both mode cards, Shop and Settings within the safe drawing area **without scrolling**. Preserve native text, 16dp gutters and at least 48dp controls; adapt spacing/type and allocate remaining height to the mascot. Keep the tighter two-line title with matched outline/fill metrics and `0.8.em` line height, trimmed font padding and one accessible app-name label. These confirmed T-004 corrections supersede older mockup spacing and scrolling fallbacks: [DD-008](decisions/DD-008-home-fits-without-scrolling.md), [title correction evidence](verification/T-004/README.md#automated-checks). Finite tested layouts do not establish universal fit at arbitrary font/window sizes.

### Mode Selection Screen

**Gone since T-049 (2026-12-26):** the modes are on Home ([DD-069](decisions/DD-069-modes-on-home.md)). The level is still chosen on its own screen. The rest of this part is history.

- Classic Apple and Math Fruits choices.
- Choose Easy, Medium or Hard before starting MDAS; reconcile this control with the prepared mode-selection layout during design review.
- Selecting a mode opens its gameplay screen, ready for the first swipe.
- Return to home.

The list above describes the playable product. Classic has been playable since T-009 and MDAS since T-027, so the rest of this paragraph is history. Dev agreed [P-005](requirements/P-005-play-mode-gameplay-flow.md) on 2026-11-24: [DD-009](decisions/DD-009-m17-navigation-foundation.md) defines M1.7 as a navigation foundation ending at clearly labeled non-playable destinations while engines/rendering remain later milestones. A destination shows its mode/MDAS level, “Gameplay is not available yet.”, “Back to modes” and “Home”. Explicit/system Back returns to the same Modes entry; Modes Back returns Home; Home removes intermediate entries. Invalid configuration returns to Modes without an invented level. Preserve first-action ownership and stale/repeated callback protection. This placeholder Back contract is distinct from future active-game Back/pause behavior. [T-005](requirements/T-005-play-mode-gameplay-flow.md) was separately approved on 2026-11-24; implementation has not started.

### Classic Gameplay

- Current score.
- Best score.
- Pause control.
- Game board.
- Snake.
- Apple collectible.
- Occasional roaming crickets in Classic.
- Swipe-to-move hint.

### MDAS Gameplay

- Current score.
- Five-life indicator.
- Mathematical question panel.
- Game board.
- Three answer choices, each a fruit with its number, and the same three fruits on the board: orange, guava and apple.
- Swipe-to-move hint.

### Pause Screen

- Resume.
- Restart.
- Return to home.

### Game Over Screen

- Final score.
- Best score.
- Retry.
- Return home.

### Settings

Three switches, for both modes ([DD-050](decisions/DD-050-settings-first-version.md)). They are saved on the device.

- Sound effects, on at first.
- Music while a round is running, on at first.
- Vibration, off at first.

Keep settings minimal for the first version.

## 2.4 Visual Design Requirements

Use [home-v3.png](assets/mockups/home-v3.png) and [mdas-gameplay-v3.png](assets/mockups/mdas-gameplay-v3.png) for screen styling. Preserve the approved mascot, forest palette, playful typography and button treatment. Use the current [grid gameplay prototype](assets/game/snake-grid-gameplay-prototype.html) for the moving snake, including its final smooth joins; older assembly studies are historical.

**Visual direction: Cute Cartoon / Modern Minimalist**

Characteristics:

- Deep forest-green background.
- Bright leaf-green and lime-green accents.
- Cute green cartoon snake.
- Darker green spots on the snake's body.
- Large expressive eyes.
- Friendly smiling face.
- Forked red tongue.
- Smooth rounded body.
- Red apple collectibles.
- Rounded UI panels.
- Playful but readable typography.

The snake should look like a continuous cartoon character rather than a collection of disconnected circles.

For gameplay, maintain grid-based logic but render the snake using smooth connected paths.

The approved renderer combines a continuous shaded body and integrated tapered tail with the original gameplay head artwork, feathered at its rear attachment. Spaced spots replace tightly packed body pods. Snake width is a visual calibration choice, not a hard one-cell restriction; alignment and smooth assembly are the requirement. See [the renderer specification](assets/game/path-snake/smooth-joins-v3.md).

The MDAS answers are three different fruits: orange, guava and apple. They differ in shape as well as colour. The question card shows the number for each fruit ([DD-055](decisions/DD-055-fruits-for-mdas-answers.md)).

---

# PART 3 — TECHNICAL REQUIREMENTS DOCUMENT (TRD)

## 3.1 Recommended Architecture

Use **MVVM with a separate game engine/domain layer**.

The game engine should be independent of Jetpack Compose.

This allows:

- Easier unit testing.
- Separation of game rules and UI.
- Reusable gameplay mechanics between modes.
- Easier maintenance.
- Potential expansion of game modes.

## 3.2 Suggested Package Structure

```text
app/src/main/java/com/acp/snakemath/
│
├── app/
│   ├── MainActivity.kt
│   ├── SnakeMathApp.kt
│   └── navigation/
│
├── core/
│   ├── model/
│   ├── game/
│   ├── math/
│   └── ui/
│       ├── theme/
│       ├── components/
│       └── drawing/
│
├── data/
│   ├── preferences/
│   └── repository/
│
├── feature/
│   ├── home/
│   ├── game/                     # Shared game owner/host and pause presentation
│   ├── classic/
│   ├── mdas/
│   ├── settings/
│   └── results/
│
└── MainApplication.kt             # Conditional on application-wide setup needs
```

Initially, a single Gradle application module is sufficient. We can split it into multiple Gradle modules when the project grows.

The application ID/namespace is accepted in [DD-001](decisions/DD-001-application-identity.md). The [canonical package map](architecture.md#4-package-structure-and-construction) distinguishes implemented files from future responsibilities. Create a directory only when approved work adds its first useful file; an application class/container is conditional, not mandatory scaffolding.

## 3.3 Core Components

### Game Engine

Responsible for:

- Snake movement.
- Direction changes.
- Collision detection.
- Apple spawning.
- Snake growth.
- Score calculation.
- Lives management.
- Game status.
- Game-state transitions.

### MDAS Engine

Responsible for:

- Mathematical expression generation.
- Expression evaluation.
- Mathematical precedence.
- Correct answer generation.
- Incorrect answer generation.
- Difficulty management.

### Game Renderer

Responsible for:

- Drawing the game board.
- Drawing the snake.
- Drawing snake spots.
- Drawing the snake head and facial features.
- Drawing apples.
- Drawing numerical labels.

Use Jetpack Compose Canvas.

### ViewModels

Responsible for:

- Managing screen state.
- Handling user actions.
- Connecting the UI to game logic.
- Managing game lifecycle.
- Exposing StateFlow to Compose.

### Data Layer

Responsible for:

- Saving Classic best score.
- Saving MDAS best score.
- Saving settings.
- Reading persisted preferences.

Use Preferences DataStore.

## 3.4 Suggested Domain Models

Models must remain immutable and independent of Android/Compose. Keep grid coordinates, cardinal directions, selected mode/difficulty, round configuration and explicit game status separate from rendering geometry. The round state holds ordered snake cells, score and the relevant Classic collectible or MDAS lives/question/answers.

The [architecture's domain model](architecture.md#6-domain-state-and-transition-contract) is the single detailed proposal for future engine APIs. Its names/signatures remain conceptual until their tasks are approved. It separates unpositioned arithmetic options from engine-owned answer placements, and structured arithmetic from display text; do not reinstate the earlier sketch that duplicated a position inside each math option or suggested evaluating expression strings. This cleanup aligns the documents without approving that detailed API or creating model classes.

## 3.5 Game Loop

Use Kotlin Coroutines for the game loop.

Important requirements:

- Only one active game loop per session.
- Use a configurable tick interval.
- Stop the loop when the game is paused.
- Stop the loop when the app goes into the background.
- Cancel the loop when the ViewModel is cleared.
- Avoid multiple loops when resuming.
- Do not accumulate missed ticks while the app is backgrounded.

The game engine should process one movement tick at a time.

## 3.6 Swipe Gesture Detection

Use Compose pointer input gesture detection.

The gesture handler should:

1. Detect the swipe distance.
2. Determine the dominant horizontal or vertical direction.
3. Convert it to a Direction.
4. Send the direction to the ViewModel.
5. Let the game engine validate the direction.

Prevent immediate 180-degree reversals.

For example, if the snake is moving right, it should not immediately move left.

Queue up to two valid turns, reject a reversal against the last queued direction (or current direction when the queue is empty), and apply at most one turn at each cell boundary. Calibrate the historical browser's pixel threshold for native density.

## 3.7 Canvas Rendering

The game should use Compose Canvas for custom rendering.

Rendering responsibilities:

- Grid-to-pixel coordinate conversion.
- Snake body path.
- Smooth body curves.
- Snake spots.
- Snake head.
- Eyes and facial details.
- Forked tongue.
- Apples.
- Answer numbers.

The snake's logical body remains grid-based, but its appearance should use connected rounded paths.

Use the approved [smooth-joins v3 specification](assets/game/path-snake/smooth-joins-v3.md): derive an open rounded route from visited grid-cell centers, interpolate visual travel between ticks, sweep continuous shaded body geometry with sparse spots, taper the tail within that same shape, and overlay the rear-feathered head from `snake_path_parts_v1.png`. The body and tail regions of that atlas are historical; the current renderer draws only its head region. Load and prepare artwork once, outside the draw loop.

Keep the prototype's bounded turns and shared route for all parts. Decorative width, head art and tongue do not change logical collisions. Native visual fidelity, touch behavior and frame timing still require validation on Android.

Extend the route for wrap-around movement: preserve continuous direction across an edge, clip/tile the drawing at the board boundaries and reappear on the opposite side. Do not draw a diagonal shortcut across the field. MDAS body crossings render normally, with readable answer apples above the body and the head above them.

The renderer must not contain game rules or collision logic.

## 3.8 Collision Detection

The engine should handle:

- Wrap-around movement at all four borders in both modes.
- Classic self-collision, including after wrapping to the opposite edge.
- MDAS self-overlap as normal movement, without collision penalties or pose resets.
- Apple collection.
- Answer apple collection.

Use wrapped coordinates before checking Classic body occupancy or collecting an apple or cricket: `x = (x + columns) % columns`, `y = (y + rows) % rows` for a one-cell movement. The board edges are connected. Classic apple spawning selects from all non-snake cells without reachability filtering or automatic snake relocation; the player navigates around the body. A full board completes the round before a replacement apple is spawned. [DD-015](decisions/DD-015-classic-spawning-without-relocation.md).

Important Classic edge case:

If the snake is not growing, its tail moves away during the next tick. Therefore, moving into the current tail cell can be legal.

If the snake is growing, the tail remains in place, so moving into that cell is a collision. This includes deferred cricket growth.

This should be covered by unit tests.

MDAS may contain multiple body entries at the same cell; keep ordered body length separate from the number of distinct occupied cells. Body cells are traversable in MDAS. Spawn three answer apples at distinct cells away from the head, preferring cells clear of the body. If too few clear cells remain, place remaining apples over body cells and keep their labels visible; do not reset the snake or end the round because of body coverage.

## 3.9 Persistence

Use Preferences DataStore.

Persist:

- Classic best score.
- MDAS best score.
- Sound, music and vibration choices.
- Difficulty preference, if introduced.

Do not persist active gameplay sessions in the first release.

---

# PART 4 — SYSTEM ARCHITECTURE

## 4.1 High-Level Architecture

![Proposed gameplay ownership: Compose UI sends commands to a shared game ViewModel, pure engines decide outcomes and a repository owns preferences.](diagrams/architecture-figures/01-system.png)

Reuse the maintained [architecture figures and editable sources](diagrams/architecture-figures/README.md), rather than a second set of divergent Mermaid contracts. This figure describes the proposed gameplay system, not the implemented Home shell. UI → ViewModel → pure game/math logic is the enforced boundary; repository contracts isolate persistence. Add use cases or a DI library only when concrete needs justify them, rather than treating the former diagram's use-case box as mandatory.

## 4.2 Classic Mode Flow

Swipes become direction commands; the engine validates the queue and owns wrapped movement, collection, growth, scoring and Classic self-collision. The ViewModel owns the single loop and publishes immutable state; Canvas reads state and visual interpolation without deciding outcomes. The detailed proposed interval planning/commit order is maintained in [architecture §8](architecture.md#8-commands-ticks-and-concurrency), including late-input and stale-loop guards.

## 4.3 MDAS Mode Flow

The selected difficulty configures arithmetic generation before a round. The pure math logic produces a validated question and three distinct options; game logic owns placements, collection, score, growth and lives. A committed answer transition produces a coherent next state: correct gives +10/growth, wrong loses one life without growth, and a next question appears while lives remain. Body overlap alone changes none of those outcomes. The ViewModel forwards commands and publishes the result; it must not expose an intermediate new question with old answer positions. See the [domain transition proposal](architecture.md#6-domain-state-and-transition-contract) and [movement/placement contract](architecture.md#8-commands-ticks-and-concurrency).

## 4.4 Architectural Rules

- UI must not implement game rules.
- Canvas must only render the game state.
- ViewModels manage observable state and lifecycle.
- Game Engine handles movement and collision.
- MDAS Engine handles mathematical logic.
- Data layer handles local persistence.
- Domain/game logic must not depend on Compose.

---

# PART 5 — TESTING REQUIREMENTS

## Game Engine Tests

- Snake movement.
- Direction changes.
- Reverse-direction prevention.
- Snake growth.
- Wrap-around movement at all four borders, including corner cells.
- Classic self-collision, including a wrapped destination occupied by the body.
- Classic tail-cell collision edge case.
- Cricket appearance and lifetime, landing catches, growth across moves, apple priority, and clock behavior across pause and retry.
- Apple spawning.
- Classic spawning includes all unoccupied cells, even behind a currently blocked path; it preserves the snake's committed pose, length, heading and turn queue without automatic rescue.
- Score calculation.
- Pause and resume.
- Full-board completion.

## MDAS Tests

- Selected difficulty controls allowed operators, operator count and the numeric bounds in [DD-040](decisions/DD-040-mdas-number-ranges.md).
- Retry/restart retains the selected MDAS difficulty.
- Correct mathematical precedence.
- Left-to-right evaluation.
- Exact division.
- Question generation.
- Exactly one correct answer.
- Two distinct incorrect answers.
- Randomized correct answer position.
- Starting lives equal five.
- Correct answer scoring.
- Incorrect answer life deduction.
- Body pass-through, including repeated overlapping cells, with no life loss, pause, reset or question change from overlap alone.
- Three distinct answer apples remain available even when fewer than three body-free cells remain.
- Game over only when incorrect answers reduce lives to zero.

## UI Tests

- Home screen navigation.
- Classic mode selection.
- MDAS mode selection.
- Swipe gesture detection.
- No directional buttons displayed.
- Pause/resume.
- Game-over navigation.
- MDAS question and answer visibility.

---

# PART 6 — DEVELOPMENT ROADMAP

## Milestone 0 — Product Discovery and Technical Planning

Completed for the initial prototype: Classic/MDAS behavior, swipe controls, phone-portrait/tablet-landscape profiles and the final smooth snake rendering have been reviewed. Carry forward the tunable baseline in the [Android handoff](android-prototype-handoff.md). Difficulty progression and additional snake skins remain future work.

This is the historical discovery baseline. Current native progress and remaining validation are tracked in [the tracker](task-tracker.md); browser approval does not establish Android gameplay or performance.

## Milestone 1 — Android Project Foundation

- Create Kotlin Android project.
- Configure Jetpack Compose.
- Establish package structure.
- Create application theme.
- Implement navigation.
- Create basic home screen.
- Add the PLAY → mode selection → gameplay flow.

The agreed M1.7 delivery boundary was the non-playable navigation foundation in DD-009; gameplay followed in M2–M6. Implementation progress/checklists belong in the tracker, not this roadmap.

## Milestone 2 — Classic Game Engine

- Implement grid system.
- Implement snake movement.
- Implement direction handling.
- Implement apple spawning.
- Implement growth.
- Implement collision detection.
- Implement scoring.
- Write unit tests.

## Milestone 3 — Custom Snake Rendering

- Implement Canvas board.
- Draw continuous snake body.
- Draw snake spots.
- Draw snake head and face.
- Draw apples.
- Match the approved smooth-joins v3 snake in the current grid prototype.

## Milestone 4 — Classic Gameplay UI

- Connect game engine to Compose.
- Implement swipe gestures.
- Implement score display.
- Implement pause/resume.
- Implement game-over screen.
- Save best score using DataStore.

## Milestone 5 — MDAS Engine

- Implement mathematical expression generation.
- Implement expression evaluation.
- Implement answer generation.
- Implement distractor generation.
- Implement five-life system.
- Implement scoring.
- Write unit tests.

## Milestone 6 — MDAS Gameplay UI

- Display mathematical question.
- Display three answer apples.
- Add numerical labels.
- Implement correct/wrong answer handling.
- Display remaining lives.
- Implement results screen.

## Milestone 7 — Polish and Quality Assurance

- Test lifecycle behavior.
- Improve animations.
- Improve swipe responsiveness.
- Verify different screen sizes.
- Improve accessibility.
- Optimize rendering if necessary.
- Finalize portfolio documentation.

---

# PART 7 — PROJECT SCOPE

## Included in Version 1

- Android-only application.
- Kotlin.
- Jetpack Compose.
- Custom Canvas rendering.
- Classic Snake mode.
- MDAS Learning mode.
- Five-life system.
- Three answer apples.
- Swipe-only controls.
- Local high scores.
- Settings.
- Unit and UI testing.

## Excluded Unless Added Later

- iOS.
- Backend.
- User accounts.
- Cloud synchronization.
- Multiplayer.
- Online leaderboards.
- Advertisements.
- In-app purchases.
- Teacher dashboards.
- 3D graphics.
- Directional buttons.
- Real money, ads and daily gifts for coins. Coins, snakes and boards themselves were approved on 2026-12-24 ([DD-062](decisions/DD-062-coins-snakes-boards.md)); the mockup's THEMES button is only a visual reference.

---

# PART 8 — INSTRUCTIONS FOR THE NEXT CHATGPT CONVERSATION

You are continuing development of my personal Android game project called **Snake & Math**.

Read this PRD and [the Android prototype handoff](android-prototype-handoff.md), then inspect the linked current prototype, final snake previews and screen mockups. All references are in the repository; an uploaded screenshot is not required.

## Important Instructions

- We are building a native Android application using Kotlin.
- Use Jetpack Compose and Compose Canvas.
- Do not switch to React Native, Expo, or Flutter.
- Controls must use swipe gestures only.
- There are two game modes: Classic Apple and Math Fruits.
- MDAS starts with five lives and uses three answer apples, with one correct answer and two incorrect answers.
- Preserve the approved smooth body, tapered tail and blended original head from the current grid prototype.

## Development Approach

I want to understand the engineering decisions, not simply receive code.

When guiding me:

- Explain each command before asking me to execute it.
- Explain why we are choosing a particular library or architecture.
- Walk through the implementation step by step.
- Explain important Kotlin and Android concepts.
- Avoid jumping ahead to future milestones.
- Prefer clean, maintainable, testable code.
- Include unit tests where appropriate.
- Do not dump an entire application implementation at once.

## Where to Continue

Start with [AGENTS.md](../AGENTS.md), [the tracker](task-tracker.md) and its active proposal/task handoff. Preserve completed foundation work and the confirmed Home/title corrections. Follow the two-session protocol: proposal agreement, separate task approval, then implementation only in an authorized Session B. Dev agreed [P-005](requirements/P-005-play-mode-gameplay-flow.md); [T-005](requirements/T-005-play-mode-gameplay-flow.md) is separately approved for `sol-medium` execution in a new Session B. This document reconciliation does not start implementation.
