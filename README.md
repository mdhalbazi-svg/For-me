# Prayer Clock Android

This archive is a corrected Android Gradle project scaffold for the Prayer Clock sample app. The Android application module is `app/`.

## GitHub Actions build

1. Create a GitHub repository.
2. Extract this ZIP and upload the **contents** of this folder to the repository root.
3. Confirm `.github/workflows/android-build.yml` is present at that exact path.
4. Push to the `main` branch, or select **Actions → Android APK and AAB → Run workflow**.
5. Open the completed workflow run and download the `prayer-clock-android-*` artifact.

The workflow provisions JDK 17, Gradle 8.11.1 and Android SDK 36. It generates the Gradle Wrapper and its JAR in the GitHub runner, runs unit tests, then builds a debug APK, release APK and release AAB.

## Google Play signing

The debug APK is signed automatically with Android's debug key. A release APK/AAB is signed only when all four GitHub Actions repository secrets are configured:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded Java keystore (`.jks`).
- `ANDROID_KEYSTORE_PASSWORD`: keystore password.
- `ANDROID_KEY_ALIAS`: key alias.
- `ANDROID_KEY_PASSWORD`: key password.

If none of these secrets are set, release artifacts are generated unsigned and are **not uploadable to Google Play**. If only some are set, the workflow stops with an error rather than silently producing a wrongly signed release. Keep the keystore and passwords private; never commit them to this repository.

To create the Base64 value:
- Linux: `base64 -w 0 release-key.jks`
- macOS: `base64 release-key.jks | tr -d '\n'`
- Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes('release-key.jks'))`

## Current application scope and limitations

This archive is not the previously described complete international prayer application. It is a small working-scope starter app whose current screen and widget use fixed sample coordinates for Batkhela, Pakistan (34.62, 71.97) and the `Asia/Karachi` time zone.

Implemented in source:
- A solar calculation baseline with configurable Fajr/Isha angles, Hanafi/Shafi Asr, and minute adjustments.
- Time-zone-aware conversion for the selected civil time zone.
- Three visual themes.
- Individually selectable prayer alerts saved in app preferences.
- Daily recurrence for enabled alerts and restoration after reboot, time-zone changes, system time changes, and app replacement.
- One Glance home-screen widget.
- A GitHub Actions workflow for tests and APK/AAB outputs.

Not implemented:
- Location picker, GPS, world city database, or country selection.
- Named calculation-method presets (Karachi, MWL, ISNA, Egyptian, Umm al-Qura).
- High-latitude fallback rules.
- Full 14-language localization and complete RTL review.
- Three responsive widget sizes.
- User-imported Adhan recordings or a licensed bundled Adhan.

The current calculator intentionally does not invent high-latitude times when solar angles are unavailable; it returns `--:--` for those events. Validate all prayer times against a trusted local timetable before religious use.

## Toolchain

- Android Gradle Plugin 8.10.1
- Gradle 8.11.1
- Kotlin 2.0.21
- JDK 17
- compileSdk / targetSdk 36
- minSdk 24 with Java API desugaring
