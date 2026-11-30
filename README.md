# Endless Canvas for Android

A native Android infinite-canvas and digital drawing workspace. This is an independent project inspired by open-ended spatial canvas apps and professional raster drawing workflows. It does not contain proprietary source code, branding, or assets from other apps.

## Development build 0.7.0

### Workspace
- Home library with independent local projects
- Create, open, rename, duplicate and delete projects
- Grid-free infinite canvas with pinch zoom and two-finger pan
- Very wide practical zoom range
- Per-project drawing and viewport persistence

### Drawing studio
- Expanded drawing library with 30+ tools, including Studio Pen, Monoline, Technical Pen, Fountain Pen, Dip Pen, Fine Liner, Brush Pen, Calligraphy, Mechanical Pencil, HB Pencil, Soft Pencil, Colored Pencil, Graphite, Charcoal, Pastel, Watercolor, Gouache, Oil Paint, Round Brush, Flat Brush, Dry Brush, Marker, Chisel Marker, Highlighter, Soft Airbrush, Ink Wash, Chalk, Crayon, Pixel Brush, Splatter and multiple eraser sizes/softness styles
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
- Brush presets currently use native Android drawing effects and differentiated stroke profiles. They are an expanded starter brush engine, not yet equivalent to a mature GPU texture engine; true raster texture packs, tilt dynamics and custom brush authoring remain future work.
- Image/PDF import, true pixel layers, blend modes, masks, selection handles, pressure curves, tilt, custom brush creation, thumbnails, project archive/import and high-resolution tiled rendering remain future milestones.
- This build has not yet been device-tested. GitHub Actions compilation is not a substitute for testing on real phones and tablets.

## Store and monetization readiness\n- A dedicated adaptive launcher icon is included.\n- This project currently builds a debug APK; a store release still needs a release signing key, store listing assets, privacy disclosures and target-store validation.\n- No live ad network is enabled yet. A real ad integration needs the publisher's approved ad account and app/ad-unit IDs, plus the correct consent and privacy setup for the selected network and store.\n\n## Build APK
GitHub Actions builds an installable debug APK on pushes to main. Open Actions, select the latest Android APK run, and download its artifact. Debug builds use a debug signing key.

## Privacy
Projects are stored in the app's private storage on the device. No account or cloud sync is included.
