# SOUND — Offline Money Tracker

SOUND is a free-first Android finance tracker built around local storage and user-controlled backups.

## Current implementation
- Kotlin, Jetpack Compose, Room (SQLite) and Material 3
- Legacy prototype data migration from SharedPreferences into Room
- Multiple wallets with opening balances
- Income, expenses and wallet-to-wallet transfers
- Transfers are excluded from income/expense reports and preserve combined wealth
- Transaction history with search, filters and deletion
- Monthly category budgets and savings goals
- Monthly/all-time cash-flow and category spending reports
- AES-256-GCM encrypted backup and restore using a user passphrase
- No internet permission, account, advertising, analytics or bank integration

## Build
The repository uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21, KSP, Room 2.6.1 and Java 17. GitHub Actions runs unit tests and assembles a debug APK on pushes to `feature/offline-money-tracker` and pull requests targeting `main`.

## Privacy and backup
Financial data remains in the app's private Room database. Backup files are encrypted locally; SOUND does not upload them. The backup passphrase is not stored or recoverable by SOUND. Keep it safe.

## Current limitations
The app is still under development. Automated build verification and real-device QA must pass before calling it release-ready. Advanced recurring transactions, wallet editing/archiving, scheduled reports and broader accessibility/device testing remain future work.
