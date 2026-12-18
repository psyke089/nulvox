# Nulvox

Minimal native Android project written in Kotlin.

## Build

Use the shared Android development shell on dune:

```sh
nix develop ~/devshells/android
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
The project uses JDK 21, Android SDK 37 and Build Tools 36.0.0, matching the
shared shell and Drizziq's Android configuration. The shell configures AAPT2 for
NixOS.
