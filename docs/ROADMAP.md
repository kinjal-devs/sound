# SOUND roadmap

## Implemented on feature/offline-money-tracker
- [x] Jetpack Compose Android app and offline-only manifest
- [x] Room database for wallets, transactions, category budgets and savings goals
- [x] One-time import of prototype SharedPreferences transactions
- [x] Multiple wallets with opening balances
- [x] Income, expense and transfer entry
- [x] Transfer-aware wallet balances and cash-flow accounting
- [x] Search, filters and transaction deletion
- [x] Monthly category budgets
- [x] Savings goals with contribution progress
- [x] Monthly and all-time category/cash-flow reports
- [x] Passphrase-based AES-256-GCM encrypted backup and restore
- [x] CI workflow for unit tests and debug APK assembly

## Remaining before release
- [ ] Verify CI test and APK build results
- [ ] Room migration tests and broader repository tests
- [ ] Wallet rename/archive and transaction edit/recurring workflows
- [ ] More report ranges, trends and exportable reports
- [ ] Device QA, accessibility with screen reader and small-screen testing
- [ ] Backup restore testing across devices and app reinstalls
