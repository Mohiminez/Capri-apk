# Where we stopped / وين وقفنا

**Read this first. / اقرأ هذا أول.**

## الخلاصة بالعربي

الملف هذا هو **آخر نسخة محفوظة** من تطبيقك. بيئة الشغل انمسحت قبل ما أرسل النسخ الأحدث، فكل الشغل اللي سويناه **بعد** هذي النسخة ضاع من الكود (الواجهة الزجاجية الجديدة، صوت كابري الخاص، النقاط، الاختبارات، شيزوكو، المتصفح الخفي، الشطرنج، الوضع الخفيف...). **اللي ضاع مكتوب تحت بالتفصيل بأرقامه ووصفاته**، عشان لما تكمل نعيده بسرعة بدون ما نكتشف كل شي من الصفر. ما ضاعت الأفكار ولا الأرقام، ضاع الكود المكتوب فقط.

للمتابعة: ارفع هالـzip ومعاه ملفات المشاريع الثلاثة (تحت)، وقولي «كمّل من PROGRESS_AND_NEXT_STEPS.md».

## 1. What this zip is

The Android app as it stood when the last zip was sent (version file says 0.8.1; the code is the "0.8.1 + Johnny in 3D, second pass" state). It compiles against the real Android jar and its unit tests passed at that time.

**In this zip (kept):**
- Johnny as a second character with his own text personality, per-character voice and look profiles, fresh-context mode, listening language, reply cache, "say that again", chat search, Arabic dialects (with a masculine form for Johnny), voice effects (clean, cybernetic, radio, holographic, synthetic).
- Switching character really switches the chat (`ACT_CHARACTER`, `Brain.reload()`), `WornName` on the bubble, status strip and buttons.
- Johnny in 3D: bundled renderer from the desktop project (`assets/johnny3d`), Low and Medium models, `Johnny3DActivity` (stage), `Stage3D` (floating transparent window that follows the sprite window, ready-gated, turns the way he walks, sits, reacts to taps, pauses when the screen is off), sealed asset server (`Johnny3D.kt`).
- The old six-tab interface.

**Lost with the reset (everything after that zip):** the sections below, A to K.

## 2. Tooling to reinstall (the sandbox was empty)

