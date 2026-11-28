# P-006 Non-scrolling Modes layout — proposal

**Proposed by:** Codex, following Dev's Modes redesign request · **Date:** 2026-11-28 · **Status:** agreed on 2026-11-28 by Dev for advancing the chosen direction to task review (“proceed with the task file”).

**Agreement boundary:** The separate screen, CLASSIC/MDAS labels, no-scroll direction and identical per-role phone/tablet button dimensions are settled. [DD-012](../decisions/DD-012-bounded-entry-screen-direction.md) records them. Exact control dimensions, guidance presentation and changed MDAS Back behavior are concrete recommendations in [T-006](T-006-bounded-mode-difficulty-flow.md), requiring separate task review/approval; this status does not claim those formerly open details or implementation were approved.

**Subsequent task approval (2026-11-28):** Dev explicitly requested starting T-006 implementation with `$ui-ux-pro-max`. Its highlighted choices are now approved, including the fixed sizes and selected-guidance presentation. [DD-013](../decisions/DD-013-mdas-difficulty-back-path.md) records the accepted MDAS Back change. Dev directed work to begin in this conversation; no new user conversation or verified runtime model switch is implied. Earlier review language below records the planning stage.

**Roadmap scope:** M1.7 follow-up design for the native Modes screen and its MDAS difficulty step. Dev prefers non-scrolling screens and fixed-size buttons throughout the app. This draft applies that direction to these two entry screens. Each other screen's layout belongs to its own approved scope.

**User direction, 2026-11-28:** Dev chose a separate difficulty screen, the Modes action labels **CLASSIC** and **MDAS**, and identical button dimensions across phones and tablets. Interpret dimensions in native dp, shared across device profiles per button role; CLASSIC and MDAS share the same primary size. Exact values and the remaining proposal are open for review.

**Planning profile and tools:** Project-requested `sol-high`. Exact runtime model ID and profile mapping are unavailable. Local Superpowers brainstorming and writing-plans instructions were read from version 7.0.1 in the Windows Codex plugin cache. Dev authorized the transition to task drafting; T-006 requires separate review/approval before a new implementation session.

**Research accounting:** One known contributing planning conversation on 2026-11-28. The research and read-only builder contexts were each requested as `gpt-6.2-sol`/high; their runtime identities are independently unknown. These contexts are not separate user conversations. No implementation or new native-fit evidence is claimed.

## 1. Purpose, as I understand it

