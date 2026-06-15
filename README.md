<div align="center">

<img src="images/logo.png" alt="musplay" width="120"/>

# musplay

**A local music player for smart watches**

[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

**English** · [Русский](README_ru.md)

</div>

## About

**musplay** is a lightweight player for listening to music straight from your
watch — no cloud, no accounts. It targets Android watches (Min SDK 30 / Android
11+, target SDK 35): both "pure" Wear OS and devices that can run regular Android
apps (Huawei/HarmonyOS and similar).

## Features

- 🎵 Local file playback on Media3 / ExoPlayer
- 📁 Music access via SAF (folder picker), with a `READ_MEDIA_AUDIO` /
  `MediaStore` fallback for devices without a file manager
- 🎨 Jetpack Compose UI (Wear Compose Material3) with a "living" background driven
  by album-art colors
- 🧩 Tile and Complication for quick access from the watch face
- 🌍 Localized into 30+ languages
- 🌐 Track transfer over the local network (NanoHTTPD)

## Building

```bash
./gradlew :app:assembleDebug      # debug build
./gradlew :app:testDebugUnitTest  # unit tests
./gradlew build                   # full build with lint and tests
```

Requires JDK 17+ (for AGP 9 — JDK 21 with `jlink`). The release signing config is
read from `keystore.properties` in the project root; if it is missing, release is
built with the debug key.

## Tech stack

Kotlin · Jetpack Compose (Wear Compose Material3) · Media3/ExoPlayer · Room ·
Palette · NanoHTTPD · Guava

## License

Distributed under the **Apache License 2.0** © 2026 Polik Warsoky.
Full text and third-party attribution are in the [LICENSE](LICENSE) file.
