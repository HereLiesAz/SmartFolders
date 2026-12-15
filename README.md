# Smart Folders

Smart folder widgets for Android, styled after Pixel Launcher folders (and Lawnchair, which shares its look).

## Features

~~~
Folders        Paginated by default (swipe + dots), scroll optional. Rows/columns per page configurable.
Areas          Literal regions on a screen. Never collapse, no pagination, scroll opt-in (off by default).
               Home-screen area widget shows apps, shortcuts and sub-folders as a grid.
Smart          Auto-suggest apps from a folder's contents; auto-name from dominant category.
Nesting        Folders in folders (max depth 4), cycle-safe.
Contents       Apps, legacy shortcuts, hosted app widgets, websites/PWAs (whole or chosen elements).
Picker         Multi-select with search and "add suggested".
Style          Material You defaults matching the launcher; override colors, radius, icon scale, labels.
Batch ops      Uninstall all contained apps (one system confirmation each), APK backup + reinstall.
Lawnchair      Detect, open settings, import its folders (root, read-only).
Updates        Daily check of GitHub Releases; notification when a newer release exists.
Releases       Built, signed and published by HereLiesAz/workflows (GitHub Release APK; Play AAB on manual dispatch).
Root mode      Optional Magisk/KernelSU su: silent uninstall and reinstall; falls back to system dialogs.
Backup         Versioned JSON layout backups with pruning and restore.
Web widgets    Home face = periodic snapshot image; live WebView inside the folder or area.
~~~

## Platform limits (by design)

- Home widgets are RemoteViews: they cannot host a WebView or other widgets, so folders open a full screen on tap.
- Android has no silent uninstall or install. Each app needs a system confirmation.
- The launcher's own app drawer has no third-party API; the picker lists launchable apps itself.
- Pinned-shortcut requests go only to the default launcher; shortcuts use ACTION_CREATE_SHORTCUT.
- Lawnchair guards its layout providers with signature permissions. Without root the app only detects it and opens its settings; with root it can import Lawnchair's folders (read-only).

## Layout

- `core/` pure Kotlin: model, grid placement, pagination, auto-select/name, backup JSON, nesting, web suggestion
- `data/` persistence, app listing, widget host, APK backup/install, web fetch
- `ui/` Compose: folder/area content, picker, dialogs, theme
- `widget/` home-screen providers and config activities
- `web/` snapshot rendering and worker

## Stack

- Android Gradle Plugin 9.5.3
- Kotlin 2.5.0 (Compose compiler plugin 2.5.0)
- Jetpack Compose BOM 2026.12.00 / Material 3
- compileSdk 37.2, targetSdk 37, minSdk 28
- Java 17 toolchain

## Tests

~~~bash
./gradlew :app:testDebugUnitTest
~~~

## Workflows

Do **not** invent repository-local workflow implementations. Choose existing automation or describe a new generalized capability in `.github/workflow-request.yml`. New implementations belong in `HereLiesAz/workflows`.
