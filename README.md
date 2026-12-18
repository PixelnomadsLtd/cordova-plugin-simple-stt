# cordova-plugin-simple-stt

Minimal, dependency-free native Speech-to-Text (STT) plugin for Cordova (Android & iOS) with live partial results.

## Features
- Uses Android's native `SpeechRecognizer` API (no external dialog activity, no focus-loss bugs)
- Supports real-time partial results (`isFinal: false`) and final results (`isFinal: true`)
- Customizable iOS permission strings via Cordova plugin variables
- Simple JavaScript API (`window.SimpleStt.start` / `window.SimpleStt.stop`)

## Installation

### Default installation
```bash
cordova plugin add [https://github.com/PixelnomadsLtd/cordova-plugin-simple-stt.git](https://github.com/PixelnomadsLtd/cordova-plugin-simple-stt.git)
