# Endless Canvas for Android

A native Android infinite-canvas and digital drawing workspace. This is an independent project inspired by open-ended spatial canvas apps and professional raster drawing workflows. It does not contain proprietary source code, branding, or assets from other apps.

## Development build 0.6.0

### Workspace
- Home library with independent local projects
- Create, open, rename, duplicate and delete projects
- Grid-free infinite canvas with pinch zoom and two-finger pan
- Very wide practical zoom range
- Per-project drawing and viewport persistence

### Drawing studio
- 16 selectable brush presets: Studio Pen, Monoline, Technical Pen, Brush Pen, Calligraphy, HB Pencil, Soft Pencil, Graphite, Marker, Highlighter, Soft Airbrush, Ink Wash, Chalk, Crayon, Pixel Brush and Precision Eraser
- Brush library with live stroke previews
- 20-color palette
- Screen-space brush sizing
- Stylus pressure capture and pressure-sensitive stroke widths on compatible devices
- S Pen hover cursor, eraser-tip recognition, side-button handling where reported by Android, and configurable palm-touch guard
- Stroke smoothing and optional haptic feedback settings
- Undo/redo, layers, visibility, reorder, rename, lasso selection and basic transforms
- PNG export

### Compatibility and quality notes
- Minimum Android version: Android 8.0 (API 26)
- S Pen features are hardware- and Android-version-dependent; they require testing on the target Samsung device.
- Brush presets currently use native Android drawing effects. They are a starter brush engine, not yet equivalent to a mature GPU texture engine.
- Image/PDF import, true pixel layers, blend modes, masks, selection handles, pressure curves, tilt, custom brush creation, thumbnails, project archive/import and high-resolution tiled rendering remain future milestones.
- This build has not yet been device-tested. GitHub Actions compilation is not a substitute for testing on real phones and tablets.

## Build APK
GitHub Actions builds an installable debug APK on pushes to main. Open Actions, select the latest Android APK run, and download its artifact. Debug builds use a debug signing key.

## Privacy
Projects are stored in the app's private storage on the device. No account or cloud sync is included.
