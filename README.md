<h1 align="center">Nulvox</h1>

<p align="center">A futuristic, offline 3D viewer for Android.</p>

<p align="center"><a href="https://github.com/psyke089/nulvox/releases/latest">Download APK</a> · Android 7.0+ · Version 1.0.0</p>

<p align="center"><img src="docs/screenshot.png" alt="Nulvox displaying a 3D model" width="300"></p>

Open STL, 3MF and STEP models, orbit and zoom, hide individual parts and share the current view as a PNG. Your models stay on your device.

## Build

```sh
nix develop ~/devshells/android
./gradlew testDebugUnitTest lintDebug assembleDebug
```

See the [technical notes](docs/technical.md) for format support, limits and dependency licences.
