# Birthdays

A simple Android app for remembering birthdays: a list of who's next, a calendar, widgets, and import from contacts and calendars. Everything stays on the phone. There is no account and no internet permission.

<p>
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="24%" alt="List of upcoming birthdays">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="24%" alt="Calendar">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="24%" alt="A person's details">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="24%" alt="Dark theme">
</p>

## Install

Add the repository from [schooicodes.github.io/birthdays](https://schooicodes.github.io/birthdays/) to an F-Droid app, or download the APK there. It needs Android 8 or later.

## Build

    ./gradlew assembleRelease          # app/build/outputs/apk/release/
    ./gradlew recordRoborazziDebug     # runs every test and takes pictures in app/screenshots

Set `sdk.dir` in `local.properties`, or open the folder in Android Studio, which does it for you. Release builds are unsigned unless there is a `keystore.properties`, which must never be committed.

## Permissions

`READ_CONTACTS` and `READ_CALENDAR` are optional, and only used when you import from them.

## Licence

[GPL-3.0-only](LICENSE). The bundled fonts, Fredoka and Figtree, are under the SIL Open Font License 1.1, in [`licenses`](licenses).
