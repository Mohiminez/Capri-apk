<div align="center">

# Capri for Android — كابري للأندرويد

**A small animated companion that floats over your apps, talks to you, plays chess with you, and can use your phone for you.**
**رفيقة صغيرة متحركة تطفو فوق تطبيقاتك، تسولف معك، تلعب شطرنج، وتقدر تستخدم جوالك بدالك.**

![Android 8+](https://img.shields.io/badge/Android-8%2B-3ddc84) ![0.8.2++](https://img.shields.io/badge/version-0.8.2%2B%2B-ff5f58) ![Non-commercial](https://img.shields.io/badge/licence-non--commercial-5ef0f6)

[⬇️ Download / تحميل](../../releases/latest) · [Guide / الدليل](#how-the-app-is-arranged--كيف-التطبيق-مرتب) · [Changelog](CHANGELOG.md) · [Mods](docs/MODS.md) · [Comparison](docs/COMPARISON.md) · [Audit](docs/AUDIT.md)

</div>

> Unofficial Android port of [Capri for Windows](https://github.com/lachydotmcg/capri-desktop) by Lachy. Free and non-commercial. / نسخة أندرويد غير رسمية من كابري للويندوز، مجانية وغير تجارية.

## Contents / المحتويات

1. [What is it](#what-is-it--وش-هو)
1. [New in 0.8.2++](#new-in-082--الجديد)
2. [Install](#install--التثبيت)
3. [First setup](#first-setup--أول-إعداد)
4. [How the app is arranged](#how-the-app-is-arranged--كيف-التطبيق-مرتب)
5. [What she can do](#what-she-can-do--وش-تسوي)
6. [Things to say](#things-to-say--جمل-جرّبها)
7. [Chess](#chess--الشطرنج)
8. [Modes, room and looks](#modes-room-and-looks--الأوضاع-والغرفة-والأشكال)
9. [Voice](#voice--الصوت)
10. [Privacy and security](#privacy-and-security--الخصوصية-والأمان)
11. [Troubleshooting](#troubleshooting--حل-المشاكل)
12. [Build it yourself](#build-it-yourself--البناء)
13. [Project map](#project-map--خريطة-المشروع)
14. [Credits and licences](#credits-and-licences--الشكر-والتراخيص)
15. [FAQ](#faq--أسئلة-متكررة)

---

## What is it? / وش هو؟

**EN:** Capri is a pet that lives on your screen. She walks over other apps, chats in her own personality (English or Arabic), speaks out loud and, if you allow it, opens apps, taps, scrolls and types for you. You choose the brain: a free online one (Gemini, Groq, …) or a small model that runs fully offline on the phone.

**AR:** كابري شخصية صغيرة تعيش على شاشة جوالك. تتمشى فوق التطبيقات، تسولف بشخصيتها (عربي أو إنجليزي)، تتكلم بصوت، وإذا سمحت لها تفتح تطبيقات وتضغط وتسوي سكرول وتكتب بدالك. أنت تختار «العقل»: مجاني أونلاين (Gemini، Groq…) أو موديل صغير يشتغل بدون نت على الجوال.

## New in 0.8.2++ / الجديد

- **Mihon extensions / إضافات Mihon:** add your repository link, install and read; each extension runs locked away from your data, and a site that asks for a human check is opened in the browser for you to pass. / حط رابط المستودع ونزّل واقرا، وكل إضافة محبوسة بعيد عن بياناتك، وإذا الموقع طلب تحقق تعبره أنت بالمتصفح.
- **Reader and library like Mihon / قارئ ومكتبة مثل Mihon:** reading directions and webtoon scroll, zoom, updates, history, categories, downloads and backup. / اتجاهات القراءة وتمرير المانهوا والزوم والتحديثات والسجل والتصنيفات والتنزيلات والنسخ الاحتياطي.
- **Manga library / مكتبة المانجا:** add chapter files or follow series, translate in the background, read with covers and your place kept. Capri's own source repositories are data only: [format](docs/manga-sources.md). MangaDex content belongs to its scanlation groups.

- **Manga / manhwa translator / مترجم المانجا والمانهوا:** share pages or a CBZ/ZIP/PDF chapter, use her browser, or say *translate manga* (*ترجم المانجا*) for a floating button that follows you as you scroll in any app. The reader keeps a library of your last chapters and has *Next chapter*. **Offline:** *Offline setup* downloads a bubble finder ([ogkalu](https://huggingface.co/ogkalu/comic-text-and-bubble-detector), Apache-2.0), a Japanese manga reader ([manga-ocr](https://huggingface.co/yifever/manga-ocr), Apache-2.0) and language packs, and uses the phone model when there is one. Best with a brain that can see pictures; page pictures and text are then sent to it (turn *AI* off to stay on the phone).

> Written and unit tested, **not yet run on a phone**. / مكتوب ومفحوص باختبارات الوحدة، **وما انجرّب على جوال بعد**.

| English | العربي |
|---|---|
| A **new browser** that she answers inside | **متصفح جديد** وتجاوبك من داخله |
| Ask who or what something is: **picture and name** | اسألها منو أو شنو: **الصورة والاسم** |
| **Fuller, less boxed-in** answers, and she searches by herself | أجوبة **أكمل وأقل تقييد** وتبحث بنفسها |
| **Website, topic and stock alerts** | **تنبيهات** المواقع والمواضيع والأسهم |
| **Mini apps** (`.capri-app`); only add ones you trust | **التطبيقات المصغّرة**؛ ضيف بس اللي تثق بيها |
| Full **POINTS** page, **Brilliant** chess moves | صفحة **نقاط** كاملة ونقلات **Brilliant** |
| **Black, White, Grey** looks for the Mainframe | مظاهر **أسود وأبيض ورمادي** للماينفريم |
| Look at a character before wearing it | معاينة الشخصية قبل لبسها |

## New in 0.8.2 / الجديد

> Written and unit tested, **not yet run on a phone**. / مكتوب ومفحوص باختبارات الوحدة، **وما انجرّب على جوال بعد**.

| English | العربي |
|---|---|
| The **Mainframe**: the desktop's glass interface (the old tabs stay as *Legacy UI*) | واجهة **الماينفريم** الزجاجية مثل الكمبيوتر (والقديمة باقية) |
| Her **own voice**, and one for Johnny, both synthetic Kokoro blends | **صوتها الخاص** وصوت لجوني، خليط أصوات Kokoro الصناعية |
| **Points**, titles, a gold frame, and **quizzes** ("quiz me on space, 5 questions") | **نقاط** وألقاب وإطار ذهبي و**اختبارات** («اختبرني في الفضاء») |
| Reads **blocked screens** as text; optional **Shizuku** | تقرأ **الشاشات المحجوبة** كنص، و**شيزوكو** اختياري |
| Chess: saved game, clock, sounds, finer grades | الشطرنج: حفظ اللعبة وساعة وأصوات وتقييم أدق |
| **Lite mode**, error history, motion setting, interface sounds | **الوضع الخفيف** وسجل الأخطاء وإعداد الحركة وأصوات الواجهة |
| Johnny: High model, cinema lighting, size, idle gestures | جوني: دقة عالية وإضاءة سينمائية وحجم وحركات |

```mermaid
flowchart LR
  You[You / أنت] -->|text, voice| Capri
  Capri --> Brain{Brain / العقل}
  Brain --> Online[Online provider]
  Brain --> Phone[Model on the phone]
  Capri -->|Accessibility| Screen[Your screen]
  Capri -. optional .-> Shizuku
```

## Install / التثبيت

1. Open **[Releases](../../releases/latest)** and download `Capri-x.y.z-arm64.apk` (nearly every phone; if it will not install, use `-arm32`). / نزّل ملف الـAPK من صفحة Releases.
2. Install it (allow "install unknown apps" if asked). / ثبّته (واسمح بتثبيت التطبيقات المجهولة إذا طلب).
3. Open Capri and follow the numbered steps. / افتح كابري واتبع الخطوات.

Updates install over the old version and keep your settings. / التحديثات تتثبت فوق القديم وإعداداتك تبقى.

## First setup / أول إعداد

| Step | English | العربي |
|---|---|---|
| 1 | HOME tab: allow **floating over apps** | تبويب الرئيسية: اسمح بـ**الظهور فوق التطبيقات** |
| 2 | BRAIN tab: pick a brain, paste its key, press **CHECK**. Leave *Model* empty | تبويب العقل: اختار عقل والصق المفتاح واضغط **فحص**، واترك الموديل فاضي |
| 3 | *(optional)* Microphone, to talk to her | *(اختياري)* المايك عشان تحچي وياها |
| 4 | *(optional)* **Accessibility**, so she can see and use the screen. Android 13+: App info → ⋮ → *Allow restricted settings* first | *(اختياري)* **صلاحية الوصول**. أندرويد 13+: معلومات التطبيق ← ⋮ ← *السماح بالإعدادات المقيّدة* أول |
| 5 | Press **WAKE HER UP** | اضغط **صحّيها** |

The green and red marks in the SETUP section tell you what is still missing. Offline: download a model in the app and choose **On this phone**. / علامات الصح والغلط بقسم التجهيز تبين شنو ناقص. بدون نت: نزّل موديل واختار **On this phone**.

## How the app is arranged / كيف التطبيق مرتب

The **Mainframe** has four tabs. A magnifier searches every setting, and the ◈ pill opens your points. The same guide is inside the app.
**الماينفريم** فيه أربعة تبويبات، وعدسة تبحث بكل الإعدادات، وعلامة ◈ تفتح النقاط.

| Tab | What is in it | شنو بيه |
|---|---|---|
| **HOME** | Her ID card (title, bond, brain, voice, motion, wake/stop), the tool tiles, the old home cards | بطاقتها وأزرار الأدوات والصحيان |
| **CALLS** | Voice engines, microphone, wake word, conversation | الصوت والمايك وكلمة النداء |
| **MODS** | Characters (Capri, Johnny, imported) and mods | الشخصيات والمودات |
| **SETTINGS** | Brain, Her, Play, Hands, More, each a page of sections; Simple or Advanced | العقل، هي، اللعب، اليدين، المزيد (مبسّطة أو متقدمة) |

Prefer the old six tabs? SETTINGS → **Legacy UI**. / تبي القديمة؟ فعّل **الواجهة القديمة**.

## Characters and points / الشخصيات والنقاط

- **Capri** and **Johnny**: each keeps its own chat, notes and voice. Johnny also has a 3D body. **Auto** detail uses High on a strong phone for the full-screen stage; on Auto the floating body stays at Medium; choosing High applies to it too. High's sitting and wide-strum poses are carried over from Medium (`tools/transfer_poses.mjs`).
- **Points:** daily missions (time on screen, chats, taps, chess games and wins) and one-time prizes. Titles CHOOM → NETRUNNER (100) → EDGERUNNER (500) → LEGEND (1500). The gold ID frame costs 150 and does not lower your title.
- **Quizzes:** "quiz me on X, 7 questions" / «اختبرني في التاريخ». Answer by letter, number or words; "stop" ends it. The questions come from your brain, so they can be wrong.

## What she can do / وش تسوي

| Area | Details |
|---|---|
| **Talk and move** | Real animations from the desktop version, speech bubble, voice, dance, sleep, perch on the screen edge, throw her around |
| **Hands** | Open apps, tap by label, scroll, back/home, type, press Send. Works without AI for simple commands |
| **Screen** | Watch for something and alert you; circle a button; **scroll for me** (comments on what she really sees; only when you ask) |
| **Chess** | Play her, hints, explain, PGN/FEN, play for you or coach you in other chess apps. Stockfish 16 (NNUE; Stockfish 11 as fallback on 32-bit phones) built in |
| **Modes** | Normal, Quiet, Game, Study, Battery saver, Companion, Party |
| **Her room** | Real time-of-day window; decor grows with the bond; pet, snack, play |
| **Specialists** | Coder, writer, translator, maths, tutor, planner: the right working style per question |
| **Everyday, no AI** | Time, date (Hijri), battery, flashlight, volume, timers, alarms, reminders that ring |
| **Games** | Connect four, tic-tac-toe, rock-paper-scissors |
| **Library and commands** | Add .txt/.md files (stored encrypted); write your own `phrase => answer [[tags]]` commands |
| **Share to her** | Share a picture, PDF or text to *Ask Capri*; select text anywhere → *Ask Capri* |
| **Around the phone** | Home-screen widget, quick-settings tile, plugin API for Tasker/MacroDroid (off by default) |

## Things to say / جمل جرّبها

| English | العربي |
|---|---|
| "open WhatsApp and type hi" · "scroll down" · "go back" | «افتح واتساب واكتب هلا» · «سكرول لتحت» · «ارجع» |
| "remind me in 10 minutes to drink water" · "timer 5 minutes" | «ذكرني بعد 10 دقايق أشرب مي» · «مؤقت 5 دقايق» |
| "tell me when the download finishes" · "circle the send button" | «كوليلي لما ينتهي التحميل» · «دوري على زر الإرسال» |
| "let's play chess" · "play chess for me" · "coach me" · "learn my pieces" | «نلعب شطرنج» · «العب عني شطرنج» · «دربني» · «تعلمي قطعي» |
| "study mode" · "game mode" · "party mode" | «وضع الدراسة» · «وضع اللعب» · «وضع الحفلة» |
| "her room" · "help" · "security center" | «غرفتك» · «مساعدة» · «مركز الأمان» |
| "scroll for me" · "stop watching" | «سكرولي الفيديوهات» · «وقفي المراقبة» |
| "remember that my sister's birthday is in May" | «تذكري إن عيد ميلاد اختي بمايو» |

## Chess / الشطرنج

- **In Capri:** full rules (castling, en passant, promotion, check, mate, stalemate, threefold repetition, fifty moves, insufficient material), undo/redo, play either colour, hints, **EXPLAIN** (why this move), load a game from **PGN** or **FEN**. Verified against the standard perft counts.
- **Strength:** the real **Stockfish 16 with NNUE** (C++, built by the NDK, 64-bit phones; **Stockfish 11** on 32-bit ones) at levels 3 and 4; if it cannot load, Capri's own search (PVS, null-move, LMR, quiescence, tapered evaluation, opening book) plays instead. Levels 1 and 2 are deliberately easy.
- **In other chess apps (chess.com, Lichess…):** *"play chess for me"* — she reads the board from the screenshot and taps or drags the pieces; or *"coach me"* — she draws a glowing arrow only. First time on a new board theme: open a **new** game and say *"learn my pieces"*; afterwards she reads any game of that theme herself, offline. If she is not sure of a piece she refuses instead of guessing.
- **Also:** the game in progress survives closing the app; clocks (3, 5, 10, 15+10, 30 minutes); move sounds; review grades up to *missed win*.
- **Fair play:** use play-for-me for practice, bots and games where help is allowed, not rated games against people.

## Modes, room and looks / الأوضاع والغرفة والأشكال

- **Modes** (HOME → MODE, her menu, or by voice): *Normal, Quiet* (types only), *Game* (stays out of the way, light on battery), *Study* (silent; reminds you to drink and stretch), *Battery saver*, *Companion* (wake word and conversation mode, checks on you), *Party* (max energy). A mode changes only its own switches.
- **Her room** (HOME → HER ROOM): the window shows the real time of day; a rug, plant, lamp and shelf, then string lights and a poster appear as your bond grows. Pet her, give her a snack (every 45 minutes), play, dance, sit, let her sleep.
- **Looks and mods:** BEHAVIOR → MODS has a gallery of mod cards and imports your own `.json` mods or a `.capri` look from the desktop editor. Data only, never code. See [docs/MODS.md](docs/MODS.md).

## Voice / الصوت

- **Her own voice** is the default with Kokoro: 0.45 heart + 0.35 bella + 0.20 nicole. Johnny: 0.5 onyx + 0.3 michael + 0.2 george. The recipes come from capri-desktop (Copyright 2026 Lachy, PolyForm Noncommercial). These are synthetic voices; no real person's voice is cloned.
- **Phone voice** works at once. **Kokoro** (about 150 MB, once) is the desktop voice, offline, English. The **Arabic voice** (about 40 MB, once) works offline for Arabic. **Cloud voices**: Gemini, ElevenLabs, OpenAI-style, Fish Audio.
- **ONE VOICE** (VOICE tab): every language — Arabic, English, … — in the same cloud voice (Gemini, ElevenLabs, OpenAI or Fish Audio). With an ElevenLabs *cloned* voice she sounds like the same person in every language. The desktop CapriCore does this with a local Chatterbox model on a PC GPU; on a phone the cloud voices are the way. Offline voices cannot do it: Kokoro has no Arabic.
- **Hands-free:** wake word (*"Capri…"* / *«كابري»*) and conversation mode keep listening after she answers.

See [docs/PARITY.md](docs/PARITY.md) for the comparison with capri-desktop and CapriCore. / المقارنة مع المشروعين الأصليين.

## Privacy and security / الخصوصية والأمان

- **Security Center** (HOME → SECURITY) shows everything below in one place, with a fix button for each.
- **Blocked screens:** when an app forbids screenshots she reads the text it exposes to Accessibility. With **Shizuku** (optional, you start and allow it) she can also take the screenshot and tap. Password boxes are still never read.
- **Privacy shield:** card numbers, emails, phone numbers and codes are hidden from screen text before it goes to an online model.
- **Encrypted:** API keys and her library use the Android Keystore.
- **Four safety levels** (Lockdown, Guarded, Trusted, Ask always). Risky taps (pay, delete, send) are refused unless you asked. Password boxes are never read or typed into.
- **Action log** (MORE → WHAT SHE DID): never stores typed text, URL paths, emails, phone or card numbers.
- **Plain http** only to this phone or a private network; public addresses need https.
- **Signing key:** the repo ships a public test key; the Security Center warns when your build uses it. See [Signing](#signing--التوقيع).

## Troubleshooting / حل المشاكل

| Problem | Fix |
|---|---|
| "No such app" / she cannot open apps | Settings → Apps → Capri → Permissions → *Installed apps* → Allow (Xiaomi, POCO, Oppo, some Samsung) |
| Accessibility is greyed out or turns itself off | App info → ⋮ → *Allow restricted settings*, then turn it on again |
| She stops after a while | Let Capri ignore battery optimisation (HOME checklist) |
| No voice | VOICE tab: try another engine, press TEST VOICE |
| No answer | BRAIN tab → CHECK shows why (wrong key, no internet…) |
| "Play chess for me" does nothing | Say it on the chess app's screen with a game open; Accessibility must be on. On a new theme say "learn my pieces" in a new game first |
| Scrolling videos does nothing | Needs an online brain that can see pictures, and Accessibility on |
| 3D Johnny does not show | SETTINGS → More → Something wrong shows the WebView version; it needs 80 or newer |
| Phone gets slow or hot | SETTINGS → More → **Lite mode** → preset LITE → APPLY |
| A crash | MORE → **Something wrong?** → *Copy last error*, then open an Issue. Nothing is sent automatically |

## Build it yourself / البناء

Every push to `main` runs **GitHub Actions**: unit tests (a failing test stops the release), then a signed release APK published to **Releases** as `v0.5.<build number>`.

```bash
gradle testDebugUnitTest      # JDK 17 + Android SDK
gradle assembleRelease        # also builds Stockfish with the NDK
gradle assembleRelease -PwithStockfish=false   # without the native engine
```

In *Settings → Actions → General → Workflow permissions* choose **Read and write** if the release step is refused. The NDK and CMake are installed by Gradle on first use.

**Desktop test of Stockfish:** compile `app/src/main/cpp/**/*.cpp` into a shared library and run `StockfishNativeTest` with `-Dcapri.sf=/path/libstockfish.so`. Without that property the test is skipped.

### Signing / التوقيع

The repo contains a **public** test key (`capri.keystore`) so every build installs over the last one. Anyone can read its password, so for real use make your own:

```bash
keytool -genkeypair -v -keystore my.keystore -alias capri -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 my.keystore   # copy the output
```

GitHub → *Settings → Secrets and variables → Actions* → add `CAPRI_KEYSTORE_B64`, `CAPRI_KEYSTORE_PASSWORD`, `CAPRI_KEY_ALIAS`. Android will not install an update signed with a different key over the old app: uninstall once.

## Project map / خريطة المشروع

<!-- AUTO:facts -->
- Latest build: **0.8.2++** (see [Releases](../../releases/latest) and the [Changelog](CHANGELOG.md))
- Animation clips: **30**; unit tests: **817**
- Game skill packs: Fortnite (survival play) (Fortnite, Fortnite Battle Royale, فورت نايت), 2048 and number slides (2048, 2048 Puzzle, Threes, 1024), Idle and clicker games (Cookie Clicker, AdVenture Capitalist, Idle Miner Tycoon, Egg Inc, Tap Titans, Hay Day, Idle Heroes), Match-3 puzzles (Candy Crush, Candy Crush Saga, Gardenscapes, Homescapes, Bejeweled, Toon Blast, Royal Match, Toy Blast), Fighting, shooting and action games (Fortnite, PUBG Mobile, Call of Duty Mobile, Free Fire, Brawl Stars, Mobile Legends, Genshin Impact, Minecraft, Roblox, Among Us, Stumble Guys), Endless runners (Subway Surfers, Temple Run, Minion Rush, Sonic Dash, Crossy Road, Alto's Adventure, Jetpack Joyride, Geometry Dash), Tower defense (Bloons TD 6, BTD6, Kingdom Rush, Plants vs Zombies, Plants vs Zombies 2, Clash Royale, Bloons Tower Defense, Clash of Clans)
- Music apps she can play in: Spotify, Anghami, Deezer, YouTube Music, Apple Music, SoundCloud, YouTube
<!-- /AUTO:facts -->

| Path (`app/src/main/java/app/capri/mobile/<folder>/`, folders explained in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)) | Role |
|---|---|
| `CapriService.kt` | The floating character: movement, perch, speech, listening, actions |
| `SpriteView.kt` | Sprite sheets, emotes, dancing, glow |
| `MainActivity.kt`, `Ui.kt` | Settings app: tabs, sections, search |
| `Brain.kt`, `Router.kt`, `Specialists.kt`, `Knowledge.kt` | Providers, auto-pick, specialist briefs, her library |
| `Actions.kt` | `[[tag]]` actions and the no-AI quick commands |
| `Access.kt`, `Hands.kt` | Accessibility: tap, swipe, scroll, screenshots |
| `Voice.kt`, `Listen.kt`, `Kokoro*.kt` | Speech output and input |
| `Chess*.kt`, `FastBoard.kt`, `Stockfish.kt`, `BoardVision.kt`, `PieceBook.kt` | Rules, engines, screen reading, the pilot |
| `Modes.kt`, `Room.kt`, `Guide.kt`, `Screens.kt` | Modes, her room, the in-app guide, Security Center |
| `Shield.kt`, `Secure.kt`, `ActionLog.kt` | Privacy shield, key storage, action log |
| `app/src/main/cpp/` | Stockfish 16 + Stockfish 11 and their JNI bridges (Stockfish 16's 40 MB network is **not** in the APK: it is downloaded once on first use, and Stockfish 11 plays until then) |
| `app/src/test/` | Unit tests (rules, perft, vision, pilot, modes, guide…) |
| `tools/prepare_assets.py` | Regenerates sprite sheets and persona text from the desktop repo |
| `tools/update_readme.py` | Rewrites the generated blocks of this README on every push (nobody edits those by hand) |

<!-- AUTO:files -->
Other source files (generated):

| File | What it starts with |
|---|---|
| `Agent.kt` | Does a multi-step job on the phone: look at the screen, pick one action, do it, repeat. Tapping Capri stops... |
| `Along.kt` | - |
| `ApiErrors.kt` | What to do with a failed model call, and how to say it: busy servers (503 "high demand") are waited out and... |
| `ArabicDialect.kt` | - |
| `ArabicTts.kt` | An Arabic voice that runs on the phone with no key and no internet once downloaded: Meta's MMS-TTS Arabic (... |
| `ArrowStyle.kt` | - |
| `Asides.kt` | - |
| `Attach.kt` | - |
| `BoardOverlay.kt` | A see-through layer over the other app's board: a neon arrow for the best move and, if wanted, an outline a... |
| `BrainRace.kt` | - |
| `BrainStatus.kt` | - |
| `BrowserActivity.kt` | - |
| `BrowserKit.kt` | - |
| `BubbleText.kt` | Text rules of the speech bubble, moved out of CapriService so they can be unit tested. |
| `Calc.kt` | - |
| `Care.kt` | - |
| `ChairEmote.kt` | Her secret chair emote from the desktop (drawings by Qewiw): she sweeps into a chair, turns to you, and fad... |
| `Chaos.kt` | A harmless fake glitch over the whole screen for a moment: scanlines, colour bars and a "hacked" note. It n... |
| `CharacterSetup.kt` | - |
| `Characters.kt` | - |
| `ChatActivity.kt` | - |
| `ChatSearch.kt` | - |
| `ChatStore.kt` | - |
| `ChimePlayer.kt` | - |
| `Chimes.kt` | - |
| `CinemaIntro.kt` | Which start-up intro to play. Pure and unit tested. The two cinematic ones ("peek" and "close") are the ful... |
| `Cleaner.kt` | - |
| `ClipRecorder.kt` | "Clip my games", from the desktop: she keeps recording the last half minute of your screen, and "clip that"... |
| `Coach.kt` | - |
| `CodeProject.kt` | - |
| `CodeSaf.kt` | - |
| `ContextWindow.kt` | - |
| `CrashLog.kt` | - |
| `Crisis.kt` | - |
| `CtxMeter.kt` | - |
| `CustomLook.kt` | A ".capri" look: a zip made by the desktop app's look editor, with one PNG sheet per animation (sprites/idl... |
| `Daily.kt` | - |
| `Dash.kt` | - |
| `Diag.kt` | A setup report you can paste to someone when something doesn't work. Never includes keys, tokens, notes or... |
| `DialogueStyle.kt` | - |
| `DiscordCtl.kt` | - |
| `DocText.kt` | Plain text out of the files you give her: text, markdown, csv, json, .html pages and Word (.docx) documents. |
| `Dsp.kt` | Small audio helpers. pitchShift raises (or lowers) the voice WITHOUT changing how fast it talks. |
| `Ears.kt` | Her own ears: records until you stop talking, then sends the clip to a Whisper-style server (Groq, OpenAI o... |
| `ErrorHistory.kt` | - |
| `Exo.kt` | - |
| `ExtBroker.kt` | Capri's side of the sandbox's only way out. Whatever the extension asks for is treated as hostile: public w... |
| `ExtClient.kt` | Capri's handle on the sandbox. One request at a time; it blocks, so call from a worker thread, never from t... |
| `ExtHost.kt` | What runs inside the sandbox: sets up what extensions expect to find, and answers the questions Capri asks... |
| `ExtIndex.kt` | Mihon's extension stores, in the forms they come in: the old repo.json + index.min.json, and the newer stor... |
| `ExtPack.kt` | Android's signature check reads an APK through its table of contents. What is handed to the sandbox is rebu... |
| `ExtRelay.kt` | - |
| `ExtSandboxService.kt` | - |
| `ExtSeries.kt` | What the library asks an installed extension: a series with its chapters, a chapter's pages, a picture. "ex... |
| `ExtStore.kt` | Stores and installed extensions on disk. Extensions are not installed into Android: the APK file is kept in... |
| `ExtTrouble.kt` | What a failure inside a source means, in words a reader can act on. Pure. |
| `ExtWire.kt` | One message across the sandbox wall, in either direction: a JSON header and raw bytes. Pure, unit tested. |
| `Extras.kt` | "Ask Capri" in the text-selection menu and in the Share sheet: select anything, anywhere, and she explains... |
| `Faith.kt` | Capri is for everyone, so the Islamic features (prayer times, qibla, Hijri date, prayer reminders) are an o... |
| `FastCapture.kt` | Fast eyes for games. Accessibility screenshots are limited to about one a second; a screen-capture stream g... |
| `Favourites.kt` | - |
| `Filters.kt` | A source's search filters (genres, order, status...) as plain data: written inside the sandbox, chosen on C... |
| `FirstRunActivity.kt` | - |
| `FreshContext.kt` | - |
| `Fx.kt` | - |
| `FxMath.kt` | - |
| `Gifs.kt` | - |
| `GlassKit.kt` | The Glass Mainframe of capri-desktop 1.0.4: its colours and shapes, laid out for a phone. One unit = the sc... |
| `GlitchMath.kt` | - |
| `HudBar.kt` | - |
| `Husk.kt` | "Husk mode" from the desktop: she becomes the body of Claude Code while it works. A coding agent (Claude Co... |
| `Icons.kt` | Capri's own line icons on a 24 x 24 grid. Text symbols were used before, and each phone drew them different... |
| `Info.kt` | Plain answers about the phone that need no AI and no internet. |
| `Initiative.kt` | - |
| `InkView.kt` | Draws her pink ink over the whole screen (touches pass through; the window is not touchable). Shapes are on... |
| `L.kt` | Tiny two-language helper: t("English", "العربية"). |
| `Lens.kt` | - |
| `LensView.kt` | - |
| `Limits.kt` | - |
| `Lists.kt` | - |
| `LiteChoices.kt` | - |
| `Local.kt` | - |
| `LocalStream.kt` | - |
| `LocalTune.kt` | - |
| `Lookup.kt` | - |
| `MainAlerts.kt` | WEBSITE ALERTS: the list, and the form for a new page, topic or stock watch. |
| `MainBrain.kt` | The BRAIN, OFFLINE and GAMES tabs |
| `MainHands.kt` | The HANDS tab |
| `MainInterface.kt` | The two interfaces: the choice between them (asked once after an update, and any time later), and the tool... |
| `MainLite.kt` | Lite mode, the error history and the "keep this text size?" question. |
| `MainMiniApps.kt` | MINI APPS: add a .capri-app file, read what it can do, turn it on, open it. |
| `MainMore.kt` | The MORE and BEHAVIOR tabs |
| `MainPoints.kt` | The POINTS page: the balance and title, then today's missions, the one-time prizes and what points buy. |
| `MainVoice.kt` | The VOICE tab |
| `Manga.kt` | - |
| `MangaActivity.kt` | - |
| `MangaBook.kt` | - |
| `MangaCache.kt` | Translated pages are kept, so opening a chapter again is instant and costs her brain nothing. |
| `MangaEngine.kt` | - |
| `MangaModels.kt` | Runs the offline comic models. Every failure gives null, and the translator falls back to the built-in reader. |
| `MangaNews.kt` | Looks for new chapters of the series you follow while the app is closed, and says so. Off until you switch... |
| `MangaOverlay.kt` | - |
| `MangaPack.kt` | The offline comic models: fetched once from Hugging Face, kept on the phone, used with no internet afterwards. |
| `MangaSource.kt` | - |
| `MangaText.kt` | The word side of the offline manga translator: getting comic lettering into a shape a translator understand... |
| `MangaVision.kt` | The arithmetic around the two offline comic models (bubble detector, Japanese manga reader). Pure, unit tes... |
| `MangaWorkService.kt` | - |
| `Memory.kt` | Her notes about you, as a list you can search, pin, edit and delete. The file format is the old one (one "-... |
| `MemoryPrefs.kt` | - |
| `MfTools.kt` | The TOOLS grid of the Mainframe: what exists on a phone, where each tile goes, and how the grid is filtered... |
| `MiniAppActivity.kt` | - |
| `MiniApps.kt` | - |
| `MiniPlayer.kt` | The desktop's cyberpunk mini player: title, artist, progress and controls, shown while music plays. |
| `ModDirectory.kt` | - |
| `ModIds.kt` | Two mods that carry the same internal id used to overwrite each other, or both showed as "on" together, or... |
| `ModJson.kt` | - |
| `Mods.kt` | A mod is a small .json file of look-and-feel settings: colours, a few extra personality lines, a nickname,... |
| `MusicApps.kt` | "play Blinding Lights on Spotify", "شغل لي اغنية على انغامي": the song AND the app it should play in. |
| `NetDns.kt` | Finding a site's address. The phone's own lookup comes first. Some networks refuse to answer for manga site... |
| `NetGate.kt` | The gatekeeper for addresses that come from outside (source repositories, site pages): only the public web.... |
| `OfflineTranslate.kt` | - |
| `Onboarding.kt` | - |
| `Openings.kt` | - |
| `Overlays.kt` | "Circle the send button": a glowing frame that pulses around something on the screen for a few seconds. It... |
| `PageArt.kt` | The long scroll's pictures. A manhwa page can be tens of thousands of pixels tall: shrinking it to fit in o... |
| `PageFiles.kt` | Turns what you hand her (pictures, a CBZ/ZIP, a PDF) into numbered page files in a folder. |
| `PhoneHealth.kt` | "Why is my phone slow?": a plain verdict from numbers the phone already has. Pure (no Android), unit tested... |
| `PictureActivity.kt` | - |
| `PlayCard.kt` | - |
| `PlayMemory.kt` | - |
| `Prayer.kt` | - |
| `Prefs.kt` | - |
| `PrivateBox.kt` | - |
| `ProviderHealth.kt` | Remembers which brains failed lately, so one busy or broken provider doesn't cost every message a long wait... |
| `Quiz.kt` | - |
| `ReaderActivity.kt` | - |
| `ReaderKit.kt` | The reader's decisions, without Android: what a tap does, how a page sits on the screen, how far it can be... |
| `Recolor.kt` | "Her colors": remaps her hair, accents, eyes, edges and body to colours you pick. Ported from the desktop's... |
| `Reflex.kt` | The fast half of her game playing. A model is too slow to steer a game (seconds per look), so, like the new... |
| `RemindTime.kt` | - |
| `Reminders.kt` | - |
| `RepeatAsk.kt` | - |
| `ReplyCache.kt` | - |
| `Review.kt` | - |
| `Roam.kt` | Desktop-style roaming schedule (CapriCore 1.3: "time between moves", 30 s to 30 min, pauses vary by up to 2... |
| `SafeMode.kt` | - |
| `ScamCheck.kt` | A local scam / phishing check for text you share to Capri or paste ("هل هذي رسالة نصب؟", "is this a scam?"). |
| `ServiceChess.kt` | The chess self-check |
| `ServiceEars.kt` | Listening and the wake word |
| `ServiceTranslate.kt` | Translate the screen once, and the lens pass |
| `ServiceUi.kt` | The chat panel, the bubble and the setup |
| `Shard.kt` | Her shard (from capri-desktop): Capri as one .capri-shard file, to carry her to another device or keep a copy. |
| `Shelf.kt` | The manga library: series, their chapters, where you stopped. Pure (no Android), unit tested. |
| `ShelfActivity.kt` | - |
| `ShelfStore.kt` | The library on disk and on the network. Everything here blocks: call from a worker thread. |
| `SitePass.kt` | "Are you human?" pages (Cloudflare and the like). Capri never answers them: the person does, in a browser s... |
| `SizeTrial.kt` | - |
| `Skills.kt` | Custom commands you write yourself, one per line:   phrase => what she does or says |
| `SkinStack.kt` | Stacking skins, the rules (pure, unit tested). A ".capri-skin" from capri-desktop is a zip with skin.json a... |
| `Skins.kt` | Stacking ".capri-skin" files from capri-desktop. Data only: skin.json and PNG strips are read, nothing else... |
| `SpeechLang.kt` | - |
| `Spend.kt` | - |
| `Sse.kt` | Server-sent events of an OpenAI-compatible chat stream ("data: {...}" lines). Pure parsing, unit tested. |
| `Stage3D.kt` | - |
| `StopwatchTalk.kt` | - |
| `SubtitleBar.kt` | - |
| `Swallow.kt` | - |
| `Tags.kt` | The actions inside a reply: [[name:argument]]. Models are sloppy, so this reads what they really write: spa... |
| `Tendrils.kt` | - |
| `TextPlay.kt` | - |
| `TextTargets.kt` | What to do with the words a game's screen shows. The game surface has no accessibility buttons, so a model... |
| `TextTools.kt` | - |
| `ThemeMath.kt` | - |
| `ToolCalls.kt` | Native tool calls (experimental, off by default): instead of asking the model to write [[open:spotify]] ins... |
| `Tools.kt` | Things she can look up or do without a brain: free public APIs (no keys) and small phone controls. |
| `TransMemory.kt` | - |
| `Translate.kt` | - |
| `TranslateExtras.kt` | - |
| `UiKit.kt` | - |
| `UiMath.kt` | - |
| `UiSound.kt` | - |
| `UiTranslate.kt` | - |
| `Undo.kt` | - |
| `UpdateNotice.kt` | Tells the person, without being asked, that a newer build is out, with its download link: a window when the... |
| `Updater.kt` | Asks GitHub whether a newer release exists. Only reads public data; nothing about you is sent. |
| `Util.kt` | coerceIn() throws when the range is empty (a tiny screen, a view that isn't measured yet). These two never... |
| `VerifyActivity.kt` | The site's "are you human?" page, shown to the person, who answers it. Capri only watches for the proof the... |
| `VoiceBlend.kt` | - |
| `VoiceFollowUp.kt` | - |
| `VoiceFx.kt` | - |
| `VoiceGain.kt` | Her voice volume goes from 20 to 200 percent (CapriCore 1.2.2 added a boost up to 200%). Up to 100 it is th... |
| `VoicePreset.kt` | - |
| `WakeOnLan.kt` | Wake-on-LAN: "wake my PC" sends the magic packet (6 x FF, then the MAC 16 times) to the whole network, so a... |
| `WatchRunner.kt` | Runs the website, topic and stock alerts (core/WebWatch.kt): while she is awake, one due watch per minute. |
| `WebTools.kt` | - |
| `WebWatch.kt` | - |
| `WhatsNew.kt` | - |
| `Workflow.kt` | - |
| `WriteActivity.kt` | - |
| `Zips.kt` | - |
| `ZoomList.kt` | The long scroll, with zoom: pinch or double-tap to come closer, drag sideways to look around, and keep scro... |
| `ZoomView.kt` | - |
<!-- /AUTO:files -->

## Credits and licences / الشكر والتراخيص

Based on **Capri** by Lachy — <https://github.com/lachydotmcg/capri-desktop>; art and animation by Capri's artist. The ONE VOICE idea comes from [CapriCore](https://github.com/CapriChooms/CapriCore). Capri is licensed **PolyForm Noncommercial 1.0.0** (`LICENSE.md`): do not sell it or use it in a paid product. The Android app's own code also has a share-alike condition (`LICENSE-ADDITIONS.md`): if you give out a changed version, publish its complete source under the same terms.

**Stockfish 16 and 11** (GPL-3, `app/src/main/cpp/stockfish16/COPYING.txt` and `stockfish/COPYING.txt`; engines) are bundled; the network is downloaded from official-stockfish/networks. GPL-3 and PolyForm Noncommercial do not combine for a public release: for personal use it does not matter; before publishing the APK, either settle the licence or build with `-PwithStockfish=false`.

Fonts: Share Tech Mono, Barlow, Tajawal, Exo 2 (SIL OFL). Not approved or endorsed by CD PROJEKT RED, the anime's rights holders or its voice actors.

The licence's notices, which travel with every copy:

> Required Notice: Copyright 2026 Lachy (https://github.com/lachydotmcg)
> Required Notice: Anyone who uses Capri's code, art, animations or any of its other assets must credit the Capri project (https://github.com/lachydotmcg/capri-desktop). Capri's art and animations are by her artist, who prefers to stay private. Parts made by others keep their own licences, listed in its README.

Johnny's pictures and 3D model are Cyberpunk 2077 artwork (CD PROJEKT RED), shipped by this project's owner's choice.

## FAQ / أسئلة متكررة

- **Is it free?** Yes. Online brains have their own limits and terms. / مجاني، والعقول الأونلاين لها حدودها.
- **Does it work offline?** With a downloaded model, the offline voices and the built-in games. / نعم مع موديل محلي.
- **Do I need root or Shizuku?** No. Shizuku only adds screenshots and taps where Android refuses them. / لا.
- **Where does my data go?** It stays on the phone, except what you send to the online brain or voice you picked. / تبقى على الجوال إلا اللي ينرسل للعقل أو الصوت اللي اخترته.
