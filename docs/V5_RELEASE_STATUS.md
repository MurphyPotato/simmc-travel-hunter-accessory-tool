# v5 Release Status

v5 is the recommended Windows and Android release. It preserves the validated v5 OCR and calculation behavior while adding an isolated, production-signed Android package.

## Artifacts

- `travel-hunter-accessory-tool-v5-win.zip`
- `travel-hunter-accessory-tool-v5-android.apk`

Authoritative SHA-256 values are in `checksums/SHA256SUMS.txt`. The Android signing certificate fingerprint is in `checksums/ANDROID_SIGNING_CERT_SHA256.txt`.

## Release Guarantees

- Windows only listens on `127.0.0.1` and validates Host and same-origin writes.
- Android does not request networking or sensitive device permissions.
- Both platforms persist only confirmed accessory fields and validated PNG tooltip crops.
- v5 storage is isolated from v4 and starts empty.
- Android v5 is a non-debuggable release APK signed with the long-term production certificate.
- Android backup settings remain unchanged from v4.

## Commands

```bash
npm test
npx tsc --noEmit
npm run build:v5
npm run build:android:v5
npm run package:win:v5
npm run package:android:v5:release
node tools/verify-v5-portable.mjs
node tools/verify-android-v5-source.mjs
```

The production keystore and password file are intentionally excluded from Git and GitHub Release assets.

## Verification Result

- Vitest: 62/62 passed.
- TypeScript and v1, v2, v3-old, v3, v4, v5, Android v2, Android v4 and Android v5 web builds passed.
- Windows portable security verification passed, including CSP, no CORS, Host checks, same-origin writes and PNG tooltip validation.
- Android APK is zipaligned, non-debuggable and signed with the published RSA 4096-bit certificate using APK Signature Scheme v2.
- Android package is `com.travelhunter.accessorytool`, version `5.0` (`50000`), with no Internet, camera, microphone, location or media-reading permission.
- Android merged Manifest keeps `allowBackup=true` and `usesCleartextTraffic=false`.

Physical installation on Redmi K50 / HyperOS remains a player-side acceptance check because no Android device is attached to the build environment.
