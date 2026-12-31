# PixelForge AI

**A native Android creative studio for photo editing and visual design.**

PixelForge AI is built with Kotlin and Jetpack Compose. The app combines a design canvas with a local-first photo editor, with a dark interface and mobile-friendly controls.

## Current features

### Create Studio
- Mobile canvas with draggable text, image and shape layers.
- Add rectangle, circle, pill, triangle-style, diamond-style and star-style elements.
- Typography controls for content, font size, weight, letter spacing, line spacing and alignment.
- Transform controls for scale and rotation; drag layers to reposition.
- Solid and gradient canvas backgrounds, plus editable layer colors.
- Layer selection and deletion.

### Photo Lab
- Import a photo from the Android document picker.
- Non-destructive live preview for exposure, contrast, saturation and temperature.
- Filter looks: Original, Vivid, Matte, Fade, Mono, Cool and Golden, with adjustable intensity.
- Color grading controls for tint, highlights and shadows.
- Optical blur preview on Android 12+ devices.
- Rotate, flip and centered square crop on export.
- Export an edited JPEG to **Pictures/PixelForge**.

### Photo Lab
- Import a photo from the Android document picker.
- Non-destructive live preview for exposure, contrast, saturation and temperature.
- Rotate and flip the image.
- Apply a centered square crop when exporting.
- Reset adjustments.
- Export an edited JPEG to **Pictures/PixelForge**.

## Requirements

- Android 10 (API 29) or newer.
- Internet is not required for the local photo editing tools.
- AI generation, cloud services and background removal are not included in the current build.

## Build from source

1. Open this repository in a recent Android Studio version.
2. Use JDK 17.
3. Allow Gradle to sync and download dependencies.
4. Run the app on an Android 10+ device or emulator.

The GitHub Actions workflow builds an installable debug-signed APK and publishes it to the repository's **Releases** page for each push to main. This debug APK is suitable for testing and sideloading; it is not a Play Store-signed production release.

## Download

Open [GitHub Releases](https://github.com/Sanskari0x/PixelForgeAi/releases) and download PixelForgeAI.apk from the latest release.

## Roadmap

- Persistent projects, autosave and durable undo/redo.
- Drag, resize and rotate layer handles with free positioning.
- Brush-based masking, selective adjustments, blend modes and precision transform handles.
- Advanced color tools: curves, HSL, selective color and presets.
- High-resolution PNG/JPEG and PDF export.
- AI image generation and background/object editing through a configured provider.

## Project details

- **Platform:** Android
- **Language:** Kotlin
- **UI:** Jetpack Compose / Material 3
- **Application ID:** com.pixelforge.ai
- **Minimum Android:** API 29
- **Compile SDK:** 35
