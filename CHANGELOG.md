# Changelog

All notable changes to Hishab Ledger are documented in this file.

## [2.0.0] - 2026-12-23

### Added
- Complete product-level visual redesign inspired by refined glossy minimalism with centralized Light (`Warm Ivory & Deep Forest`) and Dark (`Deep Charcoal & Muted Forest`) color-token systems.
- Unified custom optical vector icon system (`HishabIcons`) across all navigation, ledger, transaction, backup, security, and settings surfaces.
- Custom geometric Hishab Ledger brand mark (`HishabBrandMark`), Android adaptive launcher icon (with monochrome Android 13+ themed layer), fallback mipmap PNGs, redesigned shortcut icons, and monochrome notification icon.
- New 4-destination floating translucent bottom navigation bar (`Home`, `Accounts`, `Reports`, `Settings`) with a center quick-add button and smooth animated selection indicator.
- Dedicated `Accounts` directory with category filters (`All`, `Shops`, `People`, `With Due`, `Settled`), search, duplicate-name disambiguation, and sorting sheet.
- Dedicated `Reports` screen calculated strictly from real ledger transactions, featuring date-range filters (`7D`, `30D`, `90D`, `All Time`), animated `Due vs Payments` comparison chart, payment ratio bar, and highest outstanding balances.
- Centralized motion system (`HishabMotion`) with fluid easing, animated Taka counters using tabular numerals, tactile press-scale & haptic feedback, PIN keypad shake animation, and reduced-motion accessibility support.
- Transaction editing directly from the account ledger timeline while preserving original entry timestamps and IDs.
- Smart offline local notification system powered by WorkManager (`SmartReminderWorker`), including:
  - Smart backup reminders based on real data, backup age, and change count with deduplication cooldowns and 24-hour snooze.
  - Real notification actions: `Open Backup`, `Backup Now`, and `Remind Later`.
  - Opt-in weekly and monthly activity summaries (never invents due dates).
  - Unfinished/interrupted backup recovery alert.
  - Quiet hours (10 PM – 8 AM) and Android 13+ `POST_NOTIFICATIONS` permission handling.
- Optional automatic local backup via Android Storage Access Framework (SAF), saving up to 5 rolling timestamped JSON backups verified before marking success.
- Unit tests verifying Taka formatting, Bangla digit localization, and `BackupReminderPolicy` smart notification rules.

### Changed
- Set Light Theme (`Warm Ivory #F7F7F2`, `Pure White #FFFFFF`, `Deep Forest Green #183D32`, `Muted Sage Green #91A995`, `Champagne Bronze #B99B70`) as the default for new installations while preserving existing saved theme preferences.
- Updated splash screen branding from `"A Product of Wafyro Software"` to `"From"` / `"Wafyro Software"` with a refined animated opening transition.
- Preserved the exact original `hishab_icon.png` artwork and configured Android 8+ adaptive launcher icon XML wrappers reusing it directly without redrawing or distorting it (monochrome themed icon omitted to avoid altering the original PNG).
- Redesigned `Home` dashboard, `Shop` ledger timeline, `Add/Edit Transaction`, `Add/Edit Account`, `Settings`, `Lock Screen` (tactile numeric keypad), `Onboarding`, `Recently Deleted`, PDF statement palette, and all dialogs.
- Removed stale legacy duplicate/uncompilable source files (`AppLock.kt`, `BootReceiver.kt`, `DueReminderReceiver.kt`, `ReminderScheduler.kt`).
- Bumped `versionName` to `2.0.0` and `versionCode` to `4` while keeping `applicationId` `com.wafyro.hishabledger` and full backward compatibility with existing local data and JSON backups.

### Security & Data Integrity (QA Remediation)
- **P0 — Corrupted storage protection:** `LocalStore.readState()` distinguishes empty first launch, valid ledger, corrupted/empty/truncated JSON, unsupported newer schema version, and I/O errors; preserves a copy of corrupted files, locks writes, keeps a rolling `.bak.json` last-known-good snapshot, and shows a non-destructive `StorageRecoveryScreen`.
- **P1 — Hardened backup validation:** `LocalStore.validateBackupJson()` validates format, schema version, duplicate IDs, blank IDs/names, exact integer amounts, transaction types, non-negative timestamps, account references, and overflow before modifying live data, with deterministic `Merge` / `Replace`.
- **P1 — Overflow-safe financial arithmetic:** Added `SafeMoney` (`Math.addExact` / `Math.subtractExact` / `Math.negateExact`) across `HishabViewModel`, `ReportsScreen`, `ShopScreen`, `AddTxDialog`, `AddShopDialog`, `PdfExport`, and `LedgerWorkers`.
- **P1 — Safe, idempotent legacy migration:** `migrateLegacyFiles()` validates source data, writes and verifies via temp file + `fsync`, checks rename/move/commit results, preserves source files on failure, and is safe to rerun repeatedly.
- **P2 — WCAG AA contrast & token cleanup:** Updated Light `textMuted` (`#59615B`), Dark `textMuted` (`#98A29B`), Light `warning` (`#7A5B25`), and introduced `champagneText` (`#705633` light / `#DFC59E` dark), keeping `#B99B70` strictly decorative. Replaced hardcoded color literals with centralized `HishabColors` tokens.
- **P2 — Save & auto-backup reliability:** `HishabViewModel` retains `pendingSave` on write errors with a `Retry` action; `AutoBackupManager` refuses to back up corrupted data and never prunes older rolling backups before confirming the new copy passes validation.
- **Transaction immutability:** Removed transaction editing UI and `HishabViewModel.updateTx()` so saved transactions cannot be edited; deletion, Undo, 30-day Recently Deleted recovery, and account/shop editing remain preserved.
- **About & FAQ sections:** Added a localized About screen (`Hishab Ledger — Personal Due & Payment Tracker`, `2.0.0 (4)`, accurate local-storage privacy note, `From / Wafyro Software`, copyright) and a 14-item expandable FAQ accordion backed by `res/values/strings.xml` and `res/values-bn/strings.xml`.
- **Adaptive launcher icon framing:** Generated density-specific `ic_launcher_foreground.png` layers (`mdpi`–`xxxhdpi`) centered with a `16dp` inset from the untouched original `hishab_icon.png` (removing only the opaque outer black corner matte) over a gradient matched to the icon's own green edges, preventing clipping across circle, rounded-square, and squircle masks.
- Expanded JVM unit test coverage across `LedgerLogicTest`, `DataSafetyAndBackupTest`, and `SafeMoneyTest`.

## [1.1.1] - Unreleased

### Added
- Show the transaction date separately from the entry timestamp.
- Add configurable app-lock grace periods: immediate, 30 seconds, 1 minute, and 5 minutes.
- Add text statements with up to 15 recent entries and PDF statements containing the full account history.

### Improved
- Precompute ledger balances when data changes and perform normal saves in the background.
- Warn about accounts with matching names or phone numbers.
- Configure release builds with code minification and resource shrinking.

### Security and recovery
- Support resetting the app PIN with the device screen-lock credential where available.
- Document that PIN recovery without a device screen lock may erase local ledger data.

## [1.1.0] - Unreleased

> Add the verified changes for version 1.1.0 here before publishing this changelog. The available project notes do not provide a complete, reliable list of changes specific to this version.

## [1.0.0] - Initial release

- Initial public release of Hishab Ledger.
- Track personal dues, receivables, and payments with an offline-first ledger.
- Store ledger data locally on the device.
- Provide account and transaction history, backup/restore, and statement-sharing features.
