<p align="center">
  <img src="Hishab-Ledger-Banner.webp"
       alt="Hishab Ledger — Personal Due & Payment Tracker"
       width="100%">
</p>

<h1 align="center">Hishab Ledger</h1>

<p align="center">
  <strong>Personal Due & Payment Tracker</strong><br>
  Track what you owe. Record what you pay. Keep your ledger clear.
</p>

<p align="center">
  <a href="https://apkpure.com/p/com.wafyro.hishabledger">Download on APKPure</a> ·
  <a href="https://github.com/afeemuhammodwafy1/hishabledger">Source code</a>
</p>

Hishab Ledger is an offline-first Android app for an individual who wants to keep track of money owed to shops or people. Create personal ledger accounts, record dues and payments, follow outstanding balances, review reports, and export or back up your records.

Ledger data is stored locally on the device. Hishab Ledger is a personal due and payment tracker—not a point-of-sale system, inventory manager, or shopkeeper accounting platform.

## App information

| Item | Details |
|---|---|
| App name | Hishab Ledger |
| Category | Personal Due & Payment Tracker |
| Version | **2.0.0** |
| Version code | **4** |
| Application ID | `com.wafyro.hishabledger` |
| Platform | Android |
| Minimum Android version | Android 8.0 (API 26) |
| Programming language | Kotlin |
| UI toolkit | Jetpack Compose with Material 3 |
| Developer | Wafyro Software |

## Features

### Personal ledger management

- Create separate ledger accounts for shops and individuals.
- Add optional phone numbers, addresses, and opening balances when creating an account.
- Record due and payment transactions against an account.
- Support partial payments and track the remaining balance.
- View account balances, total payable, due added, total paid, and transaction history.
- Search, filter, and sort accounts and ledger entries.
- Review recently deleted records and restore them during the retention period, or permanently delete them.

### Reports and summaries

- Review ledger activity over 7-day, 30-day, 90-day, and all-time periods.
- Compare dues added with payments recorded.
- View net period change and payment ratio.
- Review account-level and overall ledger summaries, including accounts with the highest outstanding balances.

### Statements and export

- Export transaction data as CSV for use in spreadsheet applications.
- Share a text statement with account totals and recent transaction details.
- Generate and share PDF account statements.
- Export the ledger as a JSON backup and restore it later.
- Choose between merging imported data with the existing ledger or replacing the current ledger.
- Share backup files through Android's available sharing options. Where supported, a Google Drive app can be selected as the destination.

> Selecting Google Drive from the Android sharing flow is a user-initiated file upload. It does not provide automatic cloud backup or device-to-device synchronization.

### Privacy and personalization

- Core ledger operations work offline and do not require account sign-up.
- Ledger records are kept in the app's private local storage.
- Choose English or Bangla.
- Choose Light, Dark, or System appearance.
- Protect app access with an optional PIN and supported biometric or device-credential authentication.
- Configure the app-lock timeout and use its lockout behavior after repeated incorrect PIN attempts.

### Reminders and backup support

- Receive scheduled reminders and ledger summaries through Android notifications, subject to notification permission and device settings.
- Configure reminder preferences, including available quiet-hour and snooze options.
- Use optional local backup scheduling when a destination has been selected through Android's document access flow.

Notification delivery and scheduled background work can be affected by Android permissions, battery restrictions, and device-specific background execution policies.

## Screenshots

Add current, unmodified app screenshots to `docs/screenshots/` and update the paths below when those files are committed:

```markdown
![Home dashboard](docs/screenshots/home.png)
![Account ledger](docs/screenshots/account-details.png)
![Create account](docs/screenshots/new-account.png)
![Reports](docs/screenshots/reports.png)
```

Do not leave a screenshot reference in this section unless the corresponding image is present in the repository.

## Technology stack

| Area | Implementation |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose, Material 3 |
| Android Gradle Plugin | 8.7.3 |
| Gradle wrapper | 8.9 |
| Java compatibility | Java 17 |
| Android SDK | Compile SDK 35; target SDK 35; minimum SDK 26 |
| Local ledger storage | JSON in app-private internal storage |
| Local preferences | Android SharedPreferences |
| Background work | WorkManager |
| Release optimization | R8/ProGuard minification and resource shrinking |

