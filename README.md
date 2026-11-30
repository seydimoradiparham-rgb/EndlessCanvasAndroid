# Endless Canvas for Android

A native Android infinite-canvas drawing app, built with Kotlin. This is an independent implementation inspired by spatial drawing workflows; it does not include proprietary code or assets from Endless Paper.

## Current foundation
- Native Android custom View (no WebView)
- Infinite-world coordinate system with pinch zoom and two-finger pan
- Smooth freehand strokes with round joins/caps
- Brush colors, brush size, eraser
- Undo / redo
- Autosave of the current canvas
- PNG export to Pictures/EndlessCanvas
- Adaptive grid and compact tool palette

## Build an APK
A GitHub Actions workflow is included. Push to main or run Actions > Android APK > Run workflow. Download the generated APK from the workflow run's Artifacts section.

You can also build locally with Android Studio (JDK 17, Android SDK 35).

## Roadmap
1. Project gallery, multiple canvases and robust project-file format
2. Layers, layer visibility/reordering and layer-specific undo
3. Lasso selection, move/scale/rotate and clipboard
4. Image/PDF import, page navigation and export
5. Brush engine upgrades, stylus pressure/tilt and configurable gestures
6. Performance: tiled rendering, spatial indexing and large-canvas stress tests
7. Tablet-first adaptive interface, onboarding, accessibility and localization

## Important
The canvas is not restricted to a fixed page, but the renderer still applies safe zoom and memory limits. Export dimensions are bounded to avoid exhausting device memory. This is an early foundation, not yet feature-equivalent to a commercial iPad app.
