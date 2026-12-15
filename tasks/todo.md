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
- [ ] 2. Persistence (file-backed JSON store), repository
- [ ] 3. Compose UI: folder sheet, pager/scroll, grid, theming, nested navigation
- [ ] 3b. Areas: non-collapsing screen regions (core done); AreaView composable, placement on home screen host
- [ ] 4. App picker (multi-select), shortcut + widget hosting
- [ ] 5. AppWidget provider (folder face)
- [ ] 6. Batch uninstall, APK backup/restore
- [ ] 7. Docs + regression tests kept in step

## Verification

No Android SDK in this container: Phase 1 verified via standalone JVM build; Phases 2-7 verified by CI only.
