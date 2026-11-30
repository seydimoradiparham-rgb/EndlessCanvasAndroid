# Endless Canvas for Android

A native Android infinite-canvas workspace. This is an independent personal-use project inspired by the open-ended spatial canvas workflow of Endless Paper; it does not contain proprietary source code, branding, or assets from the iPad app.

## Current build (0.3.0 development)
- Home library with multiple independent projects
- Create, open, rename, duplicate and delete projects
- Per-project local persistence
- Grid-free blank canvas
- Pinch-to-zoom and two-finger pan with a very wide practical zoom range
- Brush size is set in screen pixels and converted to world-space width when a stroke begins
- Pen, eraser, color palette, brush-size slider
- Undo / redo and PNG export
- Remembers each project's zoom and viewport

## Build APK
GitHub Actions builds debug and unsigned release APKs on every push to main. Open Actions, select the latest Android APK run, and download the `endless-canvas-apks` artifact. The debug APK is directly installable. The release APK is unsigned until a personal signing key is configured.

## Planned next milestones
- Real layer stack and per-layer visibility
- Lasso selection, transform, copy/paste
- Image and PDF import
- Brush presets, pressure and tilt support
- Bookmarks and project thumbnails
- Large-project rendering optimizations and project archive/import

## Privacy
Projects are stored in the app's private storage on the device. No account or cloud sync is included in this personal-use build.
