# Smart Folder Widget

## Platform constraints (decided; drive the design)

~~~
Requirement                     | Android reality                         | Design
--------------------------------|-----------------------------------------|---------------------------------------------
Widget that is a folder         | AppWidget = RemoteViews, no nesting     | Home widget = folder face; tap opens FolderActivity (Compose)
Hold widgets                    | Only an AppWidgetHost can                | FolderActivity hosts an AppWidgetHost
Hold shortcuts                  | LauncherApps pinned shortcuts           | Receive pin requests, store ShortcutInfo ids
Launcher's own app drawer       | No third-party API                      | In-app multi-select picker over launcher-activity query
Match launcher folder style     | No API                                  | Default = Material You dynamic colors (Pixel Launcher source); overridable
Batch uninstall                 | Silent uninstall impossible             | Queue ACTION_DELETE per app, one user confirm each
Backup + reinstall apps         | Copy base+split APKs; install needs user| Copy to app storage; PackageInstaller session
~~~

## Phases

- [x] 0. Rename template -> com.hereliesaz.smartfolders
- [x] 1. Core (pure Kotlin, JVM-testable): model, paginator, auto-select, auto-name, layout backup JSON, nesting, areas (no pagination; scroll opt-in, default off)
- [x] 2. Persistence (atomic file store, pruned backups, restore)
- [x] 3. Compose UI: geometry-aware grid placement, pager/scroll FolderContent, AreaContent, launcher-default theme resolution (item cells wired in phase 4)
- [x] 3b. Areas UI (AreaContent); home-screen placement lands with phase 5
- [x] 4. App picker (multi-select, search, auto-suggest), cells (app/shortcut/web/sub-folder/hosted widget), WidgetHost, legacy create-shortcut model. Pinned-shortcut requests are launcher-only, so shortcuts use ACTION_CREATE_SHORTCUT
- [x] 4b. Web widgets: WebCell with isolation script, http(s)-only navigation, no file access
- [x] 5. Home widget face (2x2 icon preview, per-instance folder binding, config activity), FolderActivity (nested nav, add apps, auto-name), MainActivity manager, Graph. Web snapshot rendering worker still TODO (5b)
- [x] 5b. Web widgets end to end: Add website dialog (fetch, suggest, user ticks), WebWorker snapshots via WorkManager (unmetered, hourly, 15 min floor), Web home widget bound to a chosen web widget
- [x] 6. Batch uninstall (sequential system confirmations, system/self skipped, result re-verified), APK backup (base+splits, manifest) and PackageInstaller restore
- [x] 7. Docs (README), lint clean of errors, tests maintained alongside every phase

## Verification

Local Android SDK 37.2 + Gradle 9.9.4 build and run all unit tests; UI/widget phases verified by compile + unit tests, not on-device.

## Web widgets (feature 2) constraints

- Home AppWidgets cannot host a WebView: live content renders inside the folder/area screen; the home face is a periodic snapshot.
- Selectors are brittle: if none match, the isolation script leaves the full page visible.
- Suggestions are heuristics; the user's selection is the only thing stored.

## Dependencies (latest stable as of 2026-12-15)

AGP 9.5.3, Kotlin/compose plugin 2.5.0, Compose BOM 2026.12.00, activity-compose 1.13.0, jsoup 1.24.1, org.json 20261213, JUnit 4.13.2.

## Lawnchair

Searched 2026-12-15: no documented Lawnchair extension API (no ContentProvider, no folder/widget hook). Smartspacer's launcher SDK and Sesame are the only third-party integrations found. Folder defaults already track Pixel Launcher (Lawnchair's base): Material You surface, 28dp radius. A native tie-in would need an upstream contribution to Lawnchair; not started.

## Follow-ups (done)

- [x] Folder/area settings UI (rows, columns, paging/scroll, colors, radius, icon size, labels, auto-name)
- [x] Edit mode with per-item remove; delete folder/area
- [x] Add hosted widget (bind + configure flow) and legacy shortcut from folders and areas
- [x] AreaActivity (full-screen area, fully editable)
- [x] Root mode (Magisk/KernelSU su): silent uninstall + reinstall, validated commands, fallback to system dialogs. NOT tested on a rooted device.
- [x] Area home widget (grid RemoteViews, apps/shortcuts/sub-folders; hosted widgets + web stay in the area screen), LaunchActivity trampoline
