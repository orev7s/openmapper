<p align="center"><img src="docs/logo.png" width="128" alt="OpenMapper logo"></p>

<h1 align="center">OpenMapper</h1>

<p align="center">Play touchscreen Android games with a keyboard and mouse.</p>

> **Alpha / under maintenance.** OpenMapper is early alpha software and is not finished. Expect bugs and breaking changes. Alpha builds are for testing only; please report problems in the Issues tab.
>
> **This is a fork** of [aka-munan/keysync](https://github.com/aka-munan/keysync) (KeySync), used under the Apache-2.0 license. Full credit for the original app goes to its author.

## What it does

- Maps keyboard keys and mouse input onto on-screen touch controls
- Floating overlay editor: place, drag and resize key bindings over any game
- WASD joystick, mouse-look/shooting mode and per-key drag-to-aim
- Input injection through **Shizuku** or **root**
- Layout history: every saved version of an app layout is kept (last 50) with one-tap restore
- Import and export layouts as JSON files
- Dark green/black theme

## Install (alpha)

1. Download the latest APK from [Releases](https://github.com/orev7s/openmapper/releases).
2. Install it (allow installs from unknown sources).
3. Set up [Shizuku](https://shizuku.rikka.app/) or grant root, then choose the input method in Settings.
4. Grant the overlay permission and start the floating overlay.

Requires Android 10 (API 29) or newer. Alpha APKs are signed with a debug key, so you can't update over a build signed with a different key.

## Build

```
./gradlew assembleDebug
```

Release builds need `storeFile`, `storePassword`, `keyAlias` and `keyPassword` Gradle properties.

## Changes from KeySync

- Rebranded to OpenMapper with a new logo and theme
- Fixes for input state resets, resource leaks, overlay drag scaling and popup dismissal
- Release workflow fix so it skips unchanged versions

## License

Apache-2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE). Original work copyright its respective authors.
