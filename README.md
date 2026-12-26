# Snake & Math

A native Android Snake game with two modes, written in Kotlin and Jetpack Compose.

![Home, Classic on the candy board and the levels of Math Fruits](docs/verification/T-049/screens.jpg)

- **Classic Apple:** eat, grow and don't bite yourself. The snake may leave the board on one side and comes back on the other.
- **Math Fruits:** solve the question and eat the fruit with the right number. Easy, Medium and Hard are for about ages 6 to 7, 8 to 9 and 10 to 12. A wrong answer costs one of five lives.
- **Coins and shop:** both modes give coins for six snakes and six boards. There is no real money, no ads and no account.
- **Six living boards:** grass, snow, desert, night, candy and stone. The snake leaves a trail, and every board has its own food and its own small animal.
- Everything stays on the device: best scores, coins and settings.

![The six boards](docs/verification/T-047/boards.jpg)

## How it is built

- **One module, separate parts.** The rules of the game and the math are plain Kotlin without Android, so they are tested without a phone. Screens show the state of a ViewModel and send events back.
- **Everything on the board is drawn in code** on a Compose Canvas. The snake is one continuous shape made of triangles, which keeps very long snakes smooth.
- **Saved with DataStore.** Coins and purchases are written together, so a coin can't be lost or counted twice by a repeated save.
- **Made for different people and phones:** phones and tablets, text up to twice the normal size, and TalkBack in the menus.

More in [the architecture](docs/architecture.md), [the design system](docs/design-system/README.md) and [the decisions](docs/decisions/).

## Status

Version 0.1.0, not released yet. [The task tracker](docs/task-tracker.md) shows what is done and what is open. [T-048](docs/worklog/T-048-2026-12-26.md) has the results of the final checks.

## Build it

You need Android Studio for Android Gradle Plugin 9.4.0, JDK 25 to run Gradle, and the Android SDK Platform 36 with Build Tools 36.0.0. The checked-in wrapper downloads Gradle 9.6.0. The app runs on Android 6 (API 23) and newer.

Open the repository in Android Studio and choose the JDK under **Settings > Build, Execution, Deployment > Build Tools > Gradle**. In a shell, set `JAVA_HOME` and `ANDROID_HOME` first. Don't commit these paths.

```powershell
.\gradlew.bat :app:testDebugUnitTest                    # unit tests
.\gradlew.bat :app:lintDebug                            # code checks
.\gradlew.bat :app:assembleDebug                        # app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat :app:connectedDebugAndroidTest            # phone tests, needs an emulator or a phone
.\gradlew.bat :app:assemblePacing -PsmPacing=true       # as fast as the release, signed for testing
```

On macOS and Linux use `./gradlew`. The release build is not signed yet.

To try the shop, add `-PsmTestCoins=3000` to the last command. Only this test build can start with coins.

## Credits

Music by Komiku and sounds by Kenney, both CC0. Fonts: Baloo 2 and Nunito, with their licences in the app. See [the audio sources](docs/assets/audio-sources.md) and [the font sources](docs/assets/font-sources.md).
