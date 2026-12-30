# Organizer Expansion Design

Date: 2026-12-30
Status: Approved

## Goal

Expand Organizer beyond deterministic Downloads sorting while keeping the existing rules, preview, undo, and safe move behavior.

New capabilities:

- Small deterministic on-device classifier for files that fall through to `Useful`.
- Swipe reviewer for all undecided files under `Things/Useful`.
- Hidden trash with restore and 7-day auto-purge.
- Always-on foreground watcher for new downloads.
- Home-screen widget with Organize, Preview, and Undo.
- Open installed Syncthing-Fork from the app.
- Catppuccin Mocha and One UI-inspired redesign.

## Core Behavior

Existing deterministic category rules remain authoritative for every non-Useful file.
Rule precedence, skip handling, collision naming, dry-run preview, and reverse-order undo stay unchanged.
All file-changing components use one shared single-thread runtime so app, widget, watcher, and notification actions cannot move the same file concurrently.

Only organize runs replace the undo list, and only when at least one file moved.
Review decisions do not touch organize undo.

The app adds no `INTERNET` permission.

## AI Smart-Sort

The classifier runs only after deterministic rules classify a file as `Useful`.

Allowed labels:

- `Documents`
- `Installers`
- `Code`
- `Archives`
- `Data`

Destination is `Things/Useful/<label>/<filename>` when the model is confident.
If confidence is below threshold, the margin over the second label is too narrow, the model is missing or corrupt, or the label is not in the allowlist, the file stays at `Things/Useful/<filename>`.

Model:

- Linear softmax classifier.
- Pure Java deterministic inference.
- Features: lowercase filename tokens, character 3-grams, extension, size bucket.
- FNV-1a 32-bit feature hashing into 2048 buckets.
- Model asset stores hashed buckets and weights only, not raw filename words.
- No random behavior at inference time.

Training runs on the Mac with standard-library Python:

- Pull filenames, paths, and sizes from phone `Things` using adb into a gitignored folder.
- No file contents leave the phone.
- Current phone data is sparse for Useful subfolders, so training combines local Things filenames with a small seed filename/extension map.
- Model weights are exported to `app/src/main/assets/useful_classifier.tsv` and shipped in the APK.

Existing Useful files are not re-sorted automatically.
They appear in the reviewer.

Preview and Organize use the same classifier path, so Preview shows the exact destination.
Undo restores classifier moves through the existing undo path.

## Swipe Reviewer

Review covers all regular files recursively under `Things/Useful`, newest first.
Files whose exact absolute path is marked kept or protected are excluded.

Card gestures:

- Right swipe: Keep. Persist exact path and stop prompting for it.
- Left swipe: Delete. Move file to hidden trash. Snackbar offers immediate Undo.
- Up swipe: Protect. Persist exact path forever and stop prompting for it.

Buttons for Delete, Protect, and Keep duplicate gestures for accessibility and tests.
The card leaves only after the action succeeds.
If trash move fails, the card returns and an error is shown.

Card content shows filename, relative folder, size, modified time, and AI label when present.
Swipe overlays and buttons use:

- Green for Keep.
- Red for Delete.
- Blue for Protect.

## Trash

Trash directory: `/sdcard/Download/.OrganizerTrash`.

Moved files are stored under unique names containing the deletion timestamp and original filename.
A persisted record stores original path, trash path, and deletion time.

Restore returns the file to its original path.
If the original path is occupied, restore uses the normal collision suffix in the same folder and never overwrites.
If restore fails, the trash record remains.

Auto-purge runs after 7 days:

- On app start.
- On watcher service start.
- Before organize runs.
- When opening Trash or Review.
- Every 6 hours while watcher is running.

Purge also removes unrecorded trash files older than 7 days.
Hidden trash directory is skipped by the organizer.

## Always-On Watcher

`DownloadWatcherService` is a foreground service with a low-importance persistent notification.
Notification actions: Open, Organize now, Stop.

The service:

- Uses `specialUse` foreground service type for API 34+ with manifest subtype property.
- Requests notification permission on Android 13+ when enabled from the app.
- Returns `START_STICKY`.
- Restarts on `BOOT_COMPLETED` when enabled.
- Registers `FileObserver` on Download with a fallback scan because FileObserver is unreliable on external storage.
- Debounces 5 seconds after last change and requires stable filename, size, and modified time.
- Skips partial, hidden, and ignored files as before.
- Auto-organizes through the shared runtime.
- Updates undo and widget status.

If file access is missing, the notification says access is needed and opens the app permission gate.
The service never opens prompts itself.

Foreground service limits and OEM battery controls still apply.
Vivo may require autostart permission.
Force-stop prevents boot restart until the app is opened again.

## Widget

4x2 Catppuccin Mocha widget with:

- Title.
- Persisted status title and detail.
- Organize, Preview, and Undo buttons.
- Status tap opens the app.

