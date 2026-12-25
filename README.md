# Duely

A subscription calendar for Android. See what is due each month on a spiral-bound calendar with pages that curl as you flip them.

<p>
  <img src="docs/screenshot.png" width="270" alt="December 2026 with today marked and paid subscriptions checked">
  <img src="docs/flip.gif" width="270" alt="Calendar page flipping from December to January">
</p>

## Features

- Page flip that follows your finger, by swipe or arrow
- Rolling total that shows what is left to pay this month
- Today marked on the calendar, with a checkmark on renewals already paid
- Several renewals on one day stack together, and tapping the day opens a list with their total
- Monthly and yearly subscriptions
- Upcoming list sorted by date, price or name
- Monthly average and yearly totals
- Data stored on the device, with no account and no internet permission

The app starts with sample subscriptions that you can edit or delete. Prices are in US dollars.

## Requirements

- An arm64 phone with Android 16 or newer
- To build: Android SDK 37.2 and a recent JDK (built with JDK 27)

## Install

```sh
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Release builds are signed with your local debug key unless you point Gradle at your own keystore. To sign with a release key, create a keystore with a key named `duely` and add this to `~/.gradle/gradle.properties`:

```properties
duely.keystore=/path/to/duely-release.jks
duely.keystore.password=your-password
```

Keep the keystore and its password backed up. Android only installs an update over an existing app when both are signed with the same key.

## Tests

```sh
./gradlew :app:testDebugUnitTest
```

## How it works

Built with Kotlin and Jetpack Compose. Each month is drawn on a single canvas, and an AGSL shader in [`PageCurl.kt`](app/src/main/java/app/duely/ui/PageCurl.kt) bends the page on the GPU.

## Credits

- Design inspired by the subscription calendar interaction by Maksym Kunytsia ([@marten_maxxx](https://x.com/marten_maxxx)). This is an independent recreation and is not affiliated with the designer.
- [Inter](https://github.com/rsms/inter) typeface, under the [SIL Open Font License](licenses/Inter-OFL.txt)
- Several logo shapes from [Simple Icons](https://github.com/simple-icons/simple-icons)

## License

[MIT](LICENSE). Product names and logos are trademarks of their respective owners and are not covered by this license.
