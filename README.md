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
cordova plugin add [https://github.com/DEIN-USER/cordova-plugin-simple-stt.git](https://github.com/DEIN-USER/cordova-plugin-simple-stt.git)
```

### With custom iOS usage descriptions
```bash
cordova plugin add [https://github.com/DEIN-USER/cordova-plugin-simple-stt.git](https://github.com/DEIN-USER/cordova-plugin-simple-stt.git) \
  --variable MICROPHONE_USAGE_DESCRIPTION="Used to capture audio for speech-to-text input." \
  --variable SPEECH_RECOGNITION_USAGE_DESCRIPTION="Used to convert your spoken input into text."
```

## Plugin Variables (iOS)

| Variable | Default |
|---|---|
| `MICROPHONE_USAGE_DESCRIPTION` | `Used to capture audio for speech-to-text input.` |
| `SPEECH_RECOGNITION_USAGE_DESCRIPTION` | `Used to convert your spoken input into text.` |

## Android Permission
Automatically adds `android.permission.RECORD_AUDIO` to `AndroidManifest.xml` and requests runtime permission on first use.

## Usage

```javascript
function startDictation(textareaId) {
    if (!window.SimpleStt) {
        console.warn('SimpleStt plugin not loaded');
        return;
    }

    const field = document.getElementById(textareaId);
    if (!field) return;

    const baseText = (field.value || '').trim();

    window.SimpleStt.start(
        {
            language: navigator.language || '', // '' = device default
            prompt: 'Speak now...'
        },
        function (res) {
            const text = (typeof res === 'string') ? res : (res.text || '');
            const isFinal = (typeof res === 'string') ? true : !!res.isFinal;

            const cleanText = text.trim();
            if (cleanText) {
                field.value = baseText ? (baseText + ' ' + cleanText) : cleanText;
                field.dispatchEvent(new Event('input', { bubbles: true }));
            }

            if (isFinal) {
                // Recognition finished
            }
        },
        function (err) {
            if (err === 'CANCELLED' || err === 'NO_MATCH') return;
            console.error('STT error:', err);
        }
    );
}
```

### Manual Stop
```javascript
window.SimpleStt.stop(
    function () {},
    function (err) { console.error(err); }
);
```

## Error Codes
- `CANCELLED` – User or system cancelled recognition
- `NO_MATCH` – No speech recognized / speech timeout
- `MIC_PERMISSION_DENIED` – Microphone permission was denied
- `STT_NOT_AVAILABLE` – Speech recognition is not available on this device

## Notes
On Android, the underlying system speech engine (`Google` / `Samsung`) may enforce a short silence timeout (~1.5s) after a spoken sentence regardless of intent timeout extras. For longer inputs, simply tap to trigger another session and append to the existing text.

## License
MIT
