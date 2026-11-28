# ISS-008 Entry actions lack visible keyboard focus

**Found by:** Final read-only T-006 reviewer · **Date:** 2026-11-28 · **Status:** fixed in [6c074ed](https://github.com/AngeloCP-01/Snake-Math/commit/6c074ed17b9f30ee454d77a723a2d98049a46fd4), [PR #5](https://github.com/AngeloCP-01/Snake-Math/pull/5); native pixel/geometry regression and final 52-test suite passed

## Symptom

CLASSIC, MDAS, Difficulty PLAY and dialog CLOSE can receive input focus without a visible focus indication. A keyboard/D-pad user cannot tell which action is focused.

## Cause

The custom entry primary button disables the default clickable indication and originally observed only press interactions. It did not draw focus feedback.

## How to recognise it again

`EntryControlsTest.keyboardFocusIsVisibleInsideStableBounds` requests keyboard mode/input focus and compares actual captured pixels before/after focus. The observed red run reports `Keyboard focus must visibly change the rendered button; changed=0`. [Native red](../verification/T-006/focus-outline-red.xml).

## Fix or workaround

Observe focus through the same interaction source as the clickable and draw a contrasting cream outline inside the existing bounds. Keep the approved 224×56dp measurement unchanged. Verify rendered feedback and stable geometry, then run the complete suite. Dialog input-focus tests must use keyboard activation; touch dismissal and TalkBack accessibility focus are separate behaviors/evidence.

## Related

- [T-006](../requirements/T-006-bounded-mode-difficulty-flow.md)
- [T-006 verification](../verification/T-006/README.md)
- [T-006 worklog](../worklog/T-006-2026-11-28.md)
