# DSChat release checklist

## Build and validate

1. Confirm the revision and the `versionName` and `versionCode` in [app/build.gradle.kts](../app/build.gradle.kts). Increase the version code for an update.
2. With JDK 17 and Android SDK Platform 37 installed, run the checks below. Run the instrumented tests on a device or emulator running Android 12 or later.
3. Build the minified release APK with `assembleRelease`. The output is `app/build/outputs/apk/release/app-release-unsigned.apk`.
4. Sign the release APK with the project's release key. Keep the keystore and its credentials outside the repository. The [release workflow](../.github/workflows/release-build.yml) can be run manually when signing secrets are configured in GitHub Actions. It uploads signed build artifacts to the workflow run.
5. Verify the signed APK with Android SDK Build Tools. Confirm that the certificate SHA-256 matches the expected release certificate.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease
apksigner verify --verbose --print-certs /path/to/signed-release.apk
```

## Device checks

- Smoke-test a clean install of the signed APK. Connect DeepSeek with a test key, send a message on Flash and Pro, and check reply details and estimated costs. Confirm that the key and chat survive an app restart.
- For a same-key update, install over the preceding release and check that chats and settings are accessible. When moving a device from a debug APK to a release APK signed with a different key, Android requires uninstalling the debug app first. Export any needed chats before uninstalling and expect to re-enter the API key.
- Record the revision, signed APK SHA-256, signing certificate SHA-256, test device, and checks performed.

## Publish

Upload the verified signed APK to GitHub Releases for the matching tag. Write the notes in English and document the reinstall requirement when switching from the debug signing key. Confirm the public release asset name and checksum.
