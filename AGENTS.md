# Repository Guidelines

## Project Structure & Module Organization

This is a single-module Android app. Kotlin and Compose code lives under `app/src/main/java/com/yimi/ledger/`, organized by feature (`ui`, `audio`, `asr`, `nlp`, `models`, `data`, `backup`, `widget`, and `tile`). Android resources and the GBNF grammar are in `app/src/main/res/` and `app/src/main/assets/`. JNI/CMake integration is in `app/src/main/cpp/`. JVM tests mirror production packages under `app/src/test/`. `scripts/` contains the pinned llama.cpp and optional model download helpers. Keep generated build output under `app/build/` and large model files out of Git.

## Build, Test, and Development Commands

Use JDK 17, Android SDK 35, NDK 27, and CMake 3.22.1.

```bash
./gradlew :app:testDebugUnitTest       # Run JVM, Robolectric, and Compose tests
./gradlew :app:assembleDebug           # Build the default slim debug APK
bash scripts/fetch_llama_cpp.sh        # Fetch pinned llama.cpp for native builds
./gradlew fetchBundledModels           # Optional: download model weights into assets
./gradlew :app:assembleDebug --stacktrace
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The default build does not download the roughly 1.8 GB model bundle.

## Coding Style & Naming Conventions

Follow existing Kotlin formatting with four-space indentation, trailing commas where supported, and descriptive PascalCase classes, camelCase functions/properties, and `UPPER_SNAKE_CASE` constants. Keep packages under `com.yimi.ledger`. Follow Android Compose and Room patterns already used in neighboring files. Native code uses C++17 and the existing CMake conventions. No separate formatter or linter is configured, so run the test and build tasks before submitting changes.

## Testing Guidelines

Tests use JUnit 4, Truth, Robolectric, coroutines-test, and Compose/Roborazzi helpers. Name test files `*Test.kt` and test behavior at parser, model lifecycle/download, database, backup, and notification boundaries. Run `./gradlew :app:testDebugUnitTest`; add regression coverage for changed behavior and keep screenshot resources under `app/src/test/resources/`.

## Commit & Pull Request Guidelines

Recent commits use concise imperative subjects, often with a release-style summary such as `Fix ...` or `Add ...`, followed by a short rationale when needed. Keep commits focused and use the same style. Pull requests should explain user-visible and native/build changes, list validation commands, link the relevant issue when one exists, and include screenshots for UI changes. Do not commit credentials, generated APKs, or model weights.

## Security & Configuration Tips

The app is designed to operate offline after model setup. Treat the development keystore and model files as sensitive build artifacts, and review any changes involving WebDAV, notification access, downloads, or network security configuration carefully.
