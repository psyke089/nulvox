# Nulvox

Offline, read-only Android viewer for 3D print models. Open a file through
the system document picker or send one from another app. Drag to orbit,
pinch to zoom and move two fingers together to pan. Reset fits the complete
model without changing visibility. The layers button toggles the object
panel. Share sends a PNG of the current render without the controls.

## Formats and limits

- Binary and ASCII STL. A binary file has a single mesh. Named ASCII solids
  are separate entries.
- 3MF meshes, build items, nested components and transforms, including
  references to other model parts in the package. Base material display
  colors and vertex colors are supported. Textures, transparency, slicer
  settings and proprietary part metadata are not interpreted.
- STEP and STP in ISO 10303-21 text form. The importer tessellates geometry
  and lists mesh occurrences with their assembly paths when available.
  It requires Android System WebView with WebAssembly exception support.
  External CAD files referenced by an assembly are not loaded.

The Android picker allows any MIME type because document providers can
misidentify CAD files. The app inspects the data stream. Other apps can use
ACTION_VIEW or ACTION_SEND with a readable content URI and a matching
model or binary MIME type. No broad storage or internet permission is used.
The PNG is served from memory until replaced, the activity is destroyed or
five minutes elapse. A recipient can keep its own copy.

Provisional limits include 32 MiB for STEP input, a two-minute STEP timeout,
256 MiB of decompressed 3MF data, 384 MiB of ASCII STL, 4,096 displayed
parts and a mesh buffer budget of one third of the Java heap limit capped
at 96 MiB. Available memory and geometry complexity can lower these limits.
The app does not repair malformed models.

## Build and verification

Use the shared Android development shell on dune and the Gradle wrapper.

```sh
nix develop ~/devshells/android
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
The shell provides JDK 21, Android SDK 37 and Build Tools 36.0.0, including
the AAPT2 override for NixOS.

For an on-device check, open a two-part STEP assembly from the system picker.
Verify that both entries appear, hide one, rotate and zoom, reset and reopen
the list. The part should remain hidden in the viewer and share preview.
This exercises the actual WebView script policy and the bridge to Kotlin,
which JVM tests cannot cover.

## STEP dependency

Nulvox uses **Open CASCADE Technology 7.6.1** through
[occt-import-js 0.0.23](https://github.com/kovacsv/occt-import-js/tree/0.0.23).
The unmodified JavaScript loader and WebAssembly module, LGPL 2.1 licenses,
OCCT exception, source links and replacement instructions are distributed
in [assets/step](../app/src/main/assets/step/NOTICE.txt). The package is bundled
so builds do not need npm and the app can import without a network connection.
The temporary WebView only serves the packaged page, scripts, module and
selected document. Its script policy permits Embind to generate function
wrappers. Model data is read as bytes and never inserted into script text.
