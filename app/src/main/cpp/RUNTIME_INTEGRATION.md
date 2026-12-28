# Runtime integration

The gameplay runtimes are third-party upstream projects integrated at build time:

1. **Banana Native** (Switch 2 runtime) — clone from https://git.eden-emu.dev/Wick3dPhant0m/BananaNative and build its Android target per its own build docs, then link the produced `.so` files into `app/src/main/jniLibs/arm64-v8a/`.
2. **Daedalus** (PS4 runtime) — https://github.com/erickmendes22/Elden-Ring-Daedalus-Android — same procedure.
3. **MaliBridge** (optional Arm GPU Vulkan compatibility layer, GPL-3.0-or-later) — https://github.com/ASEbrahim/MaliBridge. If included, its GPL notice must be honored; see NOTICE.md.

`NativeBridge.kt` expects these symbols in `libelden_launcher_jni.so`:

```
Java_dev_elden_launcher_engine_NativeBridge_setGraphicsProfile
Java_dev_elden_launcher_engine_NativeBridge_setResolutionScale
Java_dev_elden_launcher_engine_NativeBridge_setAnisotropy
Java_dev_elden_launcher_engine_NativeBridge_configureFrameGeneration
Java_dev_elden_launcher_engine_NativeBridge_applyCpuTuning
Java_dev_elden_launcher_engine_NativeBridge_startRuntime
Java_dev_elden_launcher_engine_NativeBridge_stopRuntime
Java_dev_elden_launcher_engine_NativeBridge_pollFrameStats
```

The checked-in JNI implementations are logging stubs. A runtime integration must provide the runtime-specific launch and graphics hooks. `FrameGenerationEngine` only schedules pacing decisions; it does not interpolate image data. PS4 PKG parsing is limited to plaintext metadata and bounds validation: it does not decrypt retail package payloads or mount the PFS image.
