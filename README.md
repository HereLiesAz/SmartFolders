# Smart Folders

Smart folder widgets for Android, styled after Pixel Launcher folders (and Lawnchair, which shares its look).

## Features

~~~
Screens        First screen lists every folder and area, latest saved first. A new or chosen
               folder/area opens its own screen with only its options; app-wide options
               (root mode, updates, Lawnchair, backup/restore) live under Settings.
Folders        Paginated by default (swipe + dots), scroll optional. Rows/columns per page configurable.
Areas          Literal regions on a screen. Never collapse, no pagination, scroll opt-in (off by default).
               Home-screen area widget shows apps, shortcuts and sub-folders as a grid of up to 6
               columns (the in-app editor allows 12). Sites and hosted widgets show only in the app.
Smart          Auto-suggest apps from a folder's contents; auto-name from dominant category.
Nesting        Folders in folders (max depth 4), cycle-safe.
Contents       Apps, legacy shortcuts, hosted app widgets, websites/PWAs (whole or chosen elements).
Adding apps   Floating over the launcher like a launcher folder: scrim, rounded card, and a launcher-drawer-style sheet (search, 4 columns). Long-press and drag an icon into the card, or tap it. "Select many" opens the icon-grid picker. Real launcher folders sync in from Lawnchair (below).
Widget face   An empty folder or area shows a "+" in its bottom corner (opens the drawer). Long-press the widget, then the launcher's "Widget settings": Add apps, Settings, Change folder.
Moving         Long-press an icon in a folder or area and drag: onto another icon to reorder, onto a folder icon to move into it, onto a chip at the top to move to another folder or area, onto Remove to remove. Release without moving to be asked about removal. Websites and widgets can only be reordered or removed.
Smart folders  Folder settings: "Fill automatically with" a kind of app (games, video, ...). New apps of that kind join on their own (checked on open, after launch, and every 6 hours); apps you take out stay out. Additive: nothing is removed.
               Long-press an icon in a folder or area to remove it; other actions are in the top-right menu.
Smartspacer    Each folder with apps is an At a Glance card (needs Smartspacer, Android 10+): tap opens the folder, the expanded card lists its apps. Display and launch only; cards cannot accept drops.
Style          Material You defaults matching the launcher; override colors, radius, icon scale, labels.
Batch ops      Uninstall all contained apps (one system confirmation each), APK backup + reinstall.
Lawnchair      Detect, open settings. Mirror its real folders into ours, additively: with root, or root-free from a Lawnchair backup file (its launcher.db). The import is unit-tested
               against realistic output and has not been run on a device.
Drop probe    Diagnostic (Settings): an overlay window that prints any drag the system offers it, to find out whether launcher drops can reach this app. Needs "Display over other apps".
Updates        Daily check of GitHub Releases; notification when a newer release exists.
Releases       Built, signed and published by HereLiesAz/workflows (GitHub Release APK; Play AAB on manual dispatch).
Root mode      Optional Magisk/KernelSU su: silent uninstall and reinstall; falls back to system dialogs.
               Not tested on a rooted device. A hung grant prompt times out instead of blocking.
Backup         Versioned JSON layout backups with pruning. Restore is on the home screen; the layout it
               replaces is backed up first. A corrupt or newer-version layout is set aside as
               layout.corrupt-<time>.json and the newest readable backup is used.
Web widgets    https sites only (Android blocks cleartext), never loopback or link-local hosts.
               Home face = snapshot image refreshed about hourly on unmetered networks; live WebView
               inside the folder or area. Snapshot pages run JavaScript (no bridge) so script-built
               sites render; each page load times out after 30 s.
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

## Versioning

The central release workflows inject `-PversionCode` and `-PversionName`; the build uses them, and falls back to `versionCode` / `versionName` in `version.properties` for local builds. One sequence covers the GitHub APK and Play.

## Play

`REQUEST_INSTALL_PACKAGES` (reinstall from backup) needs a Play permissions declaration and may be refused for an organiser app. If it is, drop the permission and the reinstall button for the Play flavor.

## Tests

~~~bash
./gradlew :app:testDebugUnitTest
~~~

## Workflows

`ci.yml` runs the unit tests, lint and the R8 release build on every pull request and push to main, and reports to the central controller.

Do **not** invent repository-local workflow implementations. Choose existing automation or describe a new generalized capability in `.github/workflow-request.yml`. New implementations belong in `HereLiesAz/workflows`.
