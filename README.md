# Sound — Offline Money Tracker

Independent Android money tracker prototype. This project is separate from SIMBA and KLLM.

## Current implementation
- Kotlin + Jetpack Compose Android application
- Local transaction persistence
- Income and expense entry with categories and wallet labels
- Dashboard balance and cash-flow overview
- Transaction search, filtering and deletion
- Basic spending target and one savings goal
- No INTERNET permission, ads, analytics, login or bank connection

## Build
Open the repository in Android Studio, allow Gradle sync, and run the app on an Android 8.0+ device or emulator. The project currently uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21 and Java 17.

## Privacy
Financial records are stored locally in app-private SharedPreferences. Android automatic backup is disabled. No networking permission is declared.

## Not production-ready yet
Room/SQLite migration, complete budget and savings workflows, multiple wallets, transfers, edit/recurring transactions, reports, CSV import/export, encrypted backup/restore, automated tests and device QA remain outstanding.