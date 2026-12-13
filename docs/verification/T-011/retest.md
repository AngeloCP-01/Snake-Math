# T-011 two-phone retest handoff

Use the **same debug APK** on both phones:
[snake-math-t011-debug.apk](apk/snake-math-t011-debug.apk).
The standard output is `app/build/outputs/apk/debug/app-debug.apk`; the retained
copy has identical bytes and is ignored by git.

- SHA-256: `2376d2fbee526717758aebcfd4767f35c3091e1db68306e8c3bd3394f35f0962`.
- Package `com.acp.snakemath`, debug variant, version 0.1.0 / code 1.
- Source base `ac44a7dd088e1546ea3b9fb935df0ed3cc75be51`, uncommitted T-011 diff
  on `feature/t011-renderer-performance`; runtime source hashes and app/test APK
  hashes are in [setup.json](setup.json). Existing planning edits are preserved.
- Install by opening this APK on the phone and accepting the Android installer,
  or use `adb -s <phone-serial> install -r <absolute-path-to-apk>` on a connected
  authorized phone. Installation/retesting on these phones has not been performed
  by this session. Do not clear app data as part of the retest.

On each phone, check Home → PLAY → CLASSIC starts with head + body + tail (three
cells). Swipe to play, grow, then Pause → RESTART; it should return to a three-cell
READY round with score zero. Reach results and use TRY AGAIN to check the same
reset. Compare short play and a longer grown snake at the unchanged speed; note
when lag occurs and whether an interruption pauses until explicit RESUME.

Record phone model, Android version, RAM and observations. Vivo Y04 Android 15 /
4GB is Dev-reported. Lenovo Y70 Android/RAM and both updated-APK outcomes remain
unknown. This APK changes the starting length; it contains **no retained renderer
optimization**. Emulator/debug evidence does not establish physical/release
smoothness. Later feedback is qualitative, not a controlled speedup measurement.
