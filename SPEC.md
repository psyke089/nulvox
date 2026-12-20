# Nulvox — Product and Technical Specification

**Status:** Product direction defined; implementation requirements draft

**Last updated:** 2026-12-20

## 1. Product

Nulvox is a read-only 3D model viewer for Android, aimed at people who want to
inspect models intended for 3D printing. A user can open a model, move around
it, hide individual parts, and share a still image of the view.

Nulvox is a viewer, not a modeling tool, slicer, printer controller, or file
manager. It does not edit, save, or upload model files.

## 2. Product principles

- **Viewer only:** never modify the source model or create a Nulvox project.
- **Direct manipulation:** make the model the focus; keep controls discoverable
  and unobtrusive.
- **Minimal interface:** prefer clear icons over text captions and avoid
  unnecessary explanatory copy. Controls still need accessible labels for
  assistive technology.
- **Futuristic visual style:** give Nulvox a distinctive cyberpunk identity:
  a sleek, immersive future-facing interface with vivid accents, strong
  contrast, legible controls, and an uncluttered layout.

## 3. Functional requirements

### Open and view models

- **FR-001:** The user can open a supported model from Android's system file
  picker or another app using Android's share/open flow.
- **FR-002:** The app displays the complete model, initially centered and fitted
  to the available viewport.
- **FR-003:** The user can orbit/rotate the model, zoom in and out, and pan the
  view using touch gestures.
- **FR-004:** A reset-view control returns the camera to a centered,
  fit-to-view position for the complete model. It does not change object
  visibility.
- **FR-005:** When a model contains separately identifiable objects or parts,
  the app presents them in a hideable object list. The user can hide or show
  each listed object independently.
- **FR-006:** The object list can be collapsed and reopened without changing
  object visibility.
- **FR-007:** If a format does not contain separate object identities, the
  viewer may show the model as one object. It must not imply that individual
  parts can be hidden when the source format does not distinguish them.
- **FR-008:** Unsupported, malformed, or unreadable files produce a concise,
  understandable error state; they must not crash the app.

### Share an image

- **FR-009:** The user can share a static image of the current model view using
  Android's system share sheet.
- **FR-010:** The shared image contains the rendered model and its current
  visible objects, without viewer controls or other app UI.
- **FR-011:** PNG is the initial image format. JPEG may be offered as an
  additional option if useful.
- **FR-012:** Image generation may use a temporary cache file for sharing. It
  is removed when no longer needed; the app does not keep a gallery, export
  history, or persistent copy.

## 4. File format support

“All popular formats” is not a finite or testable target, and formats vary in
what structure they preserve. Nulvox should support the common interchange
formats below in stages and state format limitations clearly. Support means
opening and rendering the model; it does not mean editing or converting it.

### Initial format targets

| Format | Extensions | Reason and expected behavior |
| --- | --- | --- |
| STL | `.stl` | Essential 3D-print mesh format. Support both binary and ASCII STL. Usually presents as one mesh; STL does not retain useful part names or color in the common case. |
| 3MF | `.3mf` | Preferred print-oriented format for richer model data. Preserve and display separate objects where available, with color/material presentation when supported by the file and renderer. |
| STEP | `.step`, `.stp` | Common CAD exchange format. Tessellate CAD geometry for display while preserving assembly/part structure and names where available. |

