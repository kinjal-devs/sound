# Privacy

- No INTERNET permission is declared in the Android manifest.
- No advertising, analytics, login, cloud-sync, SMS, notification, contacts, or bank-access SDKs are included.
- Financial records are stored locally in the app-private Room database.
- The first Room launch imports the prototype's local SharedPreferences transactions.
- Android automatic backup is disabled.
- Backup export is user-initiated through Android's document picker.
- Backup content is encrypted with AES-256-GCM and a passphrase-derived key (PBKDF2-HMAC-SHA256).
- SOUND does not store the backup passphrase and cannot recover it.
- No data is uploaded by the app.
