# Smart Folder Widget

## Platform constraints (decided; drive the design)

~~~
Requirement                     | Android reality                         | Design
--------------------------------|-----------------------------------------|---------------------------------------------
Widget that is a folder         | AppWidget = RemoteViews, no nesting     | Home widget = folder face; tap opens FolderActivity (Compose)
Hold widgets                    | Only an AppWidgetHost can                | FolderActivity hosts an AppWidgetHost
Hold shortcuts                  | Pinned-shortcut requests go only to the default launcher | ACTION_CREATE_SHORTCUT creators; store label + intent URI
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
- Snapshot WebViews must be created, used and destroyed on Main; cancellation exits the worker without retrying and releases the WebView even during the layout-settling delay.
- Selectors are brittle: if none match, the isolation script leaves the full page visible.
- Suggestions are heuristics; the user's selection is the only thing stored.

## Dependencies (latest stable as of 2026-12-15)

AGP 9.5.3, Kotlin/compose plugin 2.5.0, Compose BOM 2026.12.00, activity-compose 1.13.0, jsoup 1.24.1, org.json 20261213, JUnit 4.13.2.

## Lawnchair

Read the Lawnchair source (commit 0437e04). Findings:

- `<applicationId>.settings` (LauncherProvider, favorites table incl. folders): exported, READ_SETTINGS is `signatureOrSystem`. Not readable by a normal app.
- `<applicationId>.grid_control`: needs BIND_WALLPAPER, the GRID_CONTROL permission or a known signer. Not usable.
- Public hooks: `CREATE_SHORTCUT` ("Lawnchair actions", already appears in our shortcut picker), `app.lawnchair.START_ACTION`, `app.lawnchair.APPLY_ICONS`, `lawnchair://settings/` deep link.
- Folder style and grid prefs live in a private DataStore; not exposed.

Built:
- [x] Detect Lawnchair (release/nightly/play/debug), show whether it is the default launcher
- [x] Open Lawnchair settings via its deep link
- [x] Root-only, read-only import of Lawnchair's folders (`content query` on the favorites table, parsed and de-duplicated). Parser is unit-tested against realistic output. NOT verified on a device: the exact `content query` output and provider path are taken from the source, not a run.

Not done: writing back into Lawnchair (would need its DB; unsafe), reading its folder style, and an upstream contribution (this session has read-only access to that repo).

## Follow-ups (done)

- [x] Folder/area settings UI (rows, columns, paging/scroll, colors, radius, icon size, labels, auto-name)
- [x] Edit mode with per-item remove; delete folder/area
- [x] Add hosted widget (bind + configure flow) and legacy shortcut from folders and areas
- [x] AreaActivity (full-screen area, fully editable)
- [x] Root mode (Magisk/KernelSU su): silent uninstall + reinstall, validated commands, fallback to system dialogs. NOT tested on a rooted device.
- [x] Area home widget (grid RemoteViews, apps/shortcuts/sub-folders; hosted widgets + web stay in the area screen), LaunchActivity trampoline

## Update checks

- [x] Daily WorkManager check against GitHub Releases (latest, non-draft, non-prerelease); notification once per release tag; tap opens the release page; manual "Check now"; on/off switch (default on); POST_NOTIFICATIONS requested on Android 13+
- [x] versionName/versionCode now derive from version.properties (was hardcoded 1.0.0), so release tags compare correctly
- Updates are announced, not installed: the app does not download or install itself.
- No release exists yet; until one is published the check reports "up to date". Central releases are tagged with bare versions such as 0.1.0 (no v prefix); the checker accepts either.

## Central release workflows

- [x] `.github/workflows/android-github-release.yml` and `android-play-release.yml`: thin trigger contracts (the central sync replaces them with trackers). GitHub release on pushes to main touching app/gradle files plus manual; Play is manual only until the app exists in Play Console and its first bundle is uploaded by hand.
- [x] R8 on for release (isMinifyEnabled, shrinkResources): the central Play workflow requires `mapping.txt`.
- [x] Verified locally: signed release APK and AAB build with the injected signing properties (`-Pandroid.injected.signing.*`) and a throwaway keystore.
- [x] Registered centrally (HereLiesAz/workflows#312) and bound: both contracts were replaced by trackers carrying the registered hashes, and the GitHub Release workflow has published releases 0.1.1 and 0.1.2 with a signed `Smart.Folders-<version>-release.apk`. Play is manual-dispatch only and has not been run: it needs the app created in Play Console, its first bundle uploaded by hand, and `PLAY_SERVICE_ACCOUNT_JSON` set.
- Secrets to set in the target environment (names only, from policy/workflow-policy.json): KEYSTORE_RAW, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD, and for Play PLAY_SERVICE_ACCOUNT_JSON.
- Releases are tagged with bare versions (0.1.0), not v0.1.0, and grouped per MAJOR.MINOR.PATCH.

## Audit fixes (two independent audits, 2026-12-19)

Every finding was verified against the code before fixing. Each has a regression test unless it is UI or lifecycle behaviour that needs a device.

- [x] su timeout could never fire (stdout read before wait): output drained on its own thread
- [x] Nesting depth limit applied to the new leaf, not the real position: `Nesting.addTo`
- [x] Restore had no UI; now on the home screen, backs up the layout it replaces
- [x] A corrupt or newer-version layout.json crash-looped every entry point: quarantined, newest backup used
- [x] Snapshot render had no timeout or error handling; `renderNow` was not unique; snapshot swap not atomic; orphans never deleted
- [x] APK backup destroyed the old copy before copying; manifest write not atomic; install sessions leaked and failures were silent
- [x] PWA `start_url` and restored web items not scheme-checked; fetch had no loopback/link-local guard (redirects re-checked)
- [x] Build ignored injected versionCode/versionName (baseline `versionCode=10202` keeps upgrades monotonic from 0.1.2)
- [x] Add widget/shortcut and uninstall queue lost state on rotation; screen state is now saveable
- [x] Folder/area screens scrolled out of reach in landscape: whole screen scrolls
- [x] Label colour unreadable after choosing a background: auto-contrast
- [x] Deleting a folder or area left dead home widgets and leaked hosted widget ids: bindings dropped, ids released, placeholder face
- [x] Sites inside areas could not back a home web widget
- [x] Home list stale after returning from a folder; PackageManager and file IO moved off the main thread
- [x] Backup rules exclude APK copies, snapshots, bindings and root mode
- [x] Accessibility: labels for remove, swatches, glyphs; picker rows are one toggle
- [x] Docs no longer claim a Java toolchain, pinned shortcuts, or untested features without caveat
- [x] No test gate on pull requests: `ci.yml` (tests, lint, R8 release build, ci-report) modelled on android-app-template
- [ ] Not verified on a device: widget lifecycle, WebView snapshots, PackageInstaller callbacks, root mode, Lawnchair import

## Screens and recents

- [x] First screen: one list of folders and areas, latest saved first (`Recents`, stamped in `Graph.mutate`; `ts` in the layout JSON is optional, so older backups still load)
- [x] New folder / new area and choosing a saved one open that item's own screen; areas no longer render inline on the first screen
- [x] App-wide options moved to `SettingsActivity`

## Adding apps the usual way

- [x] "+" tile at the end of every folder and area grid opens the multi-select picker (display-only `FolderItem.AddTile`, never saved)
- [x] Long-press an icon to remove it; the Edit toggle and the wall of buttons are gone, replaced by a top-right menu
