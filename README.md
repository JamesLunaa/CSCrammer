<p align="center">
  <img src="docs/logo.png" alt="CSCrammer logo" width="160">
</p>

<h1 align="center">CSCrammer</h1>

<p align="center">An offline reviewer for the Philippine Civil Service Exam (CSC).</p>

<p align="center">
  <img src="docs/demo.gif" alt="CSCrammer demo: answering a quiz question, the five subjects, and offline use" width="800">
</p>

---

CSCrammer comes with 2,500 practice questions across the five CSC exam subjects. Install it and start reviewing right away: no account, no internet, and nothing to import.

## Features

- **Quick review:** 10 random questions from any subject, with instant feedback and explanations.
- **Practice:** choose a subject, topics, difficulty and how many questions.
- **Mock exam:** a full 170-item exam in 3h 10m, or a 50-item mini in 55 minutes. It has a timer, a question navigator and flags, and submits itself when time runs out. You need 80% to pass.
- **Review:** re-drill questions you got wrong, plus any you bookmarked.
- **My questions:** write your own questions with four choices, an answer key and an explanation. They join Practice, Quick review and mock exams, and you can drill them on their own. App updates keep them.
- **Progress:**
  - overall accuracy
  - accuracy per subject
  - weakest topics
  - daily streak
  - session history
- **Settings:** dark theme (the default), day theme, or follow the system. You can also reset your progress.

Subjects: Verbal Ability, Numerical Ability, Analytical Ability, General Information, and Philippine Constitution & Public Service Ethics.

Everything stays on your phone. The app asks for no permissions and never connects to the internet.

## Requirements

- Android 8.0 (API 26) or newer, or Windows 10/11 (64-bit). The Windows installer includes its own Java runtime.
- To build: JDK 17 or newer, and the Android SDK with platform 37

## Building

```sh
./gradlew assembleDebug        # debug APK
./gradlew :desktopApp:run      # desktop version (Windows, Linux, macOS)
./gradlew test                 # unit tests
./gradlew connectedAndroidTest # instrumented tests (needs a device or emulator)
./gradlew lint
```

### Release builds

Release builds use R8 to shrink the code. To sign them, copy `keystore.properties.example` to `keystore.properties` and fill in your keystore details. Git ignores this file. Without it, release builds come out unsigned.

```sh
./gradlew assembleRelease   # APK
./gradlew bundleRelease     # Android App Bundle for Google Play
```

### Windows installer

The Windows installer is an MSI built with `jpackage`, which only runs on Windows:

```sh
./gradlew :desktopApp:packageMsi        # on Windows: desktopApp/build/compose/binaries/main/msi/
./gradlew :desktopApp:createDistributable  # any OS: the app folder with its trimmed Java runtime
```

GitHub Actions (`.github/workflows/windows.yml`) builds it on a Windows runner for pull requests that touch desktop code, and attaches it to each published release. It installs per user (no admin rights) and keeps data in `%APPDATA%\CSCrammer`. It isn't code-signed, so Windows SmartScreen shows an "unknown publisher" warning.

### Publishing a release

`scripts/release.sh` builds the signed APK on your machine and publishes it as a GitHub release, so the signing key never leaves your computer. Publishing the release then starts the Windows workflow, which attaches `CSCrammer-v<version>.msi` a few minutes later. It needs the [GitHub CLI](https://cli.github.com/) (`gh`), logged in.

1. Bump `cscrammer.versionCode` and `cscrammer.versionName` in `gradle.properties` (shared by the APK and the MSI).
2. Add a `## [<version>]` section to `CHANGELOG.md`.
3. Merge to `master`, then check out `master`.
4. Run:

```sh
scripts/release.sh --dry-run 1.2   # checks, tests and builds, but doesn't publish
scripts/release.sh 1.2             # same, then asks before creating the release
```

It stops early if the tree isn't clean, `master` isn't in sync with GitHub, the version or changelog doesn't match, or the tag already exists. It then runs the unit tests, builds and verifies the signed APK, copies it to `dist/CSCrammer-v<version>.apk`, and creates the release with that version's changelog section and the APK's SHA-256 checksum.

## Tech stack

Kotlin Multiplatform with Compose Multiplatform (Material 3), Navigation Compose, Room, DataStore, and Coroutines/Flow. App code lives in the `shared` module; `app` is the Android shell. The questions are bundled in `shared/src/commonMain/composeResources/files/questions.csv` and loaded into Room the first time the app starts.

## License

Copyright (C) 2026 Jose Cynon Luna

The source code is licensed under the [GNU General Public License v3.0](LICENSE). You may use, change and share it, but any version you distribute must also be released under GPL-3.0 with its source code.

**Exceptions:**

- **Question bank** (`shared/src/commonMain/composeResources/files/questions.csv`): included for review purposes only. It is not covered by the GPL, and no other license is granted for it.
- **Archivo font:** © The Archivo Project Authors, licensed under the [SIL Open Font License 1.1](shared/src/commonMain/composeResources/files/OFL-Archivo.txt).

## Disclaimer

CSCrammer is not affiliated with or endorsed by the Civil Service Commission of the Philippines. Practice questions may differ from those on the actual exam.
