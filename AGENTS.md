# Working on Nulvox

## Project workflow

- Treat [`SPEC.md`](SPEC.md) as the source of truth for product scope and
  behavior. Keep this file focused on development and agent workflow; put
  product requirements and user-facing behavior in `SPEC.md`.
- Favor quick iteration and low maintenance on the available Android device.
  Address device-specific issues when they are observed; do not add a device
  matrix, benchmarks, or frameworks without a concrete need.
- Keep the Kotlin implementation small. Add architecture layers and
  dependencies to support concrete behavior, not by default. Keep expensive
  parsing or rendering work off the main thread when needed for responsiveness.

## Dependencies and licensing

- Before adding geometry, rendering, or file-format dependencies, check their
  maintenance and license terms.
- Preserve required license and attribution notices for dependencies and
  assets in the repository.
- Prefer a low-maintenance dependency set. Do not add test or architecture
  frameworks without a concrete need.

## Development environment

- Use the shared Android devshell at `/home/psyke/devshells/android` and the
  checked-in Gradle wrapper. Its README and `flake.nix` document the available
  JDK, Android SDK packages, and NixOS AAPT2 setup.
- Do not install global packages or create another devshell without discussing
  it with the user. Keep machine-specific SDK paths out of tracked build
  configuration.
- The documented debug build is `./gradlew assembleDebug` inside that
  devshell.

## Test device and phone use

- The usual test device recorded in the Drizziq project is a **OnePlus 5T**
  with ADB serial `97be12c5` (README and verification report, 2026-11-05).
  Confirm its current presence and identity with `adb devices -l` before use;
  do not assume the serial or connection is unchanged.
- When more than one device is attached, target the intended device explicitly
  with `adb -s SERIAL`.
- Preserve installed app data and permissions during device checks. Do not
  uninstall the app, clear its data, or change permissions as a troubleshooting
  shortcut. If an install is blocked by a signing mismatch, stop and report it.
- If a requested device check cannot run because the phone is unavailable,
  report that as a device-verification limitation; it does not imply other
  checks failed.
- When the user requests verification, use the narrowest relevant check and
  report what was run.

## CI and releases

- GitHub Actions runs unit tests and Android lint on pushes to `main`. A `v*`
  tag builds and publishes the signed APK and SHA-256 checksum; the tag must
  match `versionName`. Manual workflow dispatch builds a preview artifact.
- Release signing uses the `NULVOX_KEYSTORE_B64`, `NULVOX_STORE_PASSWORD`,
  `NULVOX_KEY_ALIAS`, and `NULVOX_KEY_PASSWORD` GitHub secrets. Preserve the
  release key and signing identity for upgrades. Never commit secrets or keys.
- CI installs the Android SDK with `tools/install-android-sdk.sh`; local builds
  use the shared Android devshell and `./gradlew`.
