# Architecture & Extensibility

Plus Key is structured around a clean unidirectional pipeline so new gestures and actions can be added with minimal boilerplate.

```
ColorOS System Log (logcat -v uid -T 1)
        │
        ▼
  LogcatKeyParser          ← Verifies uid 1000, filters repeats, matches key pattern
        │
        ▼
  GestureStateMachine      ← Pure Kotlin coroutine state machine (Single / Double / Long)
        │
        ▼
  ConfigRepository         ← Maps GestureType -> KeyAction from SharedPreferences
        │
        ▼
  ActionExecutor           ← Executes action + optional haptic feedback
        │
        ▼
  ListenerState            ← Updates HomeScreen, notification, and Quick Settings tile
```

## Key Components

- `model/GestureType.kt`: Enum of supported gestures (`SINGLE_PRESS`, `DOUBLE_PRESS`, `LONG_PRESS`).
- `model/KeyAction.kt`: Sealed interface of supported actions (`None`, `GoogleAssistant`, `ToggleFlashlight`, `LaunchApp`).
- `data/ConfigRepository.kt`: Persists action mappings, timing thresholds, haptic feedback, and logcat regex pattern, exposed via `StateFlow<PlusKeyConfig>`.
- `engine/LogcatKeyParser.kt`: Pure Kotlin parser with UID validation (`1000` / `system`) and regex matching. Fully unit-tested without Android framework dependencies.
- `engine/GestureStateMachine.kt`: Pure Kotlin coroutine-based gesture detector supporting instant long-press firing, UP-only fallback via `eventTime - downTime`, duplicate event suppression across multiple ColorOS log tags, and zero-delay single press when double-press is disabled.
- `action/ActionExecutor.kt`: Dispatches actions (`ACTION_VOICE_COMMAND` / `ACTION_ASSIST`, `PackageManager.getLaunchIntentForPackage`, and `CameraManager.setTorchMode` with live `TorchCallback` tracking).
- `service/PlusKeyListenerService.kt`: `specialUse` foreground service managing the `logcat` reader lifecycle.
- `service/PlusKeyTileService.kt`: Quick Settings tile for one-tap pause/resume.
- `ui/`: Jetpack Compose Material 3 screens (`HomeScreen`, `ActionPickerSheet`, `SettingsScreen`).

## How to Add a New Action (Future Roadmap)

1. Add a new subtype to `KeyAction` in `app/src/main/java/com/pluskey/app/model/KeyAction.kt` with a unique `typeId`.
2. Handle serialization/deserialization in `ConfigRepository.loadAction` and `ConfigRepository.saveAction`.
3. Implement execution in `ActionExecutor.execute(...)`.
4. Add an option row in `ActionPickerSheet.kt` and an icon branch in `HomeScreen.kt`.

Examples of easy future additions:
- Media controls (Play/Pause, Next Track) via `AudioManager.dispatchMediaKeyEvent`
- Ringer mode toggle (Ring / Vibrate / Silent) via `AudioManager`
- Open custom URL / deep link / Intent URI
- Triple press gesture (`GestureType.TRIPLE_PRESS`)
