# Project status

## Corrections included in this revision
- Standard Android Gradle project/module layout.
- Application module dependencies and resource paths.
- API 36 compile/target configuration, compatible Android Gradle Plugin and Gradle versions.
- Java API desugaring for `java.time` on minSdk 24.
- A single canonical GitHub Actions workflow.
- CI installation of SDK 36, Gradle Wrapper generation, unit tests and APK/AAB tasks.
- Optional release signing with all-or-none secret validation and keystore alias verification.
- Time-zone-aware solar-time conversion for the sample location.
- Tests for chronological prayer times, time-zone offset, Hanafi/Shafi Asr, minute adjustments, invalid latitude and formatting.
- Persisted alert toggles, next-occurrence scheduling, and restoration after boot/time changes/app replacement.
- Launcher icon fallback for pre-Android-26 devices.

## Verification performed here
- ZIP integrity check.
- Required project paths checked.
- GitHub Actions YAML parsed.
- Prayer calculation Kotlin source compiled with the installed Kotlin compiler.
- Prayer-engine smoke checks executed successfully for Batkhela on 2026-12-05, including ordering, UTC/Pakistan offset and Hanafi/Shafi Asr distinction.

## Not verified here
- A complete Android Gradle build, Android resource linking, APK/AAB generation, emulator/device execution, notification delivery, exact-alarm behavior across OEM devices, and Play Console review. This environment has no configured Android SDK/Gradle installation and cannot claim those checks passed.

## Product scope still incomplete
This is not the full international prayer application. It still lacks the location picker/GPS, country-city database, named calculation-method presets (Karachi/MWL/ISNA/Egyptian/Umm al-Qura), high-latitude fallback rules, full 14-language localization, three adaptive widget sizes, and licensed/user-imported Adhan audio. The current sample is fixed to Batkhela coordinates and Asia/Karachi. Do not use it as a verified global prayer timetable.
