# Retro64 Studio — HubPlayer Edition

Retro64 Studio is an independent Android Nintendo 64 emulator project based on Mupen64Plus-AE, with an expanded game library, media studio and adaptive performance tools.

Official website: [HubPlayer](https://hubplayer.com.br/)

Upstream project and support: [Mupen64Plus-AE](https://github.com/mupen64plus-ae/mupen64plus-ae).

[<img src="https://f-droid.org/badge/get-it-on.png"
      alt="Get the upstream Mupen64Plus-AE on F-Droid"
      height="80">](https://f-droid.org/packages/org.mupen64plusae.v3.alpha/)

The F-Droid badge refers to the upstream application, not HubPlayer Edition.

## Features

- Responsive game gallery, light/dark themes, carousel, custom covers and banners.
- Local gameplay, customizable touch controls, Bluetooth remote controller and Wi-Fi netplay.
- Automatic checkpoints with SHA-256 integrity checks and resume support.
- Adaptive graphics tuning with performance and thermal safeguards.
- Mini Studio: local playlists, MP4 trimming, WAV audio extraction and trimming, image editing and sharing.
- Adaptive screen and internal audio capture, subject to Android and device codec support.
- Premium checkout through HubPlayer and Mercado Pago, with license recovery support pending migration validation.
- Private release staging, SQLite backup and rollback tooling.

These features are present in the candidate code; physical-device compatibility and production readiness are not yet certified. Commercial advertising remains disabled in the candidate.

## Nightly Builds

### Download the latest test builds from continuous integration:

| Name | Status | File |
|------|--------|------|
| Retro64 Studio — HubPlayer ARM64 Preview | [![Build Status][Build]][Actions] | [![Emulator][Download]][Actions] |

[Actions]: https://github.com/alemaodacapa/retro64-studio/actions/workflows/retro64-hardening-checks.yml?query=branch%3Ahubplayer-edition
[Build]: https://github.com/alemaodacapa/retro64-studio/actions/workflows/retro64-hardening-checks.yml/badge.svg?branch=hubplayer-edition
[Download]: https://img.shields.io/badge/Download-CI%20Artifacts-blue

Open a successful workflow run and download its artifact. Preview APKs use debug signing and are not production releases.

## Build Instructions

1. Download and install the prerequisites
   - [Android Studio](https://developer.android.com/studio/index.html)
   - JDK 21, Android SDK 36, Build Tools 36.0.0, CMake 3.22.1 and NDK 30.0.16248370 (matching CI).
   - Git, Python and awk; on Windows install the required Microsoft Visual C++ Redistributable.
2. Clone the repository and initialize the working copy
   - `git clone --recurse-submodules -b hubplayer-edition https://github.com/alemaodacapa/retro64-studio.git`
3. Open the project using Android Studio
4. Build and run the app from Android Studio
   - Select Build --> Make Project to build
   - Select Run --> Run app to run
   - Alternatively: `./gradlew :app:assembleDebug -Pretro64PreviewSuffix=.hardeningpreview -Pretro64PremiumHost=hubplayer.com.br`

## Application identity

| Edition | Android application ID |
|---------|------------------------|
| HubPlayer | `br.com.hubplayer.retro64studio` |
| HubPlayer CI preview | `br.com.hubplayer.retro64studio.hardeningpreview` |
| Legacy | `br.com.fitowaylabs.retro64studio` |

The new edition installs separately. Existing local saves, preferences and licenses do not automatically migrate. Keep the legacy installation until migration and recovery are verified.

## Documentation

- [Roadmap and acceptance tests](docs/RETRO64-ROADMAP.md)
- [HubPlayer migration](docs/HUBPLAYER-MIGRATION.md)
- [Premium integration](docs/RETRO64-PREMIUM.md)
- [User interface](docs/RETRO64-UI.md)

## Credits and licensing

Based on Mupen64Plus-AE and its upstream emulator components. Existing copyright notices and component licenses remain applicable. No commercial ROMs or proprietary game assets are included. Nintendo and other game brands belong to their respective owners; this project is not affiliated with them.
