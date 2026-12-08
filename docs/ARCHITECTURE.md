# Capri mobile: how the code is organised

Everything lives in `app/src/main/java/app/capri/mobile/`. All files share one package (`app.capri.mobile`); the folders only group them by job, so nothing needs importing differently.

| Folder | What is in it |
|---|---|
| `service/` | The floating character (`CapriService` and its `Service*` extension files), the pill, widget, overlays, small moods and cares |
| `ui/` | The Capri app itself: `MainActivity` plus one file per tab (`MainBrain`, `MainVoice`, `MainHands`, `MainMore`), the style kit (`Ui`, `UiKit`, `Fx`, `HudBar`), the in-app chat (`ChatActivity`, `ChatStore`), first run, what's new, the guide, her room and look |
| `ai/` | The brains: `Brain` (providers, fallback), the on-phone model (`Local*`, `ModelDownload`), routing, specialists, tags, modes, mods, skills |
| `voice/` | Speaking and listening: system voice, Kokoro, Arabic voice, wake word, chimes |
| `chess/` | Rules, engines (own engine + Stockfish), reading the board from the screen, the pilot, coach, openings |
| `games/` | The game player (`GamePilot`, `PlayMemory`, `TextPlay`), screen reading for games, reflex rules, fast capture, the Games app |
| `phone/` | What she does on the phone: accessibility hands (`Access`, `Hands`), `Actions` (the `[[tag]]` commands), translation, reminders, lists, calculator, daily answers, music, browser, scam check |
| `core/` | Settings (`Prefs`), key storage, language (`L`), diagnostics, crash log, quiet-failure log (`Swallow`), updater |

## Rules the code follows
- **Pure logic goes in its own file** (no Android classes) and has a unit test in `app/src/test/`: `LocalTune`, `TextPlay`, `PlayMemory`, `HudBarMath`, `UiMath`, `FxMath`, `Daily`, `TransStore`…
- **`MainActivity.section(title)`** must keep its shape: settings search and jump-to-section read it.
- **No empty `catch`**: use `Swallow.note(e)` so Diagnostics can show what keeps failing quietly.
- **Safety**: no aiming or enemy targeting, nothing is ever bought, no passwords typed, no keys in the source.
- **Compile check without Gradle**: `KOTLINC=... ANDROID_JAR=... bash tools/scan.sh` prints only `scan done` when there are 0 errors.

## Why Kotlin
It is the language Android's own APIs, accessibility service, overlays and foreground services are written for. The heavy native parts already run as native code: Stockfish (C++ in `app/src/main/cpp/`) and the on-phone model engine (LiteRT-LM). A rewrite in another language would add a bridge to every Android call and gain no speed where the time is actually spent.

## Moving files with GitSync
GitSync uploads new files but never deletes old ones. When a file moves into a folder, `tools/clean_stale.sh` (run first by the build workflow) deletes the old top-level copy, so the build never sees a file twice. The repo can be tidied by hand later; the build does not depend on it.
