# Organizer

[![Android CI](https://github.com/K1NGS1LVER/downloads-organizer/actions/workflows/android-ci.yml/badge.svg)](https://github.com/K1NGS1LVER/downloads-organizer/actions/workflows/android-ci.yml)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/language-Java%2017-orange?logo=openjdk&logoColor=white)

Android app that keeps `/sdcard/Download` clean by sorting loose files into category folders under `Download/Things/`.

Organizer ports the rules from the `organize.sh` shell script and adds a one-tap UI, a dry-run preview, a permission gate, and undo that survives app restarts.

<p align="center">
  <img src="docs/screenshot.png" alt="Organizer app showing the Ready to organize state" width="320">
</p>

## Features

- **One primary action**: **Organize Downloads** sorts every loose file in `Download` into the right `Things/` folder.
- **Preview**: shows exactly what would move without moving, renaming, or creating anything.
- **Undo**: restores the last run in reverse order, including after the app is closed and reopened.
- **Safe moves**: movers never overwrite existing files, and name collisions get a timestamp suffix.
- **Partial download protection**: in-progress files, hidden files, system junk, and subdirectories are left alone.
- **Result details**: shows processed, moved, and skipped counts, per-category totals, moved files, and any errors.
- **Lightweight UI**: plain Android framework views with no AppCompat or Material dependency.

## Categories

Files are classified in the order below, so earlier rules win when a filename matches several categories.

| Category | Destination under `Download/Things/` | Typical matches |
| --- | --- | --- |
| Audio EQ | `Audio_EQ` | `.eq`, `.eqf`, `.feq`, `.peq`, `.v4a`, `.irs`, Wavelet or equalizer configs |
| Certificates | `Certificates` | Keys and certificates, plus resumes, invoices, IDs, transcripts, and similar documents |
| Encrypted | `EncFS_Staging` | `.gpg`, `.pgp`, `.asc`, `.age`, `.enc`, `.encfs`, `.kdbx`, and similar containers |
| Manga | `Mangas` | `.cbz`, `.cbr`, comic archives, and manga or chapter PDFs, EPUBs, and archives |
| ROMs | `Gba ROMs` | `.gba`, `.gbc`, `.nds`, `.snes`, `.n64`, `.3ds`, patches, and named ROM hacks |
| Books | `Books` | `.epub`, `.pdf`, `.mobi`, `.azw3`, `.djvu`, `.fb2`, `.fb2.zip` |
| Audio | `Audio staging ` | `.mp3`, `.flac`, `.opus`, `.m4a`, playlists, lyrics, and cue sheets |
| Video | `Video staging ` | `.mp4`, `.mkv`, `.webm`, `.m3u8`, `.mpd`, subtitles |
| Images | `Wallpapers` | `.jpg`, `.png`, `.webp`, `.heic`, `.gif`, `.svg`, raw camera formats |
| Everything else | `Useful` | APKs, archives, code, spreadsheets, fonts, and unmatched files |

`Audio staging ` and `Video staging ` intentionally keep their trailing spaces to match the folders created by the existing shell script.
`Things/Music/` and `Things/Video/` are never touched.

## How it works

Organizer only looks at entries directly inside `/sdcard/Download`.

- Subdirectories such as `Things`, `YTDLnis`, and `Seal` are skipped.
- Dotfiles such as `.nomedia` and `.TempDragFile` are skipped.
- Partial or incomplete download files are skipped, including `.crdownload`, `.part`, `.partial`, `.tmp`, `.temp`, `.aria2`, `.download`, `.incomplete`, `.tempdragfile`, `.opdownload`, `.filepart`, `.xltd`, `.bc!`, `.downloading`, and similar suffixes.
- `Thumbs.db` and `desktop.ini` are skipped.
- If the destination name already exists, the moved file becomes `name_YYYYMMDD_HHMMSS.ext`, with `_1`, `_2`, and so on if needed.
- Moves stay inside the same `Download` tree, so they use a simple rename instead of copying data.
- A normal run ensures all category folders under `Things/` exist, even if no files need sorting.

Undo restores the last successful moves from `Things/` back to `Download`.
If the original path is occupied or a file went missing, that entry stays in the undo list with an error so it can be retried later.
A run that moves at least one file replaces the previous undo list; a run that moves nothing leaves it intact.

## Requirements

- Android 8.0 (API 26) or newer.
- Android 11+ devices need **All files access** (`MANAGE_EXTERNAL_STORAGE`) because the app moves arbitrary files in shared storage.
- Android 8.0 to 10 use legacy storage access with `WRITE_EXTERNAL_STORAGE`.
- Building requires JDK 17 or newer, Android SDK Platform 35, and Android SDK Build-Tools 35.0.0.
- The checked-in Gradle wrapper uses Gradle 8.9 and Android Gradle Plugin 8.7.3.

## Build and install

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21   # any JDK 17+ works
export ANDROID_HOME="$HOME/Library/Android/sdk" # or create local.properties with sdk.dir

./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Install on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell appops set com.dan.downloadsorganizer MANAGE_EXTERNAL_STORAGE allow
adb shell am start -n com.dan.downloadsorganizer/.MainActivity
```

You can skip the `appops` command and grant access from the app's permission gate instead.
The gate opens the system All files access screen for this app.

## Usage

1. Open **Organizer**.
2. Tap **Preview** to see what would move. Preview changes nothing on disk.
3. Tap **Organize Downloads** to sort loose files into `Things/`.
4. Tap **Undo** to restore the last run.

If access is missing, the primary button becomes **Grant Files Access**.
After access is granted, return to the app and continue.

## Testing

| Layer | Command | Coverage |
| --- | --- | --- |
| Unit tests | `./gradlew testDebugUnitTest` | Category classification and precedence, collision naming, undo serialization |
| Integration tests | `./gradlew testDebugUnitTest` | Full 42-file fixture organize and undo, preview side effects, collisions, errors, undo edge cases |
| Instrumented E2E | `./gradlew connectedDebugAndroidTest` | Real app UI and real `/sdcard/Download`: Preview, Organize, activity recreation, Undo |
| Lint | `./gradlew lintDebug` | Android lint across app, unit tests, and instrumented tests |

Current suite: 9 JVM tests (unit and integration) and 1 instrumented end-to-end test.

The JVM tests run against temporary directories and need no device.
The instrumented E2E test needs a connected Android 11+ device that is awake and unlocked.
It grants `MANAGE_EXTERNAL_STORAGE` through `UiAutomation` shell access before launching the app.

E2E side effects to know about:

- Creates `e2etest_*` fixtures directly in `/sdcard/Download` and moves them into `Things/`.
- Removes those fixtures in teardown, including from `Things/` subfolders.
- Clears the debug app's shared preferences and undo history before and after the test.
- Leaves existing non-test files untouched.

CI runs `testDebugUnitTest`, `lintDebug`, and `assembleDebug` on every push to `main` and every pull request, then uploads the debug APK as a workflow artifact.

## Project structure

```text
downloads-organizer/
├── .github/workflows/android-ci.yml   # Unit tests, lint, and debug build
├── app/
│   ├── build.gradle                   # App module, SDK levels, dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/dan/downloadsorganizer/
│       │   │   ├── MainActivity.java  # UI, permission gate, background actions
│       │   │   ├── OrganizerEngine.java # Sorting, collision, and undo logic
│       │   │   └── RunStore.java      # Undo history serialization
│       │   └── res/                   # Layout, colors, strings, theme, icons
│       ├── test/java/...              # JUnit 4 unit and integration tests
│       └── androidTest/java/...       # Espresso E2E test
├── docs/screenshot.png                # README screenshot
├── gradle/wrapper/                    # Checked-in Gradle wrapper
├── .gitattributes
├── .gitignore
├── build.gradle
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle
```

## Architecture

- `OrganizerEngine` is pure Java with no Android imports, so the sorting rules, collision handling, dry run, and undo can be tested quickly on the JVM.
- `MainActivity` owns the UI, permission flow, and a single-thread executor for disk work.
- `RunStore` serializes each move as tab-separated Base64 fields, which keeps spaces, tabs, newlines, and Unicode filenames safe in `SharedPreferences`.
- The app stores only the last run's moves under the `organizer_prefs` shared preferences file.

## Notes and limitations

- Classification rules are ported from `organize.sh` by hand. Any rule change must be made in both places until a shared rules file is introduced.
- Undo history covers the last run only, not a full multi-run history.
- Only the debug build type is configured. There is no release signing setup.
- `MANAGE_EXTERNAL_STORAGE` is appropriate for a personal sideloaded utility, but Google Play restricts that permission for general distribution.
- Android versions below 11 do not run in the E2E suite on this project.

## Development

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Run the full device suite on a connected, unlocked device:

```bash
./gradlew connectedDebugAndroidTest
```

When changing sorting behavior, update `OrganizerEngine`, `organize.sh` on the phone, and the unit/integration tests together.