- **For whom:** Players choosing Classic Apple or MDAS Learning, including children aged 6–12 and players who enlarge Android text. Ages guide difficulty choice. [PRD §2.2](../snake-math-prd.md#22-mathematical-question-generation).
- **Problem:** The current screen can put choices, PLAY MDAS and Back to Home below the visible area. On the 320 × 568dp reference phone at 150% text size, Android captures show the top and bottom of the same scrolling composition. The two PLAY actions also size to their content and available space, within theme limits. [T-005 native evidence](../verification/T-005/README.md), [ModesScreen](../../app/src/main/java/com/acp/snakemath/feature/modes/ModesScreen.kt), [PrimaryButton](../../app/src/main/java/com/acp/snakemath/core/ui/components/PrimaryButton.kt).
- **Business value:** Make the mode choice and onward actions easy to find in one view while retaining the learning guidance and the game's visual identity.
- **Source of this understanding:** Dev's 2026-11-28 request, the [tracker](../task-tracker.md), [P-005](P-005-play-mode-gameplay-flow.md), [T-005](T-005-play-mode-gameplay-flow.md), and the existing [design system](../design-system/README.md).

## 2. Hypothesis

A bounded Modes layout can keep the two choices, each mode's best score, and the navigation actions in view. Start with stacked phone cards and side-by-side tablet cards where the post-inset width and height permit. Keep the forest background, rounded panels, Baloo 2 and Nunito typography, and raised lime primary action treatment. Use spacing, shorter copy and optional decorative elements to free room for readable text. Adopt a fixed button size by role within the agreed layout, with a measured hit area at least 48 × 48dp. [Design tokens](../design-system/tokens.json), [DD-008 Home precedent](../decisions/DD-008-home-fits-without-scrolling.md).

Home's PLAY opens Modes. **CLASSIC** goes directly to the Classic entry. **MDAS** opens a separate difficulty screen with Easy, Medium and Hard and their age and skill guidance. On that screen, a choice updates the visibly and accessibly selected level. A primary action, proposed label **PLAY**, opens the MDAS entry with that level. The separate screen and bounded layout would supersede the inline selector and scroll permission in [DD-010](../decisions/DD-010-mdas-entry-difficulty.md) upon proposal agreement.

Proposed Back behavior follows the entry flow in reverse: MDAS entry returns to difficulty selection, then Modes, then Home. The existing explicit **Back to modes** and **Home** actions still go to their named destinations. Classic entry returns to Modes. For each Modes visit, initialize Easy and retain the player's selection on any return to difficulty selection, including after opening either entry and across same-process Activity recreation. Returning Home discards the visit, and a new process starts at Home. Review the additional Back step and the difficulty screen's explicit Back label before agreement. State ownership and the exact route will be specified in the approved task plan. [DD-009](../decisions/DD-009-m17-navigation-foundation.md), [DD-010](../decisions/DD-010-mdas-entry-difficulty.md), [DD-011](../decisions/DD-011-shell-process-restoration.md).

The proposed MDAS **system Back → difficulty** path would supersede DD-009's **system Back → Modes** clause for MDAS only. Preserve explicit Back to modes/Home, Classic system Back to Modes and invalid-entry recovery to one Modes entry. This formerly open clause is highlighted in T-006 for explicit review; DD-009 is not marked superseded until that choice is accepted.

**Concrete task-review recommendation:** T-006 uses one selected-level guidance area consistently at every font scale, with all three fixed choice rows visible. It proposes 224×56dp primary controls, 224×48dp choices and a 48×48dp header Back icon. These resolve planning ambiguity without claiming prior user approval; the task remains draft until reviewed. Shared state stays with the Modes back-stack entry via its SavedStateHandle, collected at the Difficulty boundary using lifecycle-aware Compose APIs already present in the resolved AndroidX family. No game ViewModel, repository or navigation migration is needed.

### Android research

- **Touch area and visible shape.** Android's Compose guidance points to Material's 48dp minimum interaction size. Foundation's `clickable` can expand a small hit area past its drawn bounds. Reserve enough layout space for each action or choice so nearby targets cannot overlap. The drawn pill or indicator can be smaller if its independently measured interactive area is at least 48 × 48dp. [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults#minimum-touch-target-sizes).
- **Font size.** Android 14 supports up to 200% system font scaling and uses a nonlinear curve. Android recommends native UI testing at maximum font size even when text uses `sp`. Fixed-size frames need room for the measured label, icon and padding at the supported scales. A button's minimum hit area alone says nothing about label fit. [Android 14 font scaling](https://developer.android.com/about/versions/14/features#non-linear-font-scaling).
- **Available space.** Compose can read its local parent constraints with `BoxWithConstraints`. Android treats window width and height independently, and safe drawing insets consume some of that space. For example, a 320dp-wide window leaves at most 288dp after 16dp gutters on both sides, before side insets or panel padding. A 296dp button cannot fit there at its full width. Validate all proposed dimensions within the actual allocated spaces. [Compose layout basics](https://developer.android.com/develop/ui/compose/layouts/basics), [Window size classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes), [Window insets](https://developer.android.com/develop/ui/compose/system/insets), [Modifier constraints](https://developer.android.com/develop/ui/compose/layouts/constraints-modifiers).
- **Custom components.** Compose documents building a custom design system from public APIs. The existing layout, text, selection and click APIs can support this design and accessibility behavior within the branded theme. The proposal requires no Material dependency or migration. [Custom design systems in Compose](https://developer.android.com/develop/ui/compose/designsystems/custom), [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).

Context7 resolved the official Jetpack Compose guides as `/websites/developer_android_develop_ui_compose`. Separate Kotlin queries covered touch targets, layout constraints and font scaling. The bounded layouts are project design recommendations based on those constraints. Native fit is still to be verified.

### Skill shortlist

Discovery on 2026-11-28 checked the skills.sh directory, Skills CLI searches for `android design` and `jetpack compose`, and each shortlisted skill's source instructions. Reported install/star counts are discovery snapshots, not guarantees of correctness. Dev subsequently installed both shortlisted design skills. Their local instructions and supporting resources are now verified readable and applied alongside brainstorming/find-skills/research.

**Local verification and application (2026-11-28):** `C:/Users/ThinkPad/.agents/skills/mobile-android-design/SKILL.md` and `references/details.md`; `C:/Users/ThinkPad/.agents/skills/ui-ux-pro-max/SKILL.md`, `references/quick-reference.md`, `references/pro-rules.md` and `scripts/search.py` were read/run locally. Exact installed revisions are unknown. The first UX query, `button label wraps`, returned mixed results; a narrower retry, `compact label overflow --domain ux`, matched the intended compact-label problem. The Compose stack query returned general constraint/theme guidance, not a verified recipe for fitting a fixed button at maximum system text size. Use native measurement and the cited Android guidance for that acceptance decision.

Applied design principles: keep short action labels on one line; preserve fixed outer button bounds during press feedback; reserve safe areas and non-overlapping 48dp targets; use the existing theme/type tokens; adapt card composition and spacing around the controls rather than enlarging buttons on tablets. Skill examples/defaults do not override the approved custom theme, no-scroll requirement, selected fixed-size policy or pinned stack.

| Skill / source | Verified fit and limitations | Discovery snapshot |
|---|---|---|
| [`wshobson/agents@mobile-android-design`](https://skills.sh/wshobson/agents/mobile-android-design) — recommended native reference | Covers Compose layout, state, native accessibility and phone/tablet patterns. Its [source instructions](https://github.com/wshobson/agents/blob/main/plugins/ui-design/skills/mobile-android-design/SKILL.md) and linked `references/details.md` were inspected. Keep our custom forest theme, typed navigation and pinned versions; do not adopt its dynamic-color/MaterialTheme defaults or code examples blindly. | 27.3K reported installs; source repository about 43K stars |
| [`nextlevelbuilder/ui-ux-pro-max-skill@ui-ux-pro-max`](https://skills.sh/nextlevelbuilder/ui-ux-pro-max-skill/ui-ux-pro-max) — optional visual-review companion | The original [source skill](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill/blob/main/.claude/skills/ui-ux-pro-max/SKILL.md) includes a `jetpack-compose` search stack and hierarchy, spacing, typography and interaction guidance. Use targeted queries within the existing brand. Generic web guidance such as 44px targets must yield to Android dp guidance and the project's 48dp minimum. | 477.1K reported installs; source repository about 155K stars |
| [`android/skills@adaptive`](https://skills.sh/android/skills/adaptive) — examined, not a drop-in recommendation | Official Google-authored [source skill](https://github.com/android/skills/blob/main/jetpack-compose/adaptive/SKILL.md) currently requires Navigation 3 and prescribes newer/experimental APIs for parts of its workflow. Our host uses Navigation Compose 2.9.7 and the pinned 2025.11.01 BOM. Do not add a navigation/toolchain migration to this screen redesign to satisfy a skill. | 3.3K reported installs; official repository about 10.8K stars |

Discovery install commands are retained for reproduction; Dev has now installed these two skills:

```powershell
npx skills add wshobson/agents --skill mobile-android-design
npx skills add nextlevelbuilder/ui-ux-pro-max-skill --skill ui-ux-pro-max
```

These are agent tools, not Android app dependencies. Their guidance does not replace primary Android documentation or approve new runtime dependencies, fonts, colors or assets. The smaller `ehmo/platform-design-skills@android-design-guidelines` was also inspected (2.1K installs, roughly 650 repository stars); its mandatory dynamic-color/theme-setting direction conflicts with the existing brand and scope, so it is not selected as the primary guide.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Bounded native Modes and difficulty layouts for the agreed phone/tablet and text-size range | Make essential content visible and usable without scrolling |
| Fixed visual dimensions per button role, identical across phone/tablet profiles, with independent 48 × 48dp minimum hit areas | Apply Dev's chosen size policy and keep actions easy to tap |
| Classic Apple and MDAS Learning cards, independently labeled bests, **CLASSIC** and **MDAS** actions, and wrap-aware Classic guidance | Preserve recognizable mode cards and the honest unavailable-score state |
| Separate MDAS difficulty screen with an accessible selection group and readable PRD age/skill guidance for all three levels | Keep difficulty choice informed without collecting ages |
| Native size/scale, interaction and navigation evidence | Verify fit, readable labels and focus under the same constraints players use |

| Out (later) | Why it can wait |
|---|---|
| Visual redesigns of Home, Settings, game-entry placeholders and future screens | This review covers Modes and its difficulty step. DD-008 continues to govern Home |
| Playable gameplay, scoring persistence, generation limits, levels or rules changes, loading or theme selection | The accepted M1.7 boundary leaves these to other milestones |
| New assets, dependency upgrades or a Material migration | The current native components and design assets support the proposal |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Mode | Player | Require an explicit choice | Players can choose either experience |
| MDAS difficulty | Player | Easy on a fresh Modes entry | Choose for current skills, with age bands as guidance |
| Font scale and safe drawing area | Android and player | Honor the current system settings and window bounds | System text preferences and available content area vary |
| Entry screen button dimensions | Design, after review | One fixed dp size per role, shared across phones/tablets | Exact dimensions remain subject to narrow-screen and enlarged-text measurement; changing device class does not select a different size |

## 5. Decisions I have made

The inherited decisions below carry their original approval. Other design choices in this draft are recommendations for Dev's review.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Dev chose a separate MDAS difficulty screen and **CLASSIC** / **MDAS** action labels on Modes | Explicit selections during 2026-11-28 proposal review | Product decision |
| Dev chose identical button dimensions across phones and tablets; CLASSIC and MDAS share one primary size | Explicit reply “identical dimensions” on 2026-11-28 | Product decision |
| Keep Classic entry direct and pass only the selected MDAS level to its mode entry | Existing navigation and non-playable destination boundary in [DD-009](../decisions/DD-009-m17-navigation-foundation.md) and [DD-010](../decisions/DD-010-mdas-entry-difficulty.md) | Product decision |
| Keep selection scoped to the current Modes visit and through same-process recreation. Retain on return from either mode. Reset to Easy after Home and launch every new process at Home | Existing selection lifetime and fresh-process policy in [DD-010](../decisions/DD-010-mdas-entry-difficulty.md) and [DD-011](../decisions/DD-011-shell-process-restoration.md) | Product decision |
| Keep navigation state and guarded callbacks at the existing typed host boundary | The screen renders state and emits user actions. Reuse the current owner and safeguards for stale or repeated calls. [Architecture §5](../architecture.md#5-navigation-and-screen-ownership), [navigation host](../../app/src/main/java/com/acp/snakemath/app/navigation/SnakeMathNavHost.kt) | Yes, if later ownership needs warrant it |
| Recommend sizing specific to these entry screens, using the existing colors, fonts and button treatment | Retain the Home component behavior established under [DD-008](../decisions/DD-008-home-fits-without-scrolling.md) while testing the new size contract | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. How should difficulty guidance appear within the no-scroll layout?

| Option | What it costs / means |
|---|---|
| A — All three choices inline, with guidance for the selected level | Preserves the current number of steps. Players compare guidance by changing the selection. The longest description determines the space to budget |
| B — All three choices and all guidance inline | Players can compare all age/skill descriptions at once. The enlarged text and separate touch areas need the most vertical space |
| C — A separate bounded MDAS difficulty step | Gives guidance room for comparison. Adds an action before MDAS entry and requires defined Back, focus and recreation behavior for the step |

**Selected for this draft:** Dev chose C on 2026-11-28. Use the separate screen to give the three choices and their guidance space. Record the superseding decision after proposal agreement under the Session Protocol.

### D2. What should “fixed-size buttons” mean across layouts?

| Option | What it costs / means |
|---|---|
| A — Same dp width and height per role on phone and tablet | The shared size must fit the narrowest supported layout and the longest scaled label. Wider windows retain the same button size |
| B — Fixed dp sizes per role and layout profile | Keeps sizes stable within an approved layout and permits a wider tablet button. Introduces a small set of design tokens |

**Selected for this draft:** Dev chose A on 2026-11-28 (“identical dimensions”). Share each button role's dp dimensions across phones and tablets, without tablet-specific enlargement. CLASSIC and MDAS use the same primary dimensions. As a starting mockup candidate, compare a **224 × 56dp** primary button (total outer bounds, including the raised lip), with a smaller button label style than Home's 38sp PLAY text. This is an agent proposal, not a measured or approved final size. Difficulty choice rows and navigation controls have distinct roles; agree their dimensions through the same visual review rather than assuming every kind of control must be identical.

## 7. How we will know it works

- On **320 × 568dp** and **390 × 844dp** portrait phones and a **1024 × 768dp** landscape tablet, Modes and difficulty selection both fit inside the safe drawing area at **100% and 150%** text size. Also verify **200%** using the maximum system font size on Android 14 or later. Confirm the supported bounds, scales and fallback policy before task approval. Record full window size and applied insets separately. [T-005 baseline matrix](../verification/T-005/README.md), [Android 14 font testing](https://developer.android.com/about/versions/14/features#non-linear-font-scaling).
- Within each reviewed layout, Modes shows both card labels and independently labeled scores, **CLASSIC**, **MDAS**, and accessible Back to Home fully in view without a swipe or scroll. The difficulty screen keeps all three choices, selected state, primary action and Back fully in view. The concrete T-006 review recommendation uses one selected-level guidance area consistently at every scale, with every full description accessible by selecting its level. This replaces the earlier all-descriptions-at-once preference as the plan recommendation, not as an already confirmed user choice. Check Easy, Medium and Hard in turn, including wrapping guidance and available/unavailable scores. Native compact/200% fit remains to be measured; if it fails, return to design review rather than silently changing sizes, copy or scrolling policy.
- Measure buttons against the agreed fixed visual sizes and ≥48 × 48dp hit areas. Assert identical dp width/height for each role on phone and tablet, and equal CLASSIC/MDAS outer bounds. Check pressed feedback keeps those outer bounds stable. Verify actual text layout and unclipped element bounds, non-overlapping targets, readable labels, focus order and announced selected state. Keep a visible selection cue in addition to color. Verify at least one native enlarged-text view and keep preview evidence distinct from device behavior. [Home fit false-positive history](../issues/ISS-004-home-fit-checks-use-clipped-bounds.md), [Compose testing patterns](https://developer.android.com/develop/ui/compose/testing/common-patterns).
- Check direct Classic entry, **MDAS** opening difficulty selection, entry with the chosen level, selection without navigation, the agreed Back/Home behavior, stale and repeated actions, same-process recreation and fresh-process Home. Keep the shared Home layout and title regressions passing. Android Studio preview/sync and supported device/rotation gaps remain tracked in [ISS-006](../issues/ISS-006-t005-native-acceptance-gaps.md).

## 8. Risks and what I do not know yet

### Implementation fit revision — agreed by Dev (2026-11-28)

The original bounded Modes composition fails native text-fit checks at **320×568dp, 150%/200%** even after reducing optional spacing. The larger phone and tablet profiles pass; the separate Difficulty candidate passes all nine injected size/font profiles with each selected level's complete guidance. These are finite native layout tests, not real-system 200% acceptance. See [ISS-007](../issues/ISS-007-bounded-entry-text-fit.md) and [evidence](../verification/T-006/README.md).

**Recommended revision:** keep both rounded Modes cards, their complete **CLASSIC APPLE / MDAS LEARNING** titles, independently labeled gold bests, fixed **CLASSIC / MDAS** actions and the header Back arrow. Place an accessible **48×48dp information icon beside each score**; give it the name “About Classic Apple” or “About MDAS Learning”. Open a bounded, non-scrolling information dialog containing that mode's title, its **unchanged full existing description**, and a 48dp-minimum Close action. Close/system Back dismisses the dialog and returns focus to its originating icon. Opening/dismissing information does not navigate or change the selected difficulty. Use this presentation consistently on phone and tablet, at every font scale.

Dev selected “Use the information dialogs (Recommended)” after reviewing the native fit failure. This moves explanatory copy behind an explicit action; it does not shorten the copy, alter game rules, change the approved fixed control sizes, add scrolling or replace the theme. Implement the agreed revision in the current T-006 scope and add dialog interaction/layout coverage. Native fitting and dialog accessibility still need verification before claiming it works. T-006 step 6's return-to-review gate was observed.

**Read-only builder check:** A fresh reviewer found no additional material user questions beyond the open sizing, primary references, Back and compact/max-font fallback choices. The draft now explicitly identifies the DD-009 Back change and treats simultaneous guidance at compact 200% as unverified. This check is document review, not native validation or approval.

- **Fit at the largest text size.** Fixed visual bounds, arbitrary text length, tiny windows and a strict no-scroll composition cannot all be guaranteed together. Decide which presentation adapts first if labels or required controls fail the agreed native matrix. Reflow and shorter approved copy are options. Text clipping, shrinking away the user's font preference and overlapping targets fail the proposal.
- **Fit and sizing details.** The exact dimensions, minimum supported safe drawing area and final layout breakpoint depend on native text measurement and user review. Current T-005 API 34 tests verified reachability with scrolling at 100%/150%. A no-scroll or 200% result requires new evidence. [T-005 verification](../verification/T-005/README.md).
- **Additional screen behavior.** Review the proposed guidance visibility, Back path, focus and action label for difficulty selection, including return through the existing recreation and fresh-process policies.
- **Reference and evidence.** The current [phone Modes](../design-system/previews/phone-modes.png) and [tablet Modes](../design-system/previews/tablet-modes.png) establish visual precedent. Choose a primary reference for each revised layout during review. Existing [native captures](../verification/T-005/captures) establish the baseline only.