Normal actions run without opening the app via explicit immutable broadcast PendingIntents.
If file access is missing, buttons open the app permission gate instead.
Preview updates widget status with the preview count.
Undo is visually disabled when no undo data exists.
Widget updates after app, widget, and watcher runs, boot, permission changes, and watcher toggle.

## Sync

`Open Syncthing` launches `com.github.catfriend1.syncthingfork` using its launch intent.
Manifest package query makes it visible on Android 11+.
Missing app shows a message and does not crash.
No custom sync code is added.

## Theme and Visual Design

Catppuccin Mocha palette only:

- Base `#1E1E2E`
- Mantle `#181825`
- Crust `#11111B`
- Surface0 `#313244`
- Surface1 `#45475A`
- Surface2 `#585B70`
- Text `#CDD6F4`
- Subtext1 `#BAC2DE`
- Subtext0 `#A6ADC8`
- Overlay0 `#6C7086`
- Overlay1 `#7F849C`
- Overlay2 `#9399B2`
- Mauve `#CBA6F7`
- Green `#A6E3A1`
- Red `#F38BA8`
- Blue `#89B4FA`
- Yellow `#F9E2AF`
- Lavender `#B4BEFE`

One UI-inspired treatment:

- Edge-to-edge dark Base canvas.
- Large bold page title.
- Flat rounded 28dp grouped cards on Surface0/Surface1.
- Mauve full-width primary action with Crust text.
- Tonal secondary buttons.
- Grouped rows with icon, title, subtitle, and trailing count, switch, or chevron.
- Generous spacing and 56dp+ touch targets.
- Rounded dialogs, banners, and snackbars.
- Launcher icon recolored to Mocha.

No AppCompat, Material, or RecyclerView dependency.
Swipe deck and controls use framework views and pure Java gesture decisions.

## Runtime and Persistence

Existing `organizer_prefs` keys remain compatible.

New keys:

- `watcher_enabled`
- `kept_paths`
- `protected_paths`
- `trash_records`
- `status_title`
- `status_detail`

Status stores final result strings for widget and app restore.
Trash records and undo moves use tab-separated Base64 lines.
All disk work runs on one shared executor.
Main-thread callbacks update UI.

## Components

Pure Java core:

- `OrganizerEngine`: deterministic rules, classifier hook, moves, undo.
- `UsefulClassifier`: model load and deterministic prediction.
- `ReviewEngine`: recursive Useful scan and ordering.
- `TrashStore`: trash record serialization.
- `SwipeDecider`: swipe threshold decision.
- `SettleTracker`: debounce state machine.
- `RunStore`: existing undo serialization.

Android layer:

- `OrganizerPaths`: Download/Things/Trash paths with test override.
- `OrganizerPrefs`: preference access.
- `OrganizerRuntime`: shared executor, organize/undo/trash/status/widget refresh.
- `MainActivity`: dashboard, permission gate, organizer actions.
- `ReviewActivity`: swipe review, buttons, snackbar undo.
- `TrashActivity`: restore list.
- `ReviewDeck` inside ReviewActivity or helper: card stack, drag animation.
- `DownloadWatcherService`: foreground watcher.
- `BootReceiver`: watcher restart.
- `NotificationHelper`: channel and notification.
- `OrganizerWidgetProvider` and `WidgetRenderer`: widget actions and rendering.
- `SyncLauncher`: Syncthing launch.
- `Ui`: insets and dimensions helpers.

Resources:

- Main, review, trash, card, trash item, widget layouts.
- Mocha colors, shapes, vector icons.
- Strings and plurals.
- Widget metadata XML.

Tools:

- `tools/collect_training_data.sh`
- `tools/train_classifier.py`
- `tools/data/` gitignored.

## Testing

JVM tests:

- Classifier determinism, confidence threshold, margin, malformed model, missing model, unknown label, feature parity.
- Organizer + classifier destinations, low-confidence fallback, preview, undo, collisions, existing rules.
- Review scan recursion, ordering, kept/protected exclusion.
- Trash serialization, move, restore, occupied restore collision, purge boundary, failure retention.
- Swipe decision thresholds.
- Settle tracker debounce and reset.
- Status formatting helpers.

Instrumented tests on phone:

- Updated real `/sdcard/Download` organize E2E with AI destination and undo cleanup.
- Reviewer gesture and button E2E on isolated fixture root, so real Useful files are not modified.
- Trash restore E2E.
- Watcher auto-organize E2E on isolated fixture root.
- Widget receiver actions and inflated RemoteViews smoke test.
- Syncthing launch intent resolution.
- Shared preferences and fixtures cleaned after tests.

Manual checks:

- App screens and widget on phone.
- Watcher after app background and reboot where practical.
- Updated screenshots in docs.

CI runs unit tests, lint, and debug build.
