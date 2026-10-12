# Deku Deals (Android)

Android port of the personal Deku Deals app (iOS repo: `~/Projects/iOS/DekuDeals`, which has the recon and design docs).
A web view of dekudeals.com with a native format filter (All / Digital / Physical), multi-store filter, tabs,
bottom search with history, and the same injected page scripts as iOS.

## Build

```
export JAVA_HOME=/Library/Java/JavaVirtualMachines/microsoft-21.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Layout

- `ListingUrl.kt`: URL rules (port of `ListingURL.swift`; keep in step). Tests in `app/src/test`.
- `Stores.kt`, `Filters.kt`, `SearchHistory.kt`: store list, saved choices, recent searches.
- `SitePage.kt`: one web view per tab, filter redirects, external links open in the browser.
- `DekuApp.kt`: Compose UI.
- `assets/*.js`: page scripts copied from the iOS app (`AdSlots`, `OfferCheck`, `ImagePreload`). They run at
  DOMContentLoaded via `addDocumentStartJavaScript`.

## Differences from iOS

- Bars are solid; the page sits below them instead of scrolling under a translucent bar.
- The store button shows only its icon until a store is chosen.
- `assets/viewport.js` lays pages out at least 402 CSS px wide (iPhone width) and scales them to fit, so
  narrow phones (e.g. 360 dp) don't look zoomed in compared with iOS.
- `docs/ic_launcher_foreground.svg` is the icon foreground (same DD artwork, smaller for the adaptive icon mask).
