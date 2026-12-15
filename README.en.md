# SwayWall

[English](README.en.md) · [Bahasa Indonesia](README.md)

![SwayWall screenshots: home, Shape editor, and Sway editor](docs/screenshots.jpg)

A lightweight Android live wallpaper in 5 languages (Indonesian, English,
Japanese, Russian, Spanish), written in native Java without AndroidX.
The APK is about 54 KB and asks for no internet or gallery permission;
photos are picked through the system photo picker or a gallery app.

Latest source version: **2.3**. Published APKs are on the
[Releases](https://github.com/HayaseMSA/swaywall/releases) page.

## Features

- **Shape** — your photo sits inside one of 6 shapes on a matching
  background, then expands to fill the screen when you unlock.
- **Sway** — mark an area of the photo with a brush, eraser, or wand;
  that area stretches and sways with your phone's tilt.
- ibisPaint-style editor: locked page, scrollable tool row, undo,
  pan tool, pinch zoom, and changeable marker color.
- Stops when the screen is off or battery saver is on.

## New in v2.3

- The photo picker now opens the gallery directly (system photo picker
  on Android 13 and above) instead of a file-manager chooser.

## Requirements

- Android 8.0 (API 26) or above.
- Install Sway mode as the **Lock screen** wallpaper; Shape mode as
  **Home screen and lock screen**.

## Building from source

You need JDK 17 and Android SDK platform 34 + build-tools 34.0.0.
Adjust the paths in `build.sh`, then run:

```bash
./build.sh
```

The built APK lands in the folder above the project folder. A debug
signing key is generated automatically on the first build and is not
included in this repository.

## License

[MIT](LICENSE) © 2026 HayaseMSA.
