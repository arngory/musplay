<div align="center">

<img src="images/logo.png" alt="musplay" width="120"/>

# musplay

**Локальный музыкальный плеер для умных часов**

[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

[English](README.md) · **Русский**

</div>

## О проекте

**musplay** — лёгкий плеер для воспроизведения музыки прямо с часов, без облака и
аккаунтов. Рассчитан на Android-часы (Min SDK 30 / Android 11+, target SDK 35) —
как на «чистый» Wear OS, так и на устройства, которые умеют запускать обычные
Android-приложения (Huawei/HarmonyOS и аналоги).

## Возможности

- 🎵 Воспроизведение локальных файлов на Media3 / ExoPlayer
- 📁 Доступ к музыке через SAF (выбор папки), с fallback на `READ_MEDIA_AUDIO` /
  `MediaStore` для устройств без файлового менеджера
- 🎨 UI на Jetpack Compose (Wear Compose Material3) с «живым» фоном по цветам обложки
- 🧩 Tile и Complication для быстрого доступа с циферблата
- 🌍 Локализация более чем на 30 языков
- 🌐 Передача треков по локальной сети (NanoHTTPD)

## Сборка

```bash
./gradlew :app:assembleDebug      # debug-сборка
./gradlew :app:testDebugUnitTest  # unit-тесты
./gradlew build                   # полная сборка с lint и тестами
```

Требуется JDK 17+ (для AGP 9 — JDK 21 с `jlink`). Релизная подпись читается из
`keystore.properties` в корне проекта; при его отсутствии release собирается с
debug-ключом.

## Технологии

Kotlin · Jetpack Compose (Wear Compose Material3) · Media3/ExoPlayer · Room ·
Palette · NanoHTTPD · Guava

## Лицензия

Проект распространяется по лицензии **Apache License 2.0** © 2026 Polik Warsoky.
Полный текст и перечень стороннего ПО — в файле [LICENSE](LICENSE).
