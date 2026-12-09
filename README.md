# Step History Importer (Android source project)

This is a small Android Studio project that writes user-requested **manual-entry** `StepsRecord` rows to Health Connect. It is deliberately transparent: records are tagged as manual entries and the source device is named `Step History Importer`.

## Important limitations

- The app writes synthetic/manual step records. They are not evidence that the user actually walked those steps.
- Google Fit may show Health Connect data when **Sync Fit with Health Connect** is enabled, but display/aggregation is controlled by Google Fit and is not guaranteed.
- The importer does not inspect other apps' records before writing. If another source already recorded steps for a date, totals may overlap.
- Health Connect permission grants are app-specific. The user's existing Google Fit permissions do not automatically grant this app permission.

## Build

1. Install Android Studio (current stable) and Android SDK Platform 35.
2. Open this folder (`StepHistoryImporter`) in Android Studio.
3. Let Gradle sync.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Install the debug APK on the Android phone.
6. Open the app and grant **Read Steps** and **Write Steps** when prompted.

The app defaults to the previous year through yesterday (avoids creating a future-dated entry for an incomplete current day) and 10,000 steps/day. Select dates and tap **Import to Health Connect**.

## Technical basis

Uses AndroidX Health Connect `StepsRecord` and `insertRecords`. The record metadata uses `Metadata.manualEntry(...)` so the data is identified as manually entered, not automatically detected activity.
