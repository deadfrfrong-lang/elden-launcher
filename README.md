# Elden Launcher

<p align="center"><img src="https://img.shields.io/badge/platform-Android%208%2B-green" alt="Android 8+"/></p>

**Elden Launcher** is an Android launcher prototype for managing performance and graphics options for your own game files. Its standalone build includes a Compose UI and tuning logic; game runtimes are not bundled.

The project is an independent implementation and is not affiliated with FromSoftware, Bandai Namco, Nintendo, or Sony.

> ⚠️ **The launcher ships no game files. You must provide your own copy of the game.**

---

## What this project includes

| Area | Included in this repository |
|---|---|
| UI | Jetpack Compose launcher screens and theme toggle |
| CPU compatibility | Sysfs-based CPU frequency grouping and affinity-mask planning; actual application depends on a linked runtime |
| Frame generation | Quality settings and adaptive pacing decisions; no interpolation backend is bundled |
| Graphics | Fidelity / Balanced / Performance / Battery profiles are forwarded through JNI stubs |
| Runtime | Integration instructions only; game runtimes and game data are not included |

**Performance note:** the JNI layer in this repository is a standalone stub: it logs tuning calls and does not launch a game, apply graphics settings, or generate frames. Real FPS gains require a compatible runtime and graphics backend to be integrated and tested on the target device. The launcher cannot guarantee a performance improvement across devices.

## Supported editions

| Edition | Status | Format |
|---|---|---|
| Nintendo Switch 2 (Tarnished Edition) | Not bundled; runtime integration required | `.nup` |
| PlayStation 4 | PKG metadata inspection only; encrypted retail payloads are not installable by this build | `.pkg` or extracted folder |

## Requirements

- Android 8.0+ (API 26+) · no Vulkan requirement for the launcher UI; an integrated game runtime may impose additional hardware requirements
- Storage/runtime requirements depend on the runtime you integrate

### PS4 package handling

The `.pkg` reader validates the big-endian package header and entry table, reports Elden Ring title IDs, and can read plaintext metadata entries such as `param.sfo`. A package is a container, not an extracted game directory: retail packages can contain encrypted entries and a PFS image that this launcher does not decrypt or mount. The current Android app does not install or launch PS4 packages; a separately integrated, legally usable runtime is required.

The layout follows the [PS4 PKG format notes](https://psdevwiki.com/ps4/PKG_files) and an [observed retail-package field map](https://github.com/LoreanXavier/pt-pc/blob/main/docs/formats/pkg.md); the latter is an example, not an Elden Ring dump.

## Build

```bash
git clone https://github.com/DeadScripter/elden-launcher
cd elden-launcher
gradle :app:assembleRelease
```

Use Android Studio or an installed Gradle 8.9+ (this repository does not include the Gradle wrapper). Output: `app/build/outputs/apk/release/app-release.apk` (unsigned unless signing env vars are set: `EL_SIGN_STORE`, `EL_SIGN_ALIAS`, `EL_SIGN_PASS`). This APK contains the launcher prototype only.

Debug build:

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

## Project layout

```
app/src/main/java/dev/elden/launcher/
├── MainActivity.kt          # Compose entry point
├── ui/                      # Compose launcher screens and theme
├── settings/                # FrameGeneration, GraphicsProfile, CpuTuning models
├── engine/                  # Frame pacing, DRS logic, CPU topology, JNI declarations
└── ps4/                     # Package and param.sfo parsing/install utilities
app/src/main/cpp/            # JNI stubs + integration notes for upstream runtimes
app/src/test/                # Unit tests for settings logic, governor, pacing
```

## Runtime integration (important)

The gameplay runtimes themselves are large upstream projects. This repository ships the launcher, its tuning/graphics engine layer, and JNI stubs, and integrates the runtimes per `app/src/main/cpp/RUNTIME_INTEGRATION.md`:

- **Banana Native** (Switch 2 runtime) — https://git.eden-emu.dev/Wick3dPhant0m/BananaNative
- **Daedalus** (PS4 runtime) — https://github.com/erickmendes22/Elden-Ring-Daedalus-Android
- **MaliBridge** (optional Arm GPU Vulkan layer, GPL-3.0) — https://github.com/ASEbrahim/MaliBridge

## License

MIT for this launcher code. Upstream runtimes keep their own licenses — see NOTICE above and each project.
