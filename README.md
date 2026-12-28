# Deku Deals for Android

An unofficial Android app for [Deku Deals](https://www.dekudeals.com), the site that tracks game prices for Nintendo
Switch, PlayStation, Xbox and Steam. It shows the live site inside a native app, with its own tab bar, filters and
search, and adds a few things the site doesn't have, such as Game Pass labels and GameFly rental options.

There is also [an iPhone version](https://github.com/PretzelJones/DekuDeals-iOS) with the same features.

> This is a personal project. It isn't made by, affiliated with or endorsed by Deku Deals, GameFly, Microsoft, Sony or
> Nintendo.

## Features

**Browsing**
- Five tabs: Home, Wishlist, Search, Collection and Browse. Each one keeps its place when you switch.
- The bars shrink while you scroll to give the page more room, and come back when you reach the top or bottom.
- Physical games are laid out like cases on a shelf, three to a row.
- The next page of a list loads ahead of time, so moving to it is usually instant.
- Light and dark mode, following the system.

**Filters and search**
- Native Sort and Filters sheets, with Digital / Physical on every list that supports it.
- Choose several platforms, stores or genres at once and see the results in one list. (The site takes one at a time.)
- Save all the filters on a list, with its sort, and use them again with one tap. One can be the default, which lists
  opened from Browse start with.
- Save a set of genres under a name and choose it again with one tap, on any list.
- A game opened from a list filtered by store shows only that store's prices.
- Recent searches, narrowed down as you type.

**Subscriptions and rentals**
- Game Pass labels that name the lowest plan that includes the game: Essential, Premium, Ultimate or PC.
- PlayStation Plus labels, which Deku Deals provides when you're signed in.
- GameFly rent and buy options on game pages, with a setting to show only games on the Budget plan.
- Each of these can be turned off in the account sheet.

**Less clutter**
- Ads, "go ad-free" banners and the site's own header and footer are hidden.
- The app is focused on consoles, so PC storefronts are left out.

Your wishlist and collection need a free Deku Deals account. Everything else works without one.

## Requirements

- An Android phone with Android 8.0 or later, and an up-to-date Android System WebView
- To build it: Android Studio, or JDK 17 or later with the Android SDK (platform 36)

## Install

The app isn't on Google Play, so you build it yourself.

**With Android Studio**

1. Clone the repository and open the folder in Android Studio:

   ```
   git clone https://github.com/PretzelJones/DekuDeals-Android.git
   ```

2. Turn on USB debugging on your phone, connect it, choose it as the device and press **Run**.

**From the command line**

With `ANDROID_HOME` set to your Android SDK:

```
git clone https://github.com/PretzelJones/DekuDeals-Android.git
cd DekuDeals-Android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

There is also a prebuilt APK in `app/release`. It can be older than the source, so build the app yourself to get the
latest features.

## Privacy

The app has no server of its own and collects nothing. You sign in on the Deku Deals site itself, inside the app, and
your settings and search history stay on your device. Besides Deku Deals, it contacts:

- **GameFly**, to look up the game you're viewing (only while the GameFly setting is on).
- **Microsoft's public game catalog**, to download the list of Game Pass games about once a day (only while the Game
  Pass setting is on). Games are matched on your device.

The Deku Deals site still uses its own analytics, as it does in any browser.

## Good to know

- The app depends on how dekudeals.com is built, so a change to the site can break a feature until the app is updated.
- Game Pass labels are based on the United States catalog.
- Game Pass and GameFly games are matched by title, so a game listed under a different name may not get a label.

## For developers

The app is Jetpack Compose around one `WebView` per tab. Scripts added to each page hide the site's own navigation and
send its sort and filter options to the native controls.

| File | What it does |
| --- | --- |
| `DekuApp.kt` | Tabs, top bar, floating bars, Browse menu and account sheet |
| `Sheets.kt` | Sort, Format and Filters sheets |
| `SavedFilters.kt` | Saved filters and the default one |
| `GenreSets.kt` | Saved genre sets |
| `SitePage.kt` | One tab's web view: navigation, scrolling, filters and page changes |
| `SiteScripts.kt` | Adds the page scripts and connects them to the app |
| `FormatUrl.kt` | Rules for the site's filter addresses |
| `GamePass.kt` | PlayStation Plus and Game Pass labels |
| `GameFly.kt` | GameFly prices and links |
| `AdBlock.kt` | The list of blocked ad networks |

Run the tests with `./gradlew testDebugUnitTest`.

The page scripts in `app/src/main/assets/scripts` are copied from the iPhone app, so make changes to them there. Then,
with `DekuDeals-iOS` cloned next to this repository, run:

```
python3 tools/sync_scripts.py
```

If it's somewhere else, give the path to its `Sources` folder: `python3 tools/sync_scripts.py <path>`.

## License

The code is available under the [MIT License](LICENSE). The Deku Deals name and logo belong to their owner and aren't
covered by it.
