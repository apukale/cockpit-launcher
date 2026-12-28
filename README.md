# Cockpit Launcher

A home screen for Android car head units. **5.0** (versionCode 14) is the current build. The screenshots are from the MuMu "Car HU" emulator at 1280×720.

![Drive screen: map on the left, speed, trip, media and quick controls on the right, dock along the bottom](docs/screenshots/drive.png)

Cockpit Launcher is the launcher built for a Wagon R head unit. It opens on a welcome screen, then a set of swipeable screens: Drive, Speed, Media, Apps, Weather and Radio. A pinned dock stays at the bottom. Settings are built into the launcher and fit one 1280×720 screen. It is written in 100% pure Java, the APK is about 110 KB, and there are no ads and no telemetry.

## Where it comes from

Cockpit Launcher started as the Wagon R Car Launcher, a small native launcher for one car's Android head unit. Version 5.0 renames it **Cockpit Launcher**. The package stays `com.wagonr.carlauncher`, so 5.0 installs over earlier builds and keeps their settings.

In the app, About says **Created by apukale**.

Stock head-unit launchers are often tied to one vendor skin, and some carry ads. Cockpit Launcher replaces the home screen with a fixed 1280×720 layout that scales to the panel. It does not uninstall the apps that were already on the unit.

## How it was made

Cockpit Launcher was written from scratch in Java for a 1280×720 Android 9 head unit, and tested on the MuMu emulator set up as a car unit.

The first builds drew the Drive screen, the dock and the swipeable screens. Later builds added the built-in Settings screen, the welcome screen, the Weather screen with an India map, and Internet Radio. **4.8** changed the Radio tabs from cities to languages: Telugu, Kannada, Tamil, Hindi and English, music only. **4.9** added the Radio editor in Settings, show/hide and ordering for the language tabs, and infinite screen cycling. **5.0** renames the launcher, reorders the Settings sidebar, and adds About.

There is no Play Store package. The APK is sideloaded. Each release is signed with the same key, so a new APK installs over the one already on the unit. In the app, About says **Created by apukale**.

## How Cockpit Launcher improves on a stock head-unit home screen

A stock head-unit home screen is usually fixed by the vendor. Cockpit Launcher gives the driver a welcome screen with their name, a Drive screen with the map, speed and media together, and a dock of up to 7 apps that stays on every screen. Swiping past the last screen wraps around to the first, and swiping back before the first wraps to the last.

What 5.0 has:

- Welcome screen with the driver name, the car badge, and "Cockpit Launcher · by apukale".
- Drive, Speed, Media, Apps, Weather and Radio screens, each of which can be turned off.
- Infinite screen cycling in both directions.
- A pinned dock of 7 slots, each assignable to any installed app.
- Settings built as a left rail and panels that fit one 1280×720 screen.
- Internet radio by language, with every station editable in Settings.
- Export and import of all settings as one JSON file.
- About, with the version, the creator and the GitHub link.

## Features

Shots below are from the MuMu "Car HU" emulator at 1280×720. The Settings → Look & Layout and Settings → Radio shots were taken on 4.6 and 4.9, before the sidebar was reordered in 5.0.

### Welcome

![Welcome screen: greeting, driver name, Wagon R badge, and Cockpit Launcher by apukale](docs/screenshots/welcome.png)

The welcome screen greets the driver by name, shows the car badge, and credits the launcher: **Cockpit Launcher · by apukale**. Tap anywhere to continue, or it closes on its own after a moment. The welcome screen can be turned off in Settings → Look & Layout. The driver name and car name are set there too.

### Drive

![Drive screen: map on the left, speed, trip, media and quick controls on the right](docs/screenshots/drive.png)

Drive puts the map on one side and speed, trip, media and quick controls on the other. The map side (Left or Right) is a setting on every Settings screen. The top bar shows the clock, the date, the page dots, the weather, Bluetooth, Wi-Fi and Settings.

### Weather

![Weather screen: current conditions and the next days on the left, a cloud map on the right](docs/screenshots/weather.png)

Weather shows the current conditions, humidity, wind, rain chance and clouds, plus the coming days. The forecast comes from Open-Meteo. The cloud map uses OpenWeatherMap when `OPENWEATHERMAP_API_KEY` is set in `local.properties` at build time. With no key, the rest of the screen still works.

### Radio

![Radio screen: Tamil tab selected, six Tamil music stations, player on the left](docs/screenshots/radio.png)

Radio plays live internet music stations, grouped by language: Telugu, Kannada, Tamil, Hindi and English. The English tab includes current chart and dance stations. Pick a station to play it, and use the player on the left to pause or change station.

### Settings

Settings opens from the gear at the top right. The left rail has seven items, in this order:

1. Look & Layout
2. Screens
3. Dock Slots
4. Radio
5. Preferences
6. Backup
7. About

The bar at the bottom of every Settings screen has Map side, Accent and Done.

### Look & Layout

![Look & Layout settings: accent colour, vehicle and driver, map style, car icon and colour, welcome screen, night dim](docs/screenshots/settings-look-layout.png)

Look & Layout sets the accent colour, the driver name, the car name, the map style, the car icon and its colour, the welcome screen, and night dim. Changes apply immediately.

### Screens

Screens turns each screen on or off and sets which screens you swipe between. At least the screens you use stay available from the dock and the top bar.

### Dock Slots

Dock Slots assigns any installed app to any of the 7 dock slots. Holding a dock slot opens the same setting for that slot.

### Radio

![Radio settings: language tabs with show, hide and reorder, and the station list with Edit on each station](docs/screenshots/settings-radio.png)

Settings → Radio shows, hides and reorders the language tabs on the Radio screen. At least one language tab stays on. Each station can be edited: its name, its subtitle and its stream URL. If a stream stops working later, paste a new URL here. Reset Defaults puts the stations and tabs back.

### Preferences

Preferences picks the app for each role, such as Maps, Offline Maps and Music. The dock updates to match.

### Backup

Backup exports the settings to `Download/wagonr-launcher-config.json`, imports a saved file, or resets to defaults. The file name keeps the original name so backups from earlier versions still import.

### About

![About Cockpit Launcher 5.0 (14), created by apukale, with the GitHub link](docs/screenshots/settings-about.png)

About shows **Cockpit Launcher**, the version and version code, **Created by apukale**, the GitHub link `https://github.com/apukale/cockpit-launcher`, a short summary, and the package name with the Android version.

## Tested on

MuMu Player, "Car HU" instance, 1280×720, Android 12 (API 32). The launcher supports Android 8 and later (`minSdk 26`) and is built for Android 9+ head units with a 1280×720 landscape screen.

## Build and install

The Android project is at the repository root. You need JDK 17 and Android SDK 33. Android Studio can open the folder, or from a terminal:

```bash
gradle :app:assembleRelease
```

The APK is `app/build/outputs/apk/release/app-release.apk`.

To sign it with your own key, copy `keystore.properties.example` to `keystore.properties` and fill in your keystore details. Without that file the release APK is unsigned. `keystore.properties` and the keystore are gitignored. An update installs over an earlier build only when it is signed with the same key.

Install with adb:

```bash
adb install -r CockpitLauncher-v5.0.apk
```

Optional keys belong in `local.properties`, which is gitignored. Copy `local.properties.example`:

- `OPENWEATHERMAP_API_KEY` for the cloud layer on the weather map

Never commit those values.

## Credits and license

Cockpit Launcher is created by **apukale**.

Map data © OpenStreetMap contributors. Weather from Open-Meteo. Cloud tiles from OpenWeatherMap when a key is set.
