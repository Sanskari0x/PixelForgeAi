# PixelForge AI — Advanced Android starter

A modular Kotlin + Jetpack Compose Android project with two entry workspaces: Photo Editor and Design Studio.

## Build
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- JDK 17
- compileSdk 35, minSdk 29
- Open in Android Studio, sync Gradle, then Build > Build APK(s).
- GitHub Actions builds a debug APK on push or manual dispatch.

## Implemented in this starter
- Two distinct Photo Editor and Design Studio entry points
- Dark purple UI, adaptive launcher icon, top tool dropdown
- Gallery image selection through Android Photo Picker (no broad photo permission request)
- Canvas preview with brightness, contrast and saturation preview controls
- Gradient or solid canvas background
- Brush overlay, simple paint-over mask overlay, text heading
- PNG export to Pictures/PixelForge AI through MediaStore, or a user-selected folder via Android's system folder picker
- JDK 17 CI workflow

## Not yet implemented
This is an advanced functional starter, not a finished Photoshop replacement. Non-destructive multi-layer editing, precise masks/eraser compositing, crop/transform, curves/HSL/LUT, font import, brush presets, project-file persistence, PDF/JPEG export, and on-device AI models still need dedicated engine work. The current mask is an overlay brush, not an image segmentation mask. The UI explicitly labels these limitations rather than pretending those tools work.
