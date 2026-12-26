# T-049 Home with both modes on it

**Owner:** Dev with Claude · **Created:** 2026-12-26 · **Source:** Dev, 2026-12-26: "lets redesign the homescreen actually since the best scores arent that good", then "lets go with the C ... do the home resdesign first". Decision [DD-069](../decisions/DD-069-modes-on-home.md).

## Requirement
Home shows one card for each mode with its fruit, name, best score and play button. The screen CHOOSE A MODE is gone.

## Steps
1. Home: coins, logo, mascot, the two mode cards, SHOP and SETTINGS, as in the picture. All cards and buttons share one width. PLAY, the box BEST SCORES and the line "A little game of growth" go.
2. The whole card starts the mode: Classic starts the game, Math Fruits opens the level screen. The round button sinks while the card is pressed. The "i" opens the explanation that CHOOSE A MODE had.
3. The level screen goes back to Home and still remembers the chosen level.
4. Remove what nothing uses any more: the mode screen, its pictures, texts, sizes and tests. Move its still valid checks to Home.
5. Records: AGENTS, PRD, architecture, design system and tracker.

## Definition of done
- [x] Home looks like the picture on a phone, a small phone (320 x 568) and a tablet (1024 x 768), measured in screenshots.
- [x] Nothing is cut off or overlaps, also with text at 2.0, and four-digit scores fit.
- [x] Classic starts with one tap from Home, Math Fruits with two.
- [x] Back from the level screen opens Home. HOME on the pause and results cards opens Home.
- [x] TalkBack gets for each mode one button with name and best score, and a separate button for the explanation.
- [x] Unit tests and the phone tests for Home, levels and navigation: 0 failed. Lint: 0 errors.

## Existing behaviour that must not change
- Rules, points, coins, saved data and speed.
- The level screen's look, the explanations' text, the shop and the settings.
- A best score that can't be read shows a dash. While it loads it stays blank.

## Files and lines that matter
- `app/src/main/java/com/acp/snakemath/feature/home/HomeScreen.kt` — the screen
- `app/src/main/java/com/acp/snakemath/feature/modes/` — goes away
- `app/src/main/java/com/acp/snakemath/app/navigation/SnakeMathNavHost.kt` — the way to the games

## Reference
![Home on three sizes](../design-system/home-redesign/chosen.png)

## Out of scope
- Fewer coins and achievements. They come next, each with its own proposal.