- Kotlin compiler 2.0.21: `https://github.com/JetBrains/kotlin/releases/download/v2.0.21/kotlin-compiler-2.0.21.zip` (unzip to /opt). One CPU: a full compile takes about 5 minutes, run it in the background with a "done" marker file; never poll with `pgrep -f kotlinc` (it matches itself).
- `android.jar` API 34: `https://raw.githubusercontent.com/Sable/android-platforms/master/android-34/android.jar`
- Tests: no Gradle here. Compile main + tests with kotlinc against `android.jar`, run with a tiny reflection runner and JUnit stubs (`Assert` as a Java class; `jdk.compiler` module gives javac: `java -m jdk.compiler/com.sun.tools.javac.Main`). `tools/scan/*.kt.txt` are library stubs for the compile (add one for `rikka.shizuku.Shizuku` if Shizuku returns).
- 3D checks: Playwright + Chromium (`--use-gl=angle --use-angle=swiftshader`), serve `assets/johnny3d`, open `viewer.html?quality=medium&stage=1`. Screenshots in headless are slow and can be stale: judge gestures by state, not by pixels.
- Voice checks: `pip install --break-system-packages sherpa-onnx soundfile`.
- Sources the user uploaded (still in `/mnt/user-data/uploads`): `Capri-1_4_2-source.zip` and `Capri-1_4_3-source.zip` (CapriCore, Electron), `capri-desktop-1_0_2.zip` and `capri-desktop-1_0_4.zip` (the Windows/C# project whose interface to copy), `capri-android-final__4_.zip` (the original Android app).
- Johnny's 3D package (public, checksum verified): `https://github.com/CapriChooms/CapriCore/releases/download/v1.4.2/johnny-3d-1.0.12.tar.gz`, sha256 `380fca5945a070e2c3d4b013783a83c05c85664553110aad5e96af5d282ef8ae`. Inside: `Rig/character{,-half,-quarter}.meshbin`, `Rig/materials{,-half,-quarter}.webp`; pose sidecars are in the desktop source `assets/default/johnny-*/{low,medium,high}.meshbin`.

## 3. The user's rules (keep them)

- **Do not send a zip until the user says "send".** They want 0.8.2 as one tidy release.
- Voices of real people are never copied or cloned (the desktop projects' own Capri/Johnny voices are trained on recordings of real people, rights uncleared). Her voice is built from synthetic Kokoro voices.
- Be honest about what was not run on a phone. Nothing in 0.8.2 had been run on a device.
- Johnny's pictures and model are Cyberpunk 2077 artwork: the user's choice to ship; the README says so.

## 4. The lost work, with everything needed to redo it

### A. The Glass Mainframe interface (the user's top priority)
Goal: the whole app looks like capri-desktop 1.0.4. Files to write: `ui/Mainframe.kt`, `ui/GlassKit.kt`, `ui/MfTools.kt`; wire in `MainActivity` (fields `mfTab, mfSection, mfTitle, mfBadge, mfStrip, mfBar, mfCat, mfSort, mfSel, mfPts`), `showTab(i)` routes through `mfShow(i)`, `Legacy UI` switch = pref `legacyUi`. Old tab to new place: 0 HOME, 1 SETTINGS/BRAIN, 2 CALLS, 3 SETTINGS/HER, 4 SETTINGS/PLAY, 5 SETTINGS/HANDS, 6 SETTINGS/MORE; SETTINGS also has HELP. Tabs: HOME, CALLS (the voice page), MODS (characters + gallery), SETTINGS (old pages as sections, Simple/Advanced = existing pref `simpleUi`).
Exact desktop geometry (design width 484 units, scale = width / 484):
- Panel outline: (0,0) (W-22,0) (W,22) (W,336) (W-8,344) (W-8,H-20) (W-28,H) (0,H). Fill dark wine, a faint red grid every 32 units (alpha 8) and white scan lines every 3 (alpha 6), 1.5 edge in (232,66,70).
- Spine: polygon (0,10) (10,0) (30,0) (30,H) (0,H), colour (238,90,82), dark scan lines, a notch rect (58,20,24) at 49% height, the version rotated along the bottom. Panel starts 6 units right of it.
- Header: version 12u, "CAPRI" 46u in the title font, a 2u rule, a 44x12 block + "MAINFRAME" 14u. Title row: 26u title, rule under it at y=58 (alpha 191), small 30x30 square icon buttons (search, hide, close) and a cyan points pill.
- Tabs: 86x52 each, icon 20, label 12u with 0.16 tracking, Q and E key caps 20x20 each side; a **sliding cyan bar** 54x2 with glow under the active tab (animated); a ruler (a tick every 24u, 4 tall) and a line at y=126.
- Tiles (tools grid, 3 per row on a phone): rectangular, gradient (97,110,22,34) to (128,40,8,14), diagonal stripes alpha 23, 1px rim alpha 77; picked: cyan rim alpha 140, cyan stripes, cyan corner brackets (12 long, 2 wide); icon glyph in cyan with a glow, category tag top-left, name bottom. Chips: rectangular, rim (255,95,88,89), fill (46,90,18,28); selected: cyan ring.
- Colours: Base (22,10,14), Wine (34,14,20), Border (232,66,70), Ink (245,128,120), Coral (240,96,90), Red (255,95,88), Head (240,90,94), Dim (181,112,107), Faint (128,84,84), White (242,236,238), Cyan (94,240,246), Gold (244,214,70).
- HOME: ID card (portrait, title from points, bond bar, BRAIN / VOICE / HEARING / SECURITY, Motion, SETUP, wake/stop, BAT/RAM/NET), TOOLS [n] with sorting (category, A-Z, most used), chips ALL/DO/PLAY/MAKE/HER, tiles, an OPEN bar, the old home cards under it, footer HIDE / BRING HERE / HOLOGRAM and links (Support, Help, Legacy UI, Quit).
- Tools registry (`MfTools`, pure, tested): about 24 tools that exist on a phone, each `go` = `act:<Name>` (opens `<Name>Activity`, checked against the manifest by a test), `set:<SECTION>` or `tab:<mods|calls>`. The old home must skip its hero card when embedded (`mfOldHome` flag).
- **Every other screen** (guide, security, memory, chat, chess, games, browser, translator, room, first set-up) goes through `GlassScreen.wrap(activity, title, content)`: side bar + glass panel + a MAINFRAME tag; the old `neonWrap` frame is dropped for the Mainframe.
- Not done: the desktop's White look; a visual check on a real screen.

### B. Her voice, from the second desktop project
Kokoro v1.0 voices (`voices-v1.0.bin`, an npz with one `[510,1,256]` array per voice; stock order af_alloy ... zm_yunyang). The desktop's "Her own" voice is **row 53 of its voice table = 0.45 af_heart + 0.35 af_bella + 0.20 af_nicole**, speed 1.10 (verified: maximum difference 0.0). `VoiceBlend` (pure): recipes `capri` and `johnny` (0.5 am_onyx + 0.3 am_michael + 0.2 bm_george, base speed 0.95), `KokoroText.style()` mixes the parts, `voiceNames` lists the blends first, default voice name "capri". Slang pronunciations (misaki phonemes): choom ʧˈum, chooms ʧˈumz, preem pɹˈim, corpo kˈɔɹpO, corpos kˈɔɹpOz, gonk ɡˈɑŋk, gonks ɡˈɑŋks, eddies ˈɛdiz, klepped klˈɛpt, flatlined flˈætlˌInd, arasaka ˌæɹəsˈɑkə, kyoko kiˈOkO, edgerunners ˈɛʤɹˌʌnəɹz, needa nˈidə, net's nˈɛts. Credit line required (Copyright 2026 Lachy, PolyForm Noncommercial). Voice effect presets added: `halo` (intensity 60, mix 30, reverb 40, delay 32, electronic 14, carrier 90) as the default, and `grit` for Johnny (118, 34, 16, 0, filter 62); Johnny's defaults: speed 100, pitch 88, voice "johnny", effect "grit".

### C. Points (`core/Points.kt` pure, `PointsStore.kt`)
Daily missions (events per payout, points, daily cap): company 6/5/30 (one event per ten minutes on screen), chat 10/5/30, pats 5/3/15, game 1/4/16, win 1/3/9. One-time +10 each: first_chat, first_game, first_win, johnny. Titles by lifetime: CHOOM 0, NETRUNNER 100, EDGERUNNER 500, LEGEND 1500. Gold frame costs 150 and does not lower the title. Stored as one string in pref `points`. Hooks: Brain reply done, chess game end (and win), service tap, ten-minute tick, wearing Johnny. The ◈ badge opens a POINTS page (DAILY / ONE-TIME / REWARDS).

### D. Quizzes (`ai/Quiz.kt`, hooked in `CapriService.quizTurn`)
"quiz me on X, 7 questions" (also Arabic). The brain returns strict JSON `[{"q","o":[4],"a":index,"w"}]`; parse with the project's own `ModJson.Reader` (org.json is a stub in unit tests); answers by letter, number, Arabic letter or the option's words; stop words; score and summary. 15 tests.

### E. Private tabs and blocked screens (`phone/ScreenGuard.kt`)
Android gives accessibility a black picture of `FLAG_SECURE` windows. `ScreenGuard.isBlank(px,w,h)` detects it (99% of sampled pixels below luminance 8 and max below 24). `CapriAccess.secureBlank` flag; `shotPixels/shotSee/shotBlocking` return null for a blank picture; `CapriAccess.textPieces()` reads visible nodes (text, bounds, skips passwords), `ScreenGuard.clean/inside`. `ServiceTranslate.lensPass` falls back to those pieces (k = 1, no crop offset) and says so once; the agent prompt gets a "this window is text only" line; the watch-along mode reads text instead of asking about nothing; the chess pilot's `PilotScreen.blocked()` gives the right message. Pixels of such windows cannot be captured by any app, with or without Shizuku.

### F. Shizuku, optional (`core/ShizukuPlan.kt` pure, `core/ShizukuLink.kt`)
Gradle: `dev.rikka.shizuku:api:13.1.5` and `:provider:13.1.5`. Manifest: `<uses-permission moe.shizuku.manager.permission.API_V23/>`, `<queries><package moe.shizuku.privileged.api/></queries>`, `<provider rikka.shizuku.ShizukuProvider authorities="${applicationId}.shizuku" exported permission INTERACT_ACROSS_USERS_FULL/>`. `ShizukuLink`: state (not installed / not running / needs permission / ready), `request()`, `open()`, `run(cmd)` via reflection on private `Shizuku.newProcess` (`sh -c`), `screencap()`, `tap/swipe` through `input`. `ShizukuPlan.steps(pkg, sdk, declaredPermissions, listenerClass)` builds the commands, each validated by `safe()` and a test that checks each against a fixed shape: `pm grant PKG android.permission.WRITE_SECURE_SETTINGS`, `appops set PKG ACCESS_RESTRICTED_SETTINGS allow` (SDK 33+), `appops set PKG SYSTEM_ALERT_WINDOW allow`, `pm grant` for RECORD_AUDIO / POST_NOTIFICATIONS (33+) / READ_PHONE_STATE / calendar / contacts / CALL_PHONE / CAMERA when declared, `cmd notification allow_listener PKG/app.capri.mobile.CapriNotifListener`, `dumpsys deviceidle whitelist +PKG`, `appops set PKG GET_USAGE_STATS allow`; then `CapriAccess.revive()` switches accessibility on. UI: a card in SETTINGS > HELP with GET / OPEN / ALLOW, SET UP EVERYTHING, SHOW THE COMMANDS FIRST, and two toggles (screenshot fallback, tap fallback, both default on). Fallbacks in `Access.kt`: `shotPixels/shotBlocking` use `screencap` when Accessibility cannot (SDK < 30 or null and not blocked), `tap()` falls back to `input tap`. Add a compile stub `tools/scan/libs13.kt.txt` for `rikka.shizuku.Shizuku`.

### G. Chess (`chess/ChessExtras.kt` pure, `ChessSoundPlayer.kt`, hooks in `ChessActivity`)
- `ChessSave`: the game in progress as `1|startFen|moves(uci, space separated)|w/b|level|clock|whiteMs|blackMs`, replayed through `Chess.legalFrom` (a damaged save is dropped). Saved in `refresh()`, restored at start (`restoreSaved()`), cleared on a new game and when over.
- `ChessClock`: controls none, 3, 5, 10, 15+10, 30 minutes; 250 ms tick; flag falls = "time" result; increment after each move; text in the captured-pieces rows. Menu entries MORE > SOUNDS / CLOCK.
- `ChessSounds`: sine-tone synthesis (move, capture, check, castle, promotion, mate, draw, illegal), `kindFor(before, move, after, result)`; played with static `AudioTrack`s.
- `Review`: grades extended to the desktop's thresholds BEST <= 12, EXCELLENT <= 32, GOOD <= 70, INACCURACY <= 130, MISTAKE <= 240, BLUNDER above, plus MISSED_WIN (a forced mate, raw score >= 90000, or a clearly winning position, best >= 350 and after <= 120, that the move threw away); `Review.coach(row)` one-line explanation; counts for excellent and missed wins on the review screen.
- Pilot message when the screen blocks screenshots or Android is too old.

### H. Lite mode, errors, size trial (from desktop 1.0.4)
- `LiteChoices` (pure): Power, Art, Brain, Voice, Watch, Walk (0..3), Online. Maps to prefs `lowPower`, `motionMode` (3 = off) + `j3dFloat`, `noAI`, `voice`, `vision`, `wanderPace`, `liteOffline` (+ switching `provider` to the on-phone model and remembering `liteProvider`). Presets LITE and FULL only stage; APPLY writes. A card at the top of SETTINGS > HELP and a "LITE MODE" tile.
- `ErrorHistory` + `CrashLog.history()`: the last 40 errors in `error_history.txt`, newest first, SHOW ALL, COPY with names, paths, emails and keys scrubbed.
- `SizeTrial`: after changing the text size a "Keep this text size?" dialog with a 10-second countdown that reverts (`uiScalePrev`, `uiScaleTrial`).
- Motion setting (AUTO / FULL / LIGHT / OFF) in `UiKit.motionOk/glitchOk`; interface sounds (`UiSound`, `assets/sfx/*.wav` copied from the desktop project: ui-press, mf-open, switch-off, saved, denied, notify) with a SOUND switch.

### I. Fixes and hardening found by the audit (keep all of them)
- `Shield.redact` and `ActionLog.scrub` hung on long text with no "@" (the email regex was tried from every position): search only a small window around each "@" (`redactEmails`). `Glossary.parse` crawled on a long line of spaces: skip lines over 200 characters, build the regex once. Regression tests fail if 20,000 characters take over 0.8 s.
- `Zips.readCapped` for entries of the Word importer (`DocText`) and the companion importer (`CompanionStore`); `Brain.history` as a `CopyOnWriteArrayList`; `Johnny3DActivity` survives a phone with no WebView; Help shows the WebView version (`Johnny3D.webviewOk`, Chrome 80+).
- The backup (`Shard.SETTINGS`) also keeps: freshContext, arDialect, points, motionMode, uiSounds, simpleUi, legacyUi, chessClock, chessSound, j3dQuality/Fps/Glasses/Light/Size/Guitar/Idle/Float.
- Watch-along with vision on no longer asks the model about an empty screen in a private tab. Portraits have descriptions for screen readers. Add `app/proguard-rules.pro` (keep `@JavascriptInterface`, `rikka.shizuku.**`, `*Activity`) for a future shrinking build.
- README corrections: Stockfish 16's 40 MB network is downloaded once on first use (Stockfish 11 plays until then), it is not in the APK.

### J. Johnny's look (third pass)
- `character-mesh-lighting.mjs`: add a `cinema` preset `{ambient .5, lights: [{-1.5,1.2,1.1,#ffd9b8,1.7},{1.7,.9,-.7,#39e7ff,1.9},{-1,-.5,.8,#ff4297,.55}]}`; viewer allowed lightings `studio, cinema, neon, sunset, moonlight`, default `cinema`; `Johnny3D.LIGHTS` = cinema, studio, neon, sunset, moonlight.
- Bundle the **High** model (38,201 triangles, 2048 atlas) next to Low and Medium; `Johnny3D.quality(pref, memoryClassMb, lowRam)`: Auto = High when not low-RAM and >= 256 MB, else Medium; `Johnny3D.url(ctx, prefs, overlay)`; size multiplier `Johnny3D.SIZES = 1.0, 1.35, 1.7` (the floating window is larger than the sprite window, feet on the same spot); `j3dIdle` random gestures, `j3dGuitar`, `j3dGlasses`; viewer: fade-in on first frame, a floor shadow, overlay CSS (canvas `121vh`, top `-12vh`), stage backdrop.
- ID card portrait for Johnny: crop (468,88)-(762,525) of `Rig/neutral.png`, resized 300x446, saved as `assets/looks/johnny/portrait.webp`. Floating-picture fallback sheets resized to her size: idle 155x384, perch 211x69, dangle and wake 340x340.
- Johnny listening pose when `cloudListening || recognizer != null`; the in-app stage pauses the floating body (`Johnny3D.stageOpen`).

### K. Documents
README fully rewritten (bilingual, badges, mermaid diagrams, what is new, install, the Mainframe, characters, voice, points, things to say, chess, privacy, how it compares, troubleshooting, FAQ, build, licences with the Required Notice of the desktop project); `docs/COMPARISON.md` (three projects side by side, rows checked by searching their sources, "?" where unchecked); `docs/AUDIT.md` (method, what was found and fixed, honest limits); `CHANGELOG.md` 0.8.2; `WhatsNew` (VERSION 82 and items); `VERSION` 0.8.2.

## 5. Ideas from desktop 1.0.4 not done yet
Companion shelf (preview a character before wearing it), website alerts and stocks, mini apps (`.capri-app`, a sealed WebView panel, the Johnny asset-server pattern fits), the desktop's grades "Brilliant" (needs the engine's principal variation), a White look.

## 6. Suggested order for the next session
1. Reinstall the tooling (section 2), unzip this project, compile and run the tests to confirm the baseline.
2. Redo **A** (the interface) first, with the numbers above; then **B**, **F**, **E**, **G**, **H**, **C**, **D**, **I**, **J**, then the documents **K**.
3. Run the whole test suite and a full compile; update README counts from the real numbers.
4. Only send the zip when the user says so.

## 7. Progress, session of 2026-12-25
- Baseline rebuilt: 0 compile errors. Test runner: kotlinc + own JUnit stubs (Maven is blocked here), run with cwd = app/.
- **A (Glass Mainframe): written** (`ui/Mainframe.kt`, `ui/GlassKit.kt`, `ui/MfTools.kt`, `MfToolsTest`). Compiles, 722 tests pass, 4 skipped. NOT seen on a screen.
  Differences from section A: HELP chip opens the Guide screen; footer "BRING HERE" is called TELEPORT (it is the teleport preview); no points pill yet (comes with C); no QUIT confirmation; desktop White look not done.
- The user now wants a backup zip after each stage (this replaces "do not send until told").
- **B, F, E, G, H, C, D, I, J, K: written** (session of 2026-12-26). Version 0.8.2. None of it run on a phone.
  Differences: POINTS is a dialog, not a page; quizzes also work in the full chat; High model has no sitting/strum sidecars (not found in the upstream sources), so the floating body stays at Medium; SETTINGS > HELP chip opens the Guide, and Lite mode is a card in SETTINGS > MORE; desktop White look not done; COMPARISON.md checks the other projects by search only.
- Next: run on a phone; section 5 ideas.