3MF is specifically designed for additive manufacturing and can carry richer
model information than STL. PrusaSlicer lists 3MF, STL, STEP, and OBJ among its
supported model formats and recommends 3MF over AMF. See the [3MF Consortium's
format overview](https://3mf.io/) and [Prusa's supported-format guide](https://help.prusa3d.com/article/supported-file-formats_1772).

### Follow-on candidates

- **OBJ (`.obj`, with companion `.mtl` and texture files when present):** common
  mesh interchange format; useful for material/color support, though its
  multi-file dependencies need careful handling.
- **IGES (`.igs`, `.iges`):** another CAD exchange format, useful for broader
  engineering compatibility after STEP.
- **PLY (`.ply`):** useful for scanned or colored mesh data; lower priority for
  a print-focused first release.
- **AMF (`.amf`):** a 3D-printing format, but lower priority because 3MF is the
  more practical modern target in common slicer workflows.
- **glTF/GLB (`.gltf`, `.glb`):** useful for general-purpose 3D assets and
  materials, but not a primary 3D-print interchange format.

These are candidates, not commitments for the first release. Their priority
should follow user-supplied sample files and implementation cost. CAD formats
such as STEP and IGES require geometry tessellation; rendering quality and
load time should be assessed against representative assemblies.

### Out of scope for the initial viewer

- **G-code:** describes printer toolpaths rather than a source 3D model. A
  toolpath preview would be a separate feature with different behavior.
- Proprietary slicer project formats beyond supported standard 3MF content.
- Editing, repairing, slicing, converting, or sending jobs to a printer.

## 5. Data and privacy

- The app does not require an account, backend, or network connection for its
  core viewer features.
- Open model files read-only through Android's document/file access mechanisms.
- Do not retain source models, make a recent-files list, or store viewing
  history or preferences tied to model contents.
- Avoid broad storage permissions; request only access needed to open a file
  selected by the user.
- The only generated file is the temporary image required by the share flow,
  subject to FR-012.

## 6. Interaction and visual design

### Visual identity

- Use a dark theme exclusively throughout the app. Do not provide a light
  theme or switch the app's theme with the system setting.
- Make the app feel like a futuristic interface for inspecting digital
  objects: precise geometry, crisp lines, dark surfaces, and luminous neon
  accents. Explore cyan, electric blue, violet, and magenta as a coherent
  palette rather than using every accent at once.
- Give controls and panels a polished, technical character through thoughtful
  depth, subtle glow, and restrained geometric detail. Avoid decorative noise,
  long explanatory copy, and effects that compete with the model.
- Keep the model clearly readable against the background. Lighting and visual
  effects should reveal its shape, including small details, and maintain
  contrast between the model, controls, and surrounding surfaces.

### Interaction and motion

- Keep the model large and visually dominant.
- Use a small set of icon-led controls for open, reset view, object list, and
  share. Add concise tooltips or accessible names where needed, rather than
  persistent text captions.
- Use familiar touch gestures and make the reset-view action easy to find.
- Let the object list overlay or dock without permanently shrinking the model
  view; make it easy to hide again.
- Use smooth, cohesive transitions between views and for opening or closing
  panels. Motion should feel responsive and futuristic, maintain the user's
  context, and never delay interaction unnecessarily.
- Respect Android's animation settings and provide an immediate or reduced
  motion experience when animations are disabled or reduced by the system.
- Provide accessible names, adequate touch targets, and support for Android
  font/display scaling where text is shown.

### App icon

- Design and create an original, recognizable Nulvox launcher icon that fits
  the app's futuristic cyberpunk identity and suggests its 3D viewer purpose.
  It should remain clear at small launcher sizes without relying on tiny text.
- Provide an Android adaptive icon with separate foreground and background
  layers and a monochrome layer for supported themed icons. Follow Android's
  current icon guidance: use a 108 × 108 dp canvas, keep essential foreground
  artwork within the central 66 × 66 dp safe zone, and let the launcher apply
  its mask. Provide a suitable legacy launcher icon for Android 7 (API 24–25).
- Check the icon against different launcher mask shapes, light and dark
  wallpapers, and themed icon rendering. See [Android's adaptive icon
  guidance](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive).

## 7. Technical baseline

The repository is a native Android application written in Kotlin. Its current
shell has one launcher `Activity` that displays the app name; no viewer
functionality exists yet.

- Application ID and namespace: `app.nulvox`.
- Minimum Android API: 24.
- Compile SDK: 37; target SDK: 37.
- Android Gradle Plugin: 9.4.1; Gradle wrapper: 9.9.1.
- Java source and target compatibility: 11.
- The shared `/home/psyke/devshells/android` Nix devshell provides JDK 21 and
  Android SDK Build Tools 36.0.0 with Android platforms 37.0 and 37.2. It also
  sets the AAPT2 override used for NixOS.

The documented debug build command is:

```sh
nix develop ~/devshells/android
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## 8. First-release acceptance criteria

The first release is ready when a user can:

1. Open a supported STL, 3MF, or STEP file from the Android file picker.
2. Inspect it using rotate, zoom, and pan controls.
3. Reset the camera to fit the complete model in view.
4. Hide and show individual parts when the file provides part structure, and
   collapse or reopen the object list.
5. Share a static PNG of the current view through Android's share sheet.
6. Close the app without finding a saved model, model history, or retained
   shared image in Nulvox.

The exact limits for file size, model complexity, and acceptable load time
remain to be set using representative files and target Android devices.
