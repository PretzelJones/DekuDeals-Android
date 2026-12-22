# Deku Deals (Android)

Android version of the iOS web app (`~/Projects/iOS/DekuDealsWeb`): dekudeals.com in web views, one per tab, with the
same top bar, floating tab bar and page selector, Sort / Filters sheets, Browse menu, account sheet with the GameFly,
PlayStation Plus and Game Pass settings, and the same page scripts.

## Build

```
export JAVA_HOME=/Library/Java/JavaVirtualMachines/microsoft-21.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Layout (each file is a port of the iOS one in brackets; keep them in step)

- `FormatUrl.kt` (`FormatURL.swift`): URL rules for the format filter. Tests in `app/src/test`.
- `SitePage.kt` (`WebPage.swift`): one web view, its state, the bars' scroll behavior and the cross-fade between pages.
- `DekuApp.kt`, `Sheets.kt` (`ContentView.swift`, `ListControlsView.swift`): Compose UI.
- `GamePass.kt` (`Subscriptions.swift`, `GamePassCatalog.swift`): the subscription switches and Game Pass labels.
- `ListControls.kt`, `GameFly.kt`, `AdBlock.kt`, `AppState.kt`.
- `assets/scripts/*.js`: the iOS page scripts, copied by `python3 tools/sync_scripts.py` (don't edit them here; change
  them on iOS and run the tool). `SiteScripts.kt` gives them `window.webkit.messageHandlers` through a bridge.
- `res/drawable/deku_logo.xml`: the logo, from the iOS `DekuLogo.imageset/logo.svg`.

## Differences from iOS

- The bars are a translucent color rather than iOS glass.
- Android's Back goes back a page; in a sheet it closes the sheet (the sheet's arrow goes back to the list).
- GameFly links open in whatever handles gamefly.com links (the browser if nothing else).
- The page ends above the floating bars through CSS padding (`--deku-bottom`) instead of a scroll view inset.
