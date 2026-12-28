# Building Elden Launcher

## Prerequisites

- Android Studio (Ladybug or newer) with SDK 35, NDK r27+
- JDK 17

## Build

```bash
git clone https://github.com/deadfrfrong-lang/elden-launcher
cd elden-launcher
gradle :app:assembleDebug      # quick dev build
gradle :app:assembleRelease    # release (signing via env vars EL_SIGN_STORE / EL_SIGN_ALIAS / EL_SIGN_PASS)
gradle :app:testDebugUnitTest  # JVM unit tests
```

This repository does not include the Gradle wrapper; use Android Studio or install Gradle 8.9+.

## Linking the game runtimes

See `app/src/main/cpp/RUNTIME_INTEGRATION.md` for how Banana Native / Daedalus `.so` files are produced and linked.
