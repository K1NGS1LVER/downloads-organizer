# Organizer

[![Android CI](https://github.com/K1NGS1LVER/downloads-organizer/actions/workflows/android-ci.yml/badge.svg)](https://github.com/K1NGS1LVER/downloads-organizer/actions/workflows/android-ci.yml)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/language-Java%2017-orange?logo=openjdk&logoColor=white)

Android app that keeps `/sdcard/Download` clean by sorting loose files into category folders under `Download/Things/`.

Organizer ports the deterministic rules from the `organize.sh` shell script and adds an on-device useful-file classifier, a swipe reviewer, a hidden 7-day trash, an always-on download watcher, home-screen widgets, and a Catppuccin Mocha interface.
The app is plain Android framework views with no AppCompat, Material, RecyclerView, network access, or cloud backend.

<p align="center">
  <img src="docs/screenshot.png" alt="Organizer dashboard in Catppuccin Mocha" width="300">
</p>

<p align="center">
  <img src="docs/review.png" alt="Useful review card deck" width="230">
  <img src="docs/trash.png" alt="Recently deleted restore list" width="230">
</p>

<p align="center">
  <img src="docs/widget.png" alt="Organizer 4x2 widget" width="420">
</p>

<p align="center">
  <img src="docs/widget_quick.png" alt="Organizer Quick 4x1 widget" width="420">
</p>

## Features

- **One primary action**: **Organize Downloads** sorts every loose file in `Download` into the right `Things/` folder.
- **Smart Useful sorting**: files that reach `Useful` are routed into `Documents`, `Installers`, `Code`, `Archives`, or `Data` by a small deterministic model on the device.
- **Preview**: shows exactly what would move without moving, renaming, or creating anything.
- **Undo**: restores the last organize run in reverse order, including after the app is closed and reopened.
- **Useful review**: swipe right to keep, left to delete, up to protect, with matching Delete, Protect, and Keep buttons.
- **Hidden trash**: deleted files go to `/sdcard/Download/.OrganizerTrash`, can be restored to their original path, and auto-delete after 7 days.
- **Always-on watcher**: an opt-in foreground service auto-sorts new downloads after they settle for about 5 seconds and restarts after boot.
- **Home-screen widgets**: an eye-catching 4x2 Orbit widget and a compact rounded-squircle 4x1 Quick widget with Organize, Preview, and Undo controls that run without opening the app.
- **Syncthing handoff**: a Syncthing row opens the installed Syncthing-Fork app, or shows a clear message when it is absent.
- **Safe moves**: movers never overwrite existing files, and name collisions get a timestamp suffix.
- **Partial download protection**: in-progress files, hidden files, system junk, and subdirectories are left alone.
- **Result details**: shows processed, moved, and skipped counts, per-category totals, moved files, and any errors.
- **Lightweight UI**: Catppuccin Mocha theme with flat rounded cards and framework views only.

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

## Smart Useful sorting

Only files whose deterministic category is `Useful` reach the classifier.
Deterministic rules always win first, and Preview uses the same classifier path as Organize so its destinations are exact.

- Labels: `Documents`, `Installers`, `Code`, `Archives`, and `Data`.
- Destinations: `Things/Useful/<label>/`.
- Low confidence, narrow margin, malformed model, or an unknown file type stays in `Things/Useful/` without a subfolder.
- The model is a small linear softmax classifier over hashed filename features: ASCII word tokens, 3-grams, extension, and coarse size bucket.
- Feature buckets use 32-bit FNV-1a hashing into 2048 buckets, so the shipped model contains only label names, thresholds, bias values, and hashed weight numbers. Raw training filenames and file contents never ship and are never read.
- Classification is deterministic and offline. The app has no `INTERNET` permission.

The shipped model at `app/src/main/assets/useful_classifier.tsv` is generated offline from filenames already sorted into the phone's `Things/` folders plus a small approved seed label map.
Sanity checks cover installers, scripts, documents, archives, data files, and unknown extensions.

### Retraining the model

The raw training file `tools/data/things-filenames.tsv` is gitignored.

```bash
tools/collect_training_data.sh   # pull current filenames from a connected phone
python3 tools/train_classifier.py
python3 tools/train_classifier.py --verify
./gradlew testDebugUnitTest
```

## How it works

Organizer only looks at loose files directly inside `/sdcard/Download`.

- Subdirectories such as `Things`, `YTDLnis`, and `Seal` are skipped.
- Dotfiles and hidden folders such as `.nomedia`, `.TempDragFile`, and `.OrganizerTrash` are skipped.
- Partial or incomplete download files are skipped, including `.crdownload`, `.part`, `.partial`, `.tmp`, `.temp`, `.aria2`, `.download`, `.incomplete`, `.tempdragfile`, `.opdownload`, `.filepart`, `.xltd`, `.bc!`, `.downloading`, and similar suffixes.
- `Thumbs.db` and `desktop.ini` are skipped.
- If the destination name already exists, the moved file becomes `name_YYYYMMDD_HHMMSS.ext`, with `_1`, `_2`, and so on if needed.
- Moves stay inside the same `Download` tree, so they use a simple rename instead of copying data.
- A normal run ensures all category folders under `Things/` exist, even if no files need sorting.
- Existing files under `Things/Useful/` are never re-sorted automatically. They appear in the reviewer instead.

Undo restores the last successful organize run from `Things/` back to `Download`.
If the original path is occupied or a file went missing, that entry stays in the undo list with an error so it can be retried later.
A run that moves at least one file replaces the previous undo list; a run that moves nothing leaves it intact.
Review decisions and trash operations never modify organize undo.

### Useful review

Review scans every regular file recursively under `Things/Useful/`, newest first.
Files whose exact absolute path was marked kept or protected are excluded.

- Swipe right or tap Keep: persist the path and stop prompting for it.
- Swipe left or tap Delete: move the file to the hidden trash and offer immediate Undo in a snackbar.
- Swipe up or tap Protect: persist the path forever and stop prompting for it.

The card leaves the deck only after the action succeeds.
If a trash move fails, the card returns and the app shows an error.

### Trash

Deleted files move to `/sdcard/Download/.OrganizerTrash` under unique names containing the deletion timestamp and original filename.
A persisted record stores the original path, trash path, and deletion time for restore.

- Restore returns the file to its original path or adds a collision suffix when the path is occupied.
- Files older than 7 days are purged automatically, along with unrecorded orphan trash files older than 7 days.
- Purge runs on organize, undo, review, trash open, and watcher start, plus every 6 hours while the watcher runs.

### Always-on watcher

The watcher is off until enabled from the app row.

- It runs a low-importance foreground service with a persistent notification.
- A `FileObserver` plus a fallback poll watches `Download` and waits about 5 seconds after file activity settles before organizing.
- The notification offers Open, Organize now, and Stop.
- On Android 13+, enabling the watcher requests notification permission.
- It restarts after boot when left enabled.
- On Android 14+, the service uses the `specialUse` foreground service type with a subtype description.

### Home-screen widget

Two widgets share the same runtime and persisted status:

- **Organizer (4x2)** uses an Orbit silhouette: a large gradient planet is the Organize button, a tilted gradient ring passes behind it, and an asymmetric glass bubble holds the AI badge, status, Preview and Undo moons. Transparent areas show the wallpaper instead of a rectangular card.
- **Organizer Quick (4x1)** is a compact rounded-squircle card with a gradient icon tile, status, Organize button, and Preview and Undo controls.

Both are styled in Catppuccin Mocha with vector shapes and glass-like gradients.

- When storage access exists, buttons use explicit immutable broadcast `PendingIntent`s and run in-process without opening the app.
- When access is missing, buttons open the app's permission gate.
- Undo appears dimmed when no undo data exists.
- Tapping the status area opens the app.
- Widgets update after app, widget, and watcher runs, boot, permission changes, and watcher toggles.

### Syncthing

The Syncthing row opens the installed `Syncthing-Fork` package (`com.github.catfriend1.syncthingfork`).
If it is not installed, the app shows a message.
Organizer does not implement its own sync transport.

## Requirements

- Android 8.0 (API 26) or newer.
- Android 11+ devices need **All files access** (`MANAGE_EXTERNAL_STORAGE`) because the app moves arbitrary files in shared storage.
- Android 8.0 to 10 use legacy storage access with `WRITE_EXTERNAL_STORAGE`.
- Android 13+ uses runtime notification permission for the watcher.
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

1. Open **Organizer** and grant files access if prompted.
2. Tap **Preview** to see what would move. Preview changes nothing on disk.
3. Tap **Organize Downloads** to sort loose files into `Things/` and classifier subfolders under `Things/Useful/`.
4. Tap **Undo** to restore the last organize run.
5. Open **Review Useful** to decide files with swipes or the Delete, Protect, and Keep buttons.
6. Open **Recently deleted** to restore a file within 7 days.
7. Flip **Always-on watcher** on to auto-sort new downloads.
8. Add the **Organizer** or **Organizer Quick** widget from the home-screen widget picker.
9. Tap **Syncthing** to open Syncthing-Fork.

## Testing

| Layer | Command | Coverage |
| --- | --- | --- |
| Unit tests | `./gradlew testDebugUnitTest` | Classifier parsing, thresholds, feature stability, rules and precedence, trash serialization, swipe thresholds, settle debounce, collisions, undo serialization |
| Integration tests | `./gradlew testDebugUnitTest` | Full fixture organize and undo, preview side effects, AI destination routing, low-confidence fallback, collisions, errors, undo edge cases |
| Instrumented E2E | `./gradlew connectedDebugAndroidTest` | Organize, Preview, Undo, AI destination, review gestures and buttons, snackbar undo, trash restore, watcher auto-organize, widget actions and RemoteViews, Syncthing intent resolution |
| Lint | `./gradlew lintDebug` | Android lint across app, unit tests, and instrumented tests |

Current suite: 32 JVM tests and 6 instrumented E2E tests.

The JVM tests run against temporary directories and need no device.
The instrumented E2E suite needs a connected Android 11+ device.
It grants `MANAGE_EXTERNAL_STORAGE` through `UiAutomation` shell access before launching the app.

E2E side effects to know about:

- Creates `e2etest_*` fixtures directly in `/sdcard/Download` and moves them into `Things/`.
- Removes those fixtures in teardown, including from `Things/` subfolders.
- Uses an isolated app-specific test root for review, trash, watcher, and widget tests, so real Useful files are untouched.
- Clears the debug app's shared preferences and undo history before and after tests.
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
│       │   ├── assets/useful_classifier.tsv # Hashed linear model weights
│       │   ├── java/com/dan/downloadsorganizer/
│       │   │   ├── MainActivity.java         # Dashboard, permission gate, actions
│       │   │   ├── ReviewActivity.java       # Card deck, gestures, snackbar undo
│       │   │   ├── TrashActivity.java        # Restore list
│       │   │   ├── OrganizerEngine.java      # Deterministic rules, move, undo
│       │   │   ├── UsefulClassifier.java     # Deterministic on-device model
│       │   │   ├── ReviewEngine.java         # Useful scan, trash, restore, purge
│       │   │   ├── TrashStore.java           # Trash record serialization
│       │   │   ├── TrashEntry.java           # Trash record value type
│       │   │   ├── SwipeDecider.java         # Gesture threshold decisions
│       │   │   ├── SettleTracker.java        # Watcher settle debounce
│       │   │   ├── RunStore.java             # Undo history serialization
│       │   │   ├── OrganizerRuntime.java     # Shared background executor
│       │   │   ├── OrganizerPaths.java       # Storage paths and test override
│       │   │   ├── OrganizerPrefs.java       # SharedPreferences access
│       │   │   ├── DownloadWatcherService.java
│       │   │   ├── NotificationHelper.java
│       │   │   ├── BootReceiver.java
│       │   │   ├── OrganizerWidgetProvider.java
│       │   │   ├── WidgetRenderer.java
│       │   │   ├── SyncLauncher.java
│       │   │   └── Ui.java
│       │   └── res/                   # Layouts, Mocha palette, drawables, strings
│       ├── test/java/...              # JUnit 4 unit and integration tests
│       └── androidTest/java/...       # Espresso instrumented E2E tests
├── docs/
│   ├── screenshot.png                 # Dashboard screenshot
│   ├── review.png                     # Review deck screenshot
│   ├── trash.png                      # Trash screenshot
│   ├── widget.png                     # 4x2 widget render
│   ├── widget_quick.png               # 4x1 Quick widget render
│   └── superpowers/specs/             # Approved expansion design spec
├── tools/
│   ├── collect_training_data.sh       # Pull phone Things filenames
│   └── train_classifier.py            # Offline model training and checks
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

- Pure Java core: `OrganizerEngine`, `UsefulClassifier`, `ReviewEngine`, `TrashStore`, `SwipeDecider`, and `SettleTracker` have no Android imports and run on the JVM.
- `OrganizerRuntime` owns one shared single-thread executor for organize, preview, undo, review, trash, watcher, widget, and notification actions, so two components cannot move the same file concurrently.
- `OrganizerPaths` centralizes storage locations and provides a test-only root override so instrumented tests can exercise review, trash, watcher, and widget without touching real `/sdcard/Download/Things/Useful`.
- `RunStore` and `TrashStore` serialize records as tab-separated URL-safe Base64 fields, which keeps spaces, tabs, newlines, Unicode, and special path characters safe in `SharedPreferences`.
- The app stores undo moves, status, watcher toggle, kept paths, protected paths, and trash records under the `organizer_prefs` shared preferences file.
- The widget and watcher share the same runtime, preferences, and status text as the app.

## Notes and limitations

- Classification rules are ported from `organize.sh` by hand. Any rule change must be made in both places until a shared rules file is introduced.
- The AI classifier uses filename features only by design. It cannot inspect file contents.
- Undo history covers the last organize run only, not a full multi-run history.
- The watcher settle delay is about 5 seconds. Very large downloads that finish without file-size changes during that window could be organized earlier by the system, while normal browser temporary extensions remain skipped.
- Restore collision naming uses the same timestamp suffix scheme as organize.
- Only the debug build type is configured. There is no release signing setup.
- `MANAGE_EXTERNAL_STORAGE` is appropriate for a personal sideloaded utility, but Google Play restricts that permission for general distribution.
- Android versions below 11 do not run in the E2E suite on this project.

## Development

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Run the full device suite on a connected device:

```bash
./gradlew connectedDebugAndroidTest
```

When changing sorting behavior, update `OrganizerEngine` and its unit/integration tests together.
When changing classifier features or labels, retrain with `tools/train_classifier.py` and rerun the JVM and device suites.