## Architecture

The application follows a local-first Android architecture. UI components collect user actions, the ViewModel coordinates ledger state and calculations, and the local storage layer persists ledger records.

The main source package is:

```text
app/src/main/java/com/wafyro/hishabledger/
```

Key responsibilities include:

| Component | Responsibility |
|---|---|
| `MainActivity.kt` | Android activity entry point and startup setup |
| `AppRoot.kt` | Root composable, screen routing, and app-lock integration |
| `Models.kt` | Account and transaction data models |
| `HishabViewModel.kt` | Ledger operations, balance calculations, and UI state |
| `LocalStore.kt` | Local JSON persistence, backup/restore, and data migration |
| `SecurityStore.kt` | PIN and app-lock preferences |
| `LockScreen.kt` | PIN and biometric/device-credential unlock UI |
| `HomeScreen.kt`, `ShopScreen.kt` | Dashboard, account overview, and account transaction history |
| `SettingsScreen.kt` | App preferences, backup/restore, and export actions |
| `RecentlyDeletedScreen.kt` | Restore or permanently delete removed records |
| `StatementShare.kt`, `PdfExport.kt` | Text and PDF statement generation and sharing |
| `Localization.kt`, `Formatters.kt`, `Theme.kt` | Language, number formatting, and theme support |

### Data flow

1. A user interacts with a screen or dialog.
2. The UI forwards the action to `HishabViewModel`.
3. The ViewModel updates ledger state and calculates the relevant balances and summaries.
4. The local storage layer serializes ledger data as JSON and writes it to app-private storage.
5. Export, backup, restore, and sharing operations run when initiated by the user or according to configured local backup/reminder preferences.

## Getting started

### Requirements

- Android Studio
- Android SDK Platform 35
- JDK 17
- An Android device running Android 8.0 (API 26) or newer, or a compatible emulator

### Clone the repository

```bash
git clone https://github.com/afeemuhammodwafy1/hishabledger.git
cd hishabledger
```

Open the project root in Android Studio and allow Gradle sync to complete.

### Build a debug APK

On Linux or macOS:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The debug APK is normally generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Build a signed release

Keep release signing credentials private. Never commit your keystore or passwords to the repository.

1. Create a release keystore and keep a secure backup.
2. Copy `keystore.properties.example` to `keystore.properties` if that example file is present in the checkout.
3. Configure the keystore path, store password, key alias, and key password using the property names expected by the project's Gradle configuration.
4. Build the release APK:

```bash
./gradlew assembleRelease
```

To build an Android App Bundle:

```bash
./gradlew bundleRelease
```

The release configuration uses code minification and resource shrinking. Install and test the signed release build before distributing it. Losing the signing key can prevent updates to an existing app listing.

## Data storage, privacy, and security

- Ledger records are stored as JSON in the app's private internal storage. App preferences are stored locally using Android SharedPreferences.
- The app's normal ledger functionality is designed to work offline. The Android manifest has historically been configured without the `INTERNET` permission; verify the current manifest before making a release-specific permission claim.
- Hishab Ledger does not provide an account-based cloud synchronization service.
- Backup files contain account details and financial transaction records. Treat exported JSON, CSV, PDF, and statement files as sensitive data.
- Backup export and sharing are user-controlled. A file shared to a cloud-storage provider is then subject to that provider's own handling and privacy practices.
- Uninstalling the app, losing the device, or clearing app data can remove locally stored ledger records. Export backups regularly and verify that they can be restored.
- The app-lock feature is an access-control layer. Do not assume that it encrypts the local ledger JSON file or exported backup files.
- Keep a separate backup before using any PIN recovery flow that may reset local app data.

## Version 2.0.0 (4)

This README describes the 2.0.0 release line. The version values are intentionally documented as:

- `versionName`: `2.0.0`
- `versionCode`: `4`

Confirm the Gradle configuration and release artifact metadata before publishing a build. Do not infer that a build has passed device testing solely from a successful Gradle build.

## License

Hishab Ledger is distributed under the [MIT License](LICENSE). See the `LICENSE` file for the complete terms.

## Developer

**Wafyro Software**

Founder, CEO & Software Developer: **Afee Muhammod Wafy**
