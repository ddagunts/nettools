# Releasing NetTools

Releases are built, signed and published by GitHub Actions (`.github/workflows/release.yml`) when a version tag is pushed. Nothing is signed on a developer machine.

## One-time setup: the signing key

The key signs every release forever: Android only installs an update if it is signed with the same key. Keep two offline backups of the keystore and its passwords.

1. Create the keystore (RSA 4096, valid 30 years):

   ```sh
   keytool -genkeypair -v -keystore nettools-release.jks -alias nettools \
     -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=NetTools"
   ```

2. In the GitHub repository, open **Settings → Secrets and variables → Actions** and add:

   | Secret | Value |
   |---|---|
   | `NETTOOLS_KEYSTORE_BASE64` | output of `base64 -w0 nettools-release.jks` |
   | `NETTOOLS_KEYSTORE_PASSWORD` | the keystore password |
   | `NETTOOLS_KEY_ALIAS` | `nettools` |
   | `NETTOOLS_KEY_PASSWORD` | the key password |

3. Publish the certificate fingerprint in README.md under "Verify a download", so users can check it:

   ```sh
   keytool -list -v -keystore nettools-release.jks -alias nettools | grep SHA256
   ```

To sign a release build locally instead, copy the values into a `keystore.properties` file in the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). The file is git-ignored.

## Every release

1. Move the items under `## [Unreleased]` in `CHANGELOG.md` into a new `## [x.y.z] - YYYY-MM-DD` section, and update the links at the bottom.
2. If the release changes startup or a main screen, regenerate the Baseline Profile (needs KVM; downloads an emulator image the first time):

   ```sh
   ./gradlew :app:generateBaselineProfile -Pandroid.testoptions.manageddevices.emulator.gpu=swiftshader_indirect
   ```

3. Commit, then tag and push:

   ```sh
   git tag -a v1.0.0 -m "NetTools 1.0.0"
   git push origin main v1.0.0
   ```

The workflow runs the tests and lint, builds the minified release APK with `versionName` taken from the tag, checks the signature, and publishes the release with:

- `NetTools-v1.0.0.apk`, the signed APK
- `NetTools-v1.0.0.apk.sha256`, its checksum
- `NetTools-v1.0.0-mapping.txt`, the R8 mapping for reading crash stack traces
- release notes from the changelog section, plus the checksum and certificate fingerprint
- a build provenance attestation (`gh attestation verify NetTools-v1.0.0.apk -R ddagunts/nettools`)

Tags with a suffix (`v1.1.0-rc1`) are published as pre-releases. Version codes come from the version number (1.2.3 → 10203), so each final release needs a higher version than the last.

## Checks before tagging

```sh
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
# Screens, accessibility checks and screenshots on an emulator:
./gradlew :app:pixel6Api34DebugAndroidTest -Pandroid.testoptions.manageddevices.emulator.gpu=swiftshader_indirect
# Every tool on the minified release build, plus startup time:
./gradlew :baselineprofile:pixel6Api34BenchmarkReleaseAndroidTest -Pandroid.testoptions.manageddevices.emulator.gpu=swiftshader_indirect
```
