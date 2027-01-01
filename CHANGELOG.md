# Changelog / سجل التغييرات

Newest first. Older notes were moved here from the README. / الأحدث أولاً؛ الملاحظات القديمة انتقلت من الـREADME لهنا.

## 0.8.2++ (new browser, picture lookups, more open answers, alerts, mini apps)

Not yet run on a phone.

- Manga: optional notification of new chapters for followed series (More). Reader: scroll by itself with adjustable speed, dim and warm night comfort.
- The library backup now includes each series' names, genders and translator note.
- Manga translation: every series has its own names, genders and notes (series menu, "Translation: names and style"); the translator is told what the story is; better Arabic instructions; optional careful second pass.
- Reader: see a page's words and correct one without translating again, read the page aloud, and "What happened so far?" from the pages you have translated.
- Correcting a line no longer discards the other translated pages.
- Fixed: series from extension sources did not open ("Invalid URL host"). The title and the address of each search result were swapped.
- Series page: "Go to chapter" for long series, and "Download the next ones" (1, 5, 10 or all unread) in its menu.
- **Capri tells you about updates:** when a newer build is out, a window on opening the app (and a notification while it is closed) gives the download link. It works for new builds under the same version number too. Older installs cannot know yet: install this one by hand once. Switch it off under More.
- **Source filters:** genres, order, status and whatever else a source offers, behind the Filters button.
- **A fresher manga screen:** names on the covers, the cover washed behind a series, its genres, and "Look for it in other sources".
- **"Unable to resolve host":** when the phone's network cannot find a source's site, Capri asks Cloudflare or Google over an encrypted connection (like Mihon's DNS over HTTPS). Switch it off under Manga, More. It cannot help with a site that is gone, or one blocked in other ways.
- **Source settings (the gear button):** a source's own choices, such as its address, mirror, language or picture quality, are shown and kept.
- **Errors in plain words,** with what to try.
- **Site checks, answered by you:** when a source's site asks if you are human (Cloudflare and the like), Capri offers "Open in the browser and verify". You pass the check yourself; only the anti-bot proof is kept, for that extension and that site, and none of your sign-ins. The 🌐 button on a source and "Open on the site" on a series open it at any time. Some sites may still refuse.
- **Manhwa stays sharp:** very tall pages are cut into pieces instead of being shrunk until the words blur, both on screen and for translation.
- **Extension covers load:** they are asked for with the headers the source itself uses, many at once.
- **Second seasons in order:** where chapter numbers repeat or are missing, the source's own order is used (check for new chapters once on series you already follow).
- **Next chapter is ready early**, and a chapter or page that fails says why, in the middle of the screen, with what to do.
- **Connections:** extensions now go through the same kind of connection Mihon uses (HTTP/2), and every address is checked again at the moment of connecting.
- **Extensions start again:** today's extensions looked for parts Capri did not have ("UncaughtExceptionInterceptor must be present"). They are there now, with the newer compression and JavaScript libraries they call; cookies for a whole domain work inside the sandbox.
- **Browse:** Popular and Latest, more titles as you scroll, pinned sources, one search across your sources, and a mark on titles already in your library.
- **Zoom in the long scroll:** pinch or double-tap.
- **Manga no longer starts on MangaDex:** Browse opens on your list of sources (with icon and language), and a source shows its popular titles as soon as you open it. MangaDex is one entry at the bottom. Errors say what the source said.
- **Reading is a vertical scroll by default;** right-to-left and left-to-right are still in the reader. Pages appear as they arrive, and only the ones around you are downloaded. A whole chapter is downloaded only when you ask.
- **No automatic translation:** press Translate in the reader, or turn automatic translation on in More.
- **Extensions screen like Mihon's:** icons, a red +18 mark, languages by name, a language filter, updates and installed first.
- Drawn icons in the library's bottom bar.
- **Crash fixed:** asking for a quiz closed the app, and so could tidying a small model's reply: Android refuses two patterns that desktop tests accept. The build now checks every pattern the way Android reads it.
- **Drawn icons** for the tools, the bottom bars and the header, in place of text symbols that each phone drew differently.
- **Two interfaces:** after updating you choose the new or the classic one, and can switch any time (the classic header has a switch button). The classic home has every tool. In both, the box to talk to her sits near the top and holding a tool pins it. The new home shows nine tools first.
- **Mainframe laid out for a phone:** the desktop's side bar, window buttons and Q/E keys are gone; the four tabs sit along the bottom; a compact header; bigger text and buttons; a tool opens with one tap.
- **Mihon extensions:** add a Mihon extension repository link (Sources > Mihon extensions), install extensions, then browse, search and read from them like any other source. An extension is real code, so it runs in a locked room: an isolated Android process with no permissions, no network and no access to Capri's files. Its only way out is a checked gate to the public web, without your browser's cookies. It must be signed with the repository's key. Limits: extension library 1.6 only; no Cloudflare challenge solving, QuickJS or extension settings screen.
- **Manga / manhwa / comic translator:** long strips are read in overlapping slices, lines are grouped into bubbles, her brain translates the whole page at once (from the picture when it can see) and keeps names the same across pages, then the old lettering is wiped and the translation written in the bubble. Without a brain the phone translates alone.
- **Safer manga sources:** addresses from repositories and sites must be on the public web; your router, other devices on the Wi-Fi and the phone itself are refused, on redirects too.
- **The library works like a reading app:** bottom bar (Library, Updates, History, Browse, More); search, categories, unread filter and order; chapter multi-select, bookmarks, download without translating; update check, history, queue with cancel, backup and restore.
- **A real reader:** right-to-left, left-to-right or long webtoon scroll, full screen, zoom (paged modes), tap zones, volume keys, page slider, next/previous chapter, translation on or off while reading, save a page or use it as the cover.
- **Manga library:** give her chapter files (CBZ/ZIP/PDF/pictures) and they become series with a cover, chapters and your place in each; translate a chapter or the whole series in the background; continue, previous and next chapter; new-chapter checks. Find series on MangaDex, follow a series page from her browser, or add a source repository (data only, see docs/manga-sources.md).
- **Much stronger offline:** an optional bubble finder (11 MB) and a Japanese manga reader (113 MB, vertical and small text) downloaded once from Hugging Face; the phone's own Gemma/Qwen model translates with context when there is no internet; ALL-CAPS lettering is turned into sentences before the fast translator reads it. *Test what works offline* shows what really runs on your phone.
- **A tidier translator screen:** big cards to start, a settings menu, a library of your last chapters, export as CBZ, and *Correct a translation* (remembered next time).
- Replies keep their line breaks and lists (tags were being removed together with them).
- **Following along:** the floating button now follows you (translates again after you scroll, touches pass through). The reader translates the page you are on first, starts while pages are still downloading, keeps translated pages, reopens the last chapter where you stopped, and has *Next chapter* for sites that link one.
- **Better results:** narrow pages are enlarged before reading, a busy or rate-limited brain is waited for, skipped bubbles are asked for again, the translation is fitted inside the bubble's real shape, and character genders are remembered for Arabic.
- **Ways in:** share pictures or a CBZ/ZIP/PDF to *Translate with Capri*, the *Manga translator* tile, say *translate manga* for a floating button over any app, or *Translate manga* in her browser's menu (also long-press a picture). This replaces the old picture translator.
- **Live screen translation** drawn in place is redone by her brain with the whole screen as context, after the instant on-phone version.
- **Her browser is rebuilt:** tabs, bookmarks, history, find in page, desktop site, text size, search engine choice, ad blocker, downloads, file uploads, full-screen video.
- **Fixed:** asking her about a page no longer throws you out; she answers in a panel inside the browser. A crashed page no longer takes the app down.
- **Who or what is that:** she shows a picture and the name from Wikipedia. She names characters, places and objects in pictures, not real people from their face.
- **Looking things up** now also works in the in-app chat, and she searches by herself when she says she does not know.
- **Less boxed in:** answers as long as the question needs; ordinary questions are answered without lectures. Sexual content, slurs and help with harm stay off.
- **Website, topic and stock alerts** (More > Website alerts), checked while she is awake. Stocks need your own Finnhub key.
- **Mini apps:** the PC's `.capri-app` files, off until you turn them on. Normal web loading is limited to the listed sites; this is **not a hard guarantee** on Android (WebRTC cannot be switched off in a WebView), so only add apps you trust.
- **POINTS** is a full page with daily, one-time and rewards. Max passes and the care treats from the PC are not here.
- **Chess:** *Brilliant* for a sacrifice that still forces mate.
- **Looks:** Black, White and Grey now redraw the Mainframe.
- **Characters:** see each one before putting it on.
- **Johnny High** sits and strums wide (poses carried over from Medium).
- Quit asks first; TELEPORT is now BRING HERE.

## 0.8.2 (Mainframe, her own voice, points, quizzes, blocked screens, lite mode)

Not yet run on a phone.

- The desktop's glass **Mainframe** interface on every screen; the old tabs remain as *Legacy UI*.
- **Her own voice** and Johnny's (synthetic Kokoro blends from capri-desktop), effects *halo* and *grit*.
- **Points** (daily missions, titles, gold frame) and **quizzes**.
- **Blocked screens** are read as text; optional **Shizuku** for screenshots and taps.
- **Chess:** the game is saved; clock; sounds; grades *excellent* and *missed win* with a line on why.
- **Lite mode**, error history, "keep this text size?", motion setting, interface sounds.
- **Johnny:** High model for the full stage, cinema lighting, floating size, idle gestures, listening pose, new portrait.
- Fixes: freezes on long text, zip size limits, a thread race, missing WebView, more settings in the backup ([docs/AUDIT.md](docs/AUDIT.md)).

## 0.8.1 (second character with his own voice, fresh context, listening language, voice cache)

- Johnny is on (Characters.JOHNNY_READY = true): a built-in second character, text personality only. HER > Characters > WEAR Johnny.
- Each character keeps its own voice (Characters.switchVoice): pitch, speed, effects (layers/robot/glitch) and the chosen Kokoro/Arabic/cloud voices are saved when you switch away and come back when you wear him again. Johnny starts lower and slower, with a male Kokoro voice if one is downloaded, and Capri's cloud voice does not leak into him. No real person's voice is copied: pick any cloud voice you own or are licensed to use.
- Fresh context mode (FreshContext, HANDS tab; say "fresh context on/off" or "شغلي سياق نظيف"): every question starts from an empty conversation. A reply can never flip it, only you.
- Listening language of its own (SpeechLang, VOICE > HER EARS, 17 choices): for the phone recogniser and for Whisper, separate from the app language.
- Voice reply cache (ReplyCache, VOICE > CLOUD VOICES): the last 4/8/16 cloud replies stay in memory so a repeated line plays at once and free.
- "Say that again" / "كرري" / "عيدي اللي قلتيه" (RepeatAsk): repeats her last reply locally; a cloud voice plays it from the cache.
- Voice effects from the PC version (VoiceFx, VOICE > EFFECTS): Clean, Subtle cybernetic, Radio link, Holographic room, Synthetic, with the same preset values (band filter, drive, ring-modulated timbre, echo, room, limiter). Works on the phone-made voices (Kokoro, Arabic); cloud MP3 voices are left as they are. Saved per character. The PC version's own Capri voice is a model trained on a voice actress's recordings whose rights the PC project says are not cleared, and its weights are not in the source, so it is not copied.
- Her Arabic dialect (ArabicDialect, MORE > tone): Gulf (as before), Iraqi, Saudi, Egyptian, Levantine or simple Modern Standard. Her words are also told to be speakable (times, numbers and addresses written the way you would say them).
- Johnny has his own look: silver hair, red accents, cold blue eyes, a black jacket, through the existing Recolor slots, saved per character (the picture's shape stays the app's own). It shows the next time she starts.
- Chat search (ChatSearch, chat screen > FIND): every word must be in the message, any order, Arabic spellings meet (أ إ آ، ى ي، ة ه) and small marks are ignored.
- Johnny now has his own pictures, not a recoloured Capri: while he is worn, the floating character is his standing picture (and his seated and sleeping ones), taken from the PC project's own Johnny previews (assets/looks/johnny, shown through the CustomLook path; there is no walking or mouth art for him). The art belongs to its original owners; ship it only if you are allowed to.
- Johnny in 3D (Johnny3D, Johnny3DActivity; CHARACTERS > OPEN JOHNNY IN 3D while he is worn): the PC version's own WebGL renderer (assets/johnny3d/js) runs inside the phone's WebView with his low-detail model (9,540 triangles, 512 px atlas) and the PC project's own pose files, so he stands, listens, thinks, talks, shrugs, points, bows, snaps and plays guitar. His mouth follows her voice level. Everything is served from the app's assets under a private address; every other address is blocked. If the phone's WebView cannot do WebGL2 the screen closes with a message and the picture stays. Tested in a real Chromium (renders, 13 clips); not yet on a phone. Model files come from the PC project's public johnny-3d-1.0.12 package (checksum verified).
- Switching character now really switches (CharacterSetup.wear > ACT_CHARACTER): the running service re-reads the worn character's chat (before, it kept the previous character's chat in memory and wrote it back over the new one), rebuilds the pictures and lets the character say hello. Johnny has a fuller personality, speaks masculine Arabic, and the home card shows who is worn.
- Characters tab redone as cards with portraits and a clear WORN / WEAR mark, like the PC version's list; Johnny's 3D detail (Low/Medium), smoothness (12/24/30 FPS) and sunglasses are set there.
- Johnny in 3D: no longer stretched on a tall screen, framed larger, Medium detail (19,085 triangles, 1024 atlas) by default with Low for older phones. His floating picture is now Capri's size.
- Johnny's floating picture was still the old huge one after an update: the built-in pictures an older version unpacked are now replaced when the app updates (CustomLook stamp). The speech bubble, the status strip, the WAKE/STOP button and the games screen show the worn character's name instead of "Capri" (WornName).
- Floating Johnny is now the 3D body, not a moved picture (Stage3D): a transparent window with the 3D page sits on top of her usual window and follows it every frame (walking, dragging, perching, resizing), her usual window stays underneath as the touch target and draws nothing. His mouth follows her voice, and he switches to his thinking pose while she thinks. Switch it off with CHARACTERS > Floating Johnny is the 3D body. If the phone's WebView cannot do it, the picture stays.
- Johnny's 3D body, second pass: the flat picture stays until his first frame is drawn (he no longer vanishes while loading, and the picture stays if loading fails or takes over 25 s); he turns to face the way he walks, sits on the edge when she perches and on the floor when she sleeps, reacts to a tap with a gesture (shrug, point, snap, bow; gestures tested), nothing is drawn while the screen is off, she is hidden or the phone is locked; lighting presets (Studio, Neon, Sunset, Moonlight; Neon by default) and an optional idle guitar in CHARACTERS.
- Fixed: the Kokoro "Full quality model" switch was added twice in the Voice tab.
- Compile check against android.jar: 0 errors. New and related unit tests pass (CharacterVoiceTest, CharactersTest, FreshContextTest, SpeechLangTest, ReplyCacheTest). Not run on a phone.

## 0.8 (CapriCore on the phone)

- Themes: Blackwall, Amethyst, Overdrive, Cyberpunk 2077 and a custom hue, made from Night City by ThemeMath (pure, tested).
- Exo 2 font (SIL OFL, bundled with its licence) for the English UI, with Barlow as the fallback; switch in HER.
- Initiative: deterministic rules (preset spacing, per-hour budget, custom limit, quiet hours across midnight, 45 s after a chat, 1 min after a failure) decide before the model is asked; the model may answer NOTHING. Old "checks in" switch still works until you pick a mode.
- CTX meter in the chat: estimated share of the reading window in use (CtxMeter, tested).
- My web tools: `name | when | https://...{q}` lines, https only, private networks blocked, results handed back as untrusted text (WebTools, tested).
- CodeProject/CodeSaf coding mode ([[code:...]], [[codesave:path]] with approval, [[codeundo:]]), per-character skins/look.
- VoiceFollowUp (convoQuestionsOnly, closing phrases), PrivateBox (PBKDF2 + AES-GCM, filesDir/private.box), docs/SOURCE_AUDIT_1_4_2.md.
- RemindTime.isLeft/leftLine: "how much time is left" answered locally. Johnny parked behind Characters.JOHNNY_READY=false (teaser in HER > Characters).
- Characters (CapriCore 1.4): per-character chat/notes isolation (Characters.switchTo), built-in Johnny text pack (CharacterSetup.ensureBuiltIn), CompanionStore split out of Companions.kt.
- DialogueStyle repetition guard (varyReplies), GlitchMath + glitch prefs (glitchOn/glitchPow/glitchEvery/glitchBurst), scanlines overlay.
- CapriCore 1.3 catch-up: Roam.kt schedule (roamEvery), teleport look/gone time, SpriteView.afterimages, ACT_PREVIEW pose gallery.
- Interface in any of 43 languages: UiTranslate batches assets/ui_strings.txt (generated by tools/gen_strings.py in the build) through the user's brain, validates placeholders/tags/length, saves a per-language file, resumes; L.t falls back to English for anything missing.
- Watch along: no model call when the picture/text did not change (luma grid and text fingerprint), 10 s quiet after you speak and in-flight comments dropped, remembered scene with freshness (60 s / 90 s), now-playing title, less-of-that, settings for interval, gap and limit. Compared with CapriCore's screen observation + initiative.
- Chat attachments (Attach): pictures to a vision brain, text files as quoted data; limits 8 MB, binaries refused.
- Workflows (Workflow): record, save, replay as a custom command; only replayable harmless actions; max 12 steps.
- Chess arrow look (ArrowStyle): route, pattern, head, colour, thickness, glow.
- Not copied: CapriCore's artwork, icon and code (GPL, separate asset rights). Features were written again for Android.

## 0.7 (play for me, on-phone AI, voice looks, safe mode, Discord, interface)

- Auto brain avoids providers whose own rate limit is nearly used (Spend.quotaLeft).
- Brain race button: all brains asked in parallel, timed, feeds auto-routing (BrainRace, tested).
- Long chats: older messages become a free extractive recap (ContextWindow), window cut by size too; fallback order after a failure follows topic score.
- Auto brain rebuilt: scored per message (topic fit, recent failures, measured speed), also for plain chat; own brain kept only unless another is clearly better; reason shown in the chat. Pure and tested.
- Full in-app chat (ChatActivity): bubbles, streaming answer, saved history by day, copy, share, clear. ChatStore is pure and tested.

- Home: TALK TO HER box (type, she answers on screen, reply shown in the card).

- Home: BRAIN status card (ready / needs key / model missing). Settings cards change edge colour when opened.

- UI (from real screenshots): slim folded cards with a peek line and arrow, neon bars for bond and token budget, text-style tab glyphs.

- Guide: "Your own voice server" topic (OpenAI-style TTS on your PC).

- Voice looks (EFFECTS): Night City / Soft / Chaotic / Clean presets for the voice sliders.

- Discord call control: mute / deafen / leave / open by voice or text, through accessibility.

- From the PC version: crash-loop recovery (Safe mode: START CLEAN keeps keys/provider/language, backs up the rest) and Deep thinking for the on-phone model.

- Code organised into folders by job (service, ui, ai, voice, chess, games, phone, core) with docs/ARCHITECTURE.md; no behaviour change.

- Games with the on-phone brain (text-only: OCR buttons as a numbered list). Code: MainActivity and CapriService split into tab/feature files (no behaviour change).

- Reliability: 169 silent catch blocks now record where they failed (Diagnostics > Quiet failures). Real stop for on-phone AI answers. Per-game play totals.

- Game player: remembers recent moves, warns the model about repeats, rescues frozen screens (back / tap middle / reopen), session summary.

- UI: PLAY FOR ME card on Home (chess coach/play, any game by name, minutes, live status, stop).

- UI: segmented neon progress bar (HudBar) for model download and the SETUP checklist.
- Everything listed under 0.6 below that was added after the first 0.6 upload ships as 0.6.1: the rebuilt on-phone AI (Gemma 4, resumable downloads, kept conversation, fitted context, TEST button), Capri tools and Translate picture, translation memory, instant answers (Daily), interface and Night City touches.
- On-phone AI: the instructions now stay identical from message to message (the time, notes and Guide/Knowledge facts travel with the message in Brain.localNote), which is what lets the model keep its conversation in memory between messages. The long reference blocks (Specialists, full Knowledge) are no longer sent to the small model.
- Reliable on any phone (ModelDownload.kt, LocalTune additions + 2 tests): ModelDownloadService (foreground, dataSync, START_REDELIVER_INTENT, notification progress) with DlState listeners shown in settings and first run; SHA-256 check against Hugging Face's x-linked-etag (kept in name.sha for resumes) with automatic re-download of a damaged file; mirror hf-mirror.com from the 3rd attempt (token never sent to it); ModelDl.begin checks capability (arm64, sdk, RAM), free storage and mobile data before starting; LocalNotice messages (memory, hot phone) shown as they are; thermal guard (status >= SEVERE); Diag report lists on-phone AI state, unfinished downloads and the last on-phone error.
- Streaming and a time limit for the on-phone model (LocalStream.kt + 5 tests with a fake engine): sendMessageAsync is reached by reflection (callback interface found at run time, chunks treated as deltas or as the whole text so far), partials go to Brain.ask onPartial, cancelProcess after 150 s keeping the partial text, and the conversation is dropped after a cancel; any mismatch returns null and the one-shot sendMessage is used, so an engine without the call cannot break.
- More dependable small models (LocalTune.repairTags / pickFitting / shouldUnload / cases + score, 3 more tests): tags written as [open:X], [[ Open : X ]], {{open:X}}, [[open:X] or fullwidth are repaired, a tag cut off at the end is dropped, duplicates removed; Persona.liteExamples (Arabic or English worked examples for the lite prompt); Brain.local runs the largest installed model that fits the free memory; CapriService.onTrimMemory unloads the model; warm-up skipped in battery saver; QUALITY CHECK button (four questions through Brain.ask, scored).
- VERSION 0.6.1, WhatsNew.VERSION 61 (the "what's new" card shows again once).

## 0.6 (Arasaka / Night City look, mod fixes)
- On-phone AI rebuilt (LocalTune.kt + LocalTuneTest, 9 tests; Local.kt; Brain.kt; MainActivity.buildOffline): catalog adds Gemma 4 E4B / E2B (litert-community, Apache-2.0, not gated) with minRamMb and a balanced pick (LocalLlm.recommended); download resumes with Range/206, retries 5x, checks free space (StatFs); engine refuses to load when free memory < 60% of the file (friendly message), GPU guarded by a committed gpuTry flag and an automatic CPU fallback; Conversation is kept between messages (LocalTune.continues) so only the new message is prefilled; LocalTune.fit trims history, then the instructions' middle, then the message to the context (4096 Qwen / 8192 Gemma); per-model sampler; clean() strips think blocks, special tokens, asterisks and loops; Persona.MACHINERY_LITE replaces the long MACHINERY for the local brain (also smaller notes budget, no GIF list); warm-up at service start (localWarm), keep-alive 2/10/30 min/always (localKeep); TEST button, DELETE button, friendly errors. First run downloads the recommended model.
- Interface (UiKit.kt + UiKitTest, 2 tests): UiKit.press on every button (scale 0.97 + VIRTUAL_KEY haptic), UiKit.snack replaces the system Toast in MainActivity.toast (themed hud box, live region, tap or timer dismiss, falls back to Toast), UiKit.focusRing on edit() / search / home chat box, IME_ACTION_DONE on single-line boxes, UiKit.motionOk (ANIMATOR_DURATION_SCALE = 0) skips page and section animations, UiKit.sideInset centres the page at 680 dp on wide screens, tab re-tap scrolls to top, tab contentDescription/selected, home chips translate + days, TRANSLATE A PICTURE tile (request 77 -> ImageTranslateActivity).
- Night City touches (Fx.kt + FxMath.kt + FxMathTest, 3 tests): Fx.glitch (page change, section headings, tap on the CAPRI logo), Fx.type (her rotating thought is typed), Fx.heartbeat (AWAKE light), FxMath.readout heads-up strip at the top of HOME (time, battery, network, awake; refreshes every 20 s while attached). All skipped by UiKit.motionOk.
- Look and feel: LOOK AND FEEL section in the behaviour tab (pref uiScale 0/1/2/-1 = UiKit.fontFactor, applied in MainActivity.attachBaseContext through fontScale; touchTicks; calmUi = UiKit.motionOk false), foldRow() FOLD ALL / OPEN ALL at the end of settings tabs with more than 3 sections (tabTitles collected in section()), Prefs.keysStartingWith.
- Daily.kt (+DailyTest, 6 tests), wired in Actions.match after Calc: days until / since a date, weekday of a date, date in N days/weeks/months, age from birth year, time in ~100 cities (java.time zones), SecureRandom password (8-64 chars), split bill, tip; English + Arabic (Iraqi and Gulf month names); null for anything else so chat still reaches the brain.
- Translation memory (TransMemory.kt + TransMemoryTest, 2 tests): TransStore (3000 sentences, LRU, key = both languages + glossary hash + normalised text, dump/load) persisted to files/trans-memory.txt every 10 new sentences; used by CapriService.offlineOne, WriteActivity and ImageTranslateActivity; count and clear in settings. ClipTile + key "clip": Capri tools on the clipboard text.
- Capri tools (TextTools.kt + TextToolsTest, 3 tests; WriteActivity.kt): PROCESS_TEXT entry "Capri tools" in every app's text menu: translate (phone translator first, brain fallback, glossary kept, flips to the other language when the text is already in yours), explain, summarise, fix, shorter, polite, casual, Gulf Arabic, reply; Replace returns the text through EXTRA_PROCESS_TEXT only in editable fields; Copy.
- Translate picture (ImageTranslateActivity.kt, LensDraw shared with LensView): SEND image/* is read with ML Kit OCR, merged and translated on the phone, drawn onto a copy; SAVE to Pictures/Capri (Android 10+) or SHARE.
- Quick Settings tiles TranslateTile (active while pref translateOn) and TranslateOnceTile; KeyActivity keys translate / translateonce; the "type" launcher shortcut became "translate".
- Removed the system title bar (MainActivity theme DeviceDefault.NoActionBar).
- UI identity from Capri in Cyberpunk Edgerunners: HudPanel + hud() (cut-corner dark panel, neon edge, corner brackets) replaces glass(); Aurora is black with red glow, teal haze and scanlines; mono tags (// HOST BOND, // PRAYER SYNC, // TOKENS, // QUEUE, // QUICK ACCESS, ARASAKA // CONSTRUCT: CAPRI); prayer card stacks name, time and countdown (they overlapped).
- Mod conflicts: Mods.save gives each install a unique id (ModIds); only the newest whole skin is active, accessories stack (SkinStack.effective/toggleExclusive).
- For everyone: Faith.kt, pref "faith" (default on only if a prayer city was already set). Prayer/qibla/Hijri asks (QuickAsks.faithOn, set by the service), prayer reminders, Hijri line and Prayer shortcut and the MODS prayer card are all behind it; with it off HOME shows a local clock card with the next reminder (Reminders.next).
- Her pink ink (ScreenInk.kt + ScreenInkTest, 4 tests; InkView.kt; CapriService.ink/inkClear; tag draw): port of capri-desktop Ink. The brain composes shape lines (line/arrow/circle/box/path/text on a 0-100 grid), drawn in a non-touchable full-screen overlay for 25 s; "clear your drawing" removes it. Up to 80 shapes, malformed lines dropped.
- Her GIFs (Gifs.kt + GifsTest, 7 tests): port of capri-desktop GifShelf (names, 60 max, 8 MB, GIF89a/87a check, unique names, 45 s rest). Stored in filesDir/gifs; HER GIFS section in the MODS tab (add via picker, send, remove); [[gif:name|random]] tag and "send me a gif" asks; plays in the speech bubble (ImageDecoder/AnimatedImageDrawable, sample-sized); Brain lists saved names in her prompt.
- Watch this with me (Along.kt + AlongTest, 4 tests; CapriService.watchWith/alongTask; Actions tag along): ported from capri-desktop WatchAlong. Looks every 15 s, comments at most every 30 s in one line, remembers her last 8 lines, NOTHING when nothing new, stops after 90 min; only your own words can start it.
- First run (FirstRunActivity.kt + Onboarding.kt, 6 tests), same order as capri-desktop's first-run card (app/FirstRun.cs, Onboarding.cs): hello + pick a brain (ON THIS PHONE / FREE KEY / MY KEY / NO AI + language) > key page, paste and live test (Gemini, Groq, NVIDIA, OpenRouter; OpenAI, Claude, DeepSeek, Mistral, Grok, Ollama) or the local model download in the background > name, vibe (= replyLen), the five desktop looks > voice (free voice or text only, Usual/Bright/Deep, Hear me, mic permission) > overlay/battery/accessibility > extras (watch screen, game comments, wake word) > first job (queued in pref firstJob and sent by the new ACT_SAY once her brain is ready). Shown once when nothing is set up yet (Onboarding.needed); SETUP on HOME has "run again". Her bubble is a polite live region so TalkBack reads it (desktop 'Screen readers hear what she says').
- Lists.kt (+ListsTest, 6 tests): shopping / to-do / plain lists by voice or typing, English and Arabic, pref "lists"; HOME LISTS card (tap = tick off); Guide topic "lists".
- Live translation of story games (Translate.kt + TranslateTest, 8 tests; CapriAccess.storyText; CapriService.translate/trTask; tag translate:on|lang / once|lang / off; Hooks.translate): says "translate" / "ترجم" (target language optional, remembered in pref translateTo, default your own). Every 3 s she reads the whole text boxes and long buttons (choices) of the foreground app, keeps only lines not seen before (Translate.fresh), and asks the brain to translate only story text as "Name: translation" (max 6 lines, NOTHING when none); shown in her bubble. Games with no readable text fall back to a screenshot every 6 s when Her eyes (vision) is on and the brain is not local. Stops after 2 h or 4 failed asks in a row; only your own words start it (like Watch Along). Plain "translate hello to French" still goes to the brain.
- Translation, tools from game-translator research (TranslateToolsTest 8 tests; sources: Translumo / RSTGameTranslation settle-time + similarity threshold + context pieces + exclude regions, GameTranslate text merging + image scale, ML Kit guidance of letters >= 16 px): Settle (translate only when two scans read the same text, so typewriter text finishes first), Lens.merge (lines of one dialogue box -> one paragraph), Fuzzy.dice/find (>= 0.8 letter-pair similarity counts as the same line, in Translate.fresh and the Lens cache), Lens.area + pref translateArea / per-game translateAreas (voice: "translate only the bottom", Mode.AREA) with a 1440 px picture for areas, Ignore list (pref translateIgnore), pref translateSpeed (2/3/5 s) with Lens.nextDelayMs backing off while the screen is unchanged, a 45 s watchdog on a request that never returns plus a try/catch around each pass, a notice after 6 empty scans (FLAG_SECURE games), pref translateOn for the state, a home-screen TRANSLATE card (START/STOP, SETTINGS), and the settings regrouped (BASICS, READING, LOOK, QUALITY, AUTO GAMES, LOG).
- Translation, stronger (TranslateExtras.kt: Glossary + TranslateLog, GlossaryTest 8 tests; Translate.polishPrompt, History.replaceLast; CapriService.offlineOne/polishWithBrain/logTranslation; HANDS settings): pref translateGlossary ("term = translation" lines; the brain prompt gets the ones that appear, the phone translator cuts the text around each term, translates the rest and puts your words in between); pref translatePolish (default on, engine automatic, bar or bubble, non-local brain): the phone's quick translation is shown, then the brain's rewrite replaces the newest block; pref translateLog (120 sentences, shown in settings with copy / clear).
- English -> Arabic focus (ArabicFix in Lens.kt, Lens.pickSource, Translate.styleLine; 3 more LensTest tests): Latin-script text is never language-guessed unless it is 40+ characters and the guess is a language the phone translator has (else the saved source, English by default); the usual pack (source -> your language) is fetched in the background when translating starts (CapriService.preparePack); Arabic output (phone and brain) gets proper punctuation, spacing and no tatweel; pref translateDialect 0 = clear standard Arabic, 1 = Gulf/Iraqi colloquial, used in the brain prompt.
- Translation = Lens (Lens.kt + LensTest, 8 tests; OfflineTranslate.kt; LensView.kt; CapriService.lensPass/offlineLines/showLens; build.gradle.kts adds ML Kit text-recognition-japanese/korean/chinese 16.0.1, translate 17.0.3, language-id 17.0.6; scan stubs libs7-12): the phone reads the screen picture (acc.shotPixels 1100 px) with the Latin/Japanese/Korean/Chinese OCR (reader order from pref translateFrom or the last one that worked), keeps up to 14 worthwhile blocks in reading order, finds each block's language (alphabet, else the language detector), and translates it with ML Kit's offline translator (language pack ~30 MB, one-time download; HANDS > DOWNLOAD LANGUAGE PACKS or the first use). Results are cached per block text (300). Engine pref translateEngine: 0 automatic (accessibility text -> brain, no readable text -> Lens OCR, brain failure -> phone fallback), 1 brain only (old behaviour, picture to a vision brain), 2 phone only. Style pref translateStyle 2 = LensView overlay over the original words (needs Android 11+, hides itself 190 ms while she looks so she does not read her own translation); Kurdish is not offered by ML Kit so the brain handles it. Needs internet once for a pack.
- Translation upgrade (TranslateTest now 13 tests; SubtitleBar.kt; Translate.Context/History/autoApps; CapriService.showSubtitle/trAutoTask; MainActivity TRANSLATE STORY GAMES section): film-style subtitle bar (overlay, no touches, newest block bright, older faded, speaker names coloured, choices marked >) or her bubble; the last 6 shown lines and up to 24 character names go back into each prompt so voice and names stay the same; optional "[original]" and reading aloud; "always translate this game" (pref translateApps, package list; started/stopped by a 4 s watcher, snoozed when you stop it by hand, never for the launcher/systemui/Capri); prefs translateTo, translateStyle, translateSize, translatePos, translateHold, translateBi, translateSpeak.
- Skin flicker fix (Skins.bake, SkinStack.framesLoose/pick, 2 new tests): every sheet is baked on its own, and a sheet the skin did not match (missing strip, other height, other frame count) was skipped, so the original Capri showed between animations. Now a strip of another height is scaled, another frame count is mapped onto her loop, and a whole skin with no strip for an animation shows its idle pose.
- Stronger reminders (RemindTime.kt + RemindTimeTest, 18 tests; Reminders.upcoming/cancel; tags reminders:list and unremind): ideas from capri-desktop Reminders.cs. Tomorrow / tonight / today / weekday / dates (5 December, December 5, 2026-12-05; a past date means next year) / in N days or weeks / half an hour, 12 and 24 hour times, noon, midnight, task before or after the time, Arabic digits and phrases; a date alone rings at 09:00. ReminderAsk tries it first, the old regexes stay as fallback. "what reminders do I have", "cancel the X reminder" / "cancel all my reminders" (prayer ones are never listed or cancelled).
- MY LIBRARY section: lists installed settings mods, skins and companions with ON/WORN marks, REMOVE with confirmation, and "remove everything that is off".
- Version 0.6.0 (the app is still in 0.x); versionCode base 2,000,000 so it installs over the earlier "6" build. Delete GitHub release/tag v6. WhatsNew.VERSION is a plain counter (60).

## New look (glass)
- Ui.kt: Aurora (app background: ground + rose glow top-left + teal glow bottom-right, mono looks use a white wash), glass() cards, BudgetRing. Dash.kt: greeting/date/Hijri/sky colours. Prayer.nextParts (name, time, time left) feeds the home prayer card. MainActivity.dashboard() is the whole new top of HOME (hero with her sprite + status + bond + wake button, prayer card refreshed every 30 s, token ring + reminders, 2x4 shortcuts); the old hero/PLAY WITH HER sections are gone (chess "play for me" moved into TOOLS). section(), tiles, toggle (label + switch row), spin (glass box) and radios (selected row highlighted) restyled. section()'s structure (outer > col > heading) unchanged, so search/jump still work. Release 0.6.

## Prayer asks + budget alert
- Prayer.nextHijri/eventAnswer: days until Ramadan, Eid al-Fitr, Eid al-Adha, Ashura, Hijri new year (Umm al-Qura); iftar/suhoor/imsak words; Prayer.parseConfig + [[prayercfg:city|N / remind|on|off]] (voice settings). Brain.recordUse warns once a day at 90% and 100% of tokenBudget via CapriService.notifier. Release 0.6.

## Usage panel
- Spend.kt: usageFrom (real prompt/completion tokens from the answer), quotaFrom/quotaLine (x-ratelimit-* headers), budgetLine/percentUsed. Brain.complete is now the one place that records use (every provider call: chat, jobs, games, translation), per provider (prefs spendP<i>, quota<i>) and in total (spend); streaming answers are estimated. Brain tab: AI USAGE section with 7-day numbers, provider-reported remaining, own daily budget (pref tokenBudget) with bar, reset.

## Mods UI + one version number
- ModDirectory.explain/whereAfter/fetchPreview, Mods.effects; directory cards show preview.png (3 downloads at a time, sampled to <=900px), kind explanation in Arabic/English, optional AI translation of the English about (button, cached per session). Installed mod cards show "what it does".
- Versioning: the VERSION file at the root holds MAJOR.MINOR.PATCH (0.6.0, the next release after 0.5.44; the app is still in its 0.x test stage); shown without trailing ".0" (0.6, 0.6.1, 0.7). Big update = second number while 0.x, fix = third. The earlier "6" build must be removed from GitHub Releases (tag v6). gradle reads it (versionCode = 2000000 + major*10000 + minor*100 + patch); CI tags the release v<shown version>; pushes with the same version replace that release's files and notes. WhatsNew.VERSION is a plain counter (60 for 0.6). Updater compares dotted numbers, so 0.6 > 0.5.44 and 0.6.1 > 0.6. The What's-new window now shows when the stored number differs from WhatsNew.VERSION (it used to need a bigger one, which the new numbering would have hidden). Release 0.6.

## Prayer reminders
- Prayer.plan (pure, tested) + Reminders.syncPrayer: next two days of prayer reminders (text starts with an invisible U+200B mark so they can be replaced without touching yours); prefs prayerRemind, prayerEarly; re-synced on app open, boot, setting change and every time one fires. They use setAlarmClock like other reminders, so the phone shows its alarm icon. VERSION 14.

## Shard
- Shard.kt (pure, tested): .capri-shard zip (shard.json, settings.json, her/me.md, her/personality.md, mods/<id>.capri-companion) like capri-desktop's; whitelist of settings, key-shaped text scrubbed, entry/size limits, unknown entries ignored. MODS tab > SHARD exports to Downloads; opening a shard from the mod import asks, backs up the current state to filesDir/shards (last 5), then applies. VERSION 13. Desktop's Scanner tags, Night City mode, GIFs in the bubble, 21 more free voice languages not ported (PC-only).

## Prayer
- Prayer.kt (pure, tested against astral reference values): prayer times for 26 cities and 8 methods plus Hanafi Asr, qibla bearing, Hijri date (Umm al-Qura via HijrahDate), phrase parsing EN/AR. Hooked in QuickAsks via [[prayer:ASK]]; settings section in the Mods tab (prefs prayerCity, prayerMethod, prayerHanafi); guide topic "prayer". VERSION 12.

## Guide
- In-app guide gained two topics: "quick" (maths, units, dice, open my <kind>, undo, what did you do) and "companions". Chess tool buttons have content descriptions for screen readers.

## Calc + history
- Calc.kt (pure, tested): sums with precedence/parentheses/^/sqrt, percentages, unit conversion (length, mass, volume, speed, data, time, temperature), coin, dice (dN), random number, "choose between A or B"; English + Arabic + Arabic-Indic digits; hooked in QuickAsks.match after LocalAsks so no brain call. ActionLog.recentAnswer: "what did you do lately" / "وش سويتي" via [[history:now]]. VERSION 11.

## Undo
- Undo.kt: "undo that" / "تراجع" puts back the last torch or music-volume change (inverse recorded before the change, 15 min, 5 deep; pref `undoStack`). Companion free_speed scales her TTS pace. VERSION 10.

## Favourites + sample companions
- Favourites.kt (from capri-desktop Favourites.cs): "open my browser/music/chat/video/maps/mail/notes/camera" picks the most used installed app (counts in pref `favCounts`, fading), else the first installed in default order. Wired in Actions.findApp/openApp. Samples Pip and Bramble in Companions.samples. What's new VERSION 9.

## Companions (from capri-desktop's new Companion Maker)
- Companions.kt: .capri-companion packs (companion.json + personality.md), checks like the desktop's, 5 templates, wake names, greetings by hour, zip pack/unpack. Worn one replaces her personality in Brain.system (safety lines kept), adds wake names (Listen.extra) and greetings. UI: Mods tab > COMPANIONS (wear/remove/save to Downloads/make). Mod browser lists companions. Art/drawing part of the desktop maker is not ported (sprite stays Capri). Other new desktop work (Holocall poses, Night City mode, Windows installer/mic/reminder fixes) is desktop-only.
- What's new: VERSION 8.

## Chess screen redesign + CI fix
- ChessActivity relaid out: header (back, level chip, side chip), Capri card (face, level, captured, speech), rounded eval bar, board with rounded corners/check glow/coordinates, "you" bar with captured pieces and material lead, colour-changing status pill, scrolling move strip with opening name, 5 big tool buttons (NEW/UNDO/REDO/HINT/PLAY), REVIEW/EXPLAIN/MORE. MORE: voice, comments, auto, board look, flip board, copy PGN, FEN, resign, draw.
- ChessLook.kt (pure): 5 board themes (Neon, Classic, Wood, Ice, Midnight) with contrast tests, and Captured (lost pieces, material lead). Pref `chessBoard`.
- CI: `promotionTakesTheExtraTap` was flaky because the engine sometimes plays Kb2 before promoting (both win). The test now uses a position where a8=Q is mate in one and prints full diagnostics on failure.
- What's new: VERSION 7.

## Graphics and settings
- perch/laydown clips (and their talk/music/sleep variants) rebuilt as 60 frames at 30 fps like the desktop; sprite cache enlarged (smaller on low-RAM phones).
- New settings under HER TONE: reply length (Short/Normal/Long/No limit), chat memory (8/20/32 messages), bubble time (Quick/Normal/Long). Logic in Limits.kt (tested).

## Newest: full audit pass

- All 96 unit tests that run without Android pass together; every source file compiles against a real android.jar (API 34), the only errors left are the third-party libraries and the Gradle-generated `R`.
- Manifest checked: every declared class exists, every component class is declared, every permission the code uses is declared. All `R.*` and `@res` references resolve. All 30 sprite sheets in sprites.json fit their frame grid, every asset path used in code exists, intros have their frames.
- Fixed: the short full-screen effects (startup glitch, cinematic intros, tendrils) could stay on screen if the service was stopped while one played; stopping her now sweeps them (`Leftovers`).
- Checked and fine: pref defaults are consistent, foreground-service types match the manifest, page and file text is never run through the safety-line check or the stop/status shortcut (only what the user types or says).

## Newest: the pill and the startup glitch, like the desktop

- **The tap pill is redrawn from capri-desktop's TalkPill (Talk.cs):** a black plate with cut corners, a soft glow, faint scan lines and a pink-to-cyan neon edge; left half a pencil with **TYPE**, right half the five-bar wave with **TALK**, a slanted seam between them, the pressed half washed cyan. It glitches in for four frames (slivers of the edge torn loose, the plate sliced sideways). Pencil opens the chat bar, wave starts listening.
- A tap now also makes her glitch or grin, like the desktop's click.
- **Startup glitch:** crimson tendrils tear out from behind her every time she starts, different each time (Tendrils.kt). Switch: HER > "Glitch in when she starts".
- The token line (HOME) and the new check-ins are in the previous round; they only show once this update is on GitHub and built.

## Newest: talk to her while she works

- While she is on a phone job or playing a game, a plain "stop" / "وقف" / "كافي" stops it at once, and "how's it going" / "وين وصلتي" / "وش تسوين" is answered from the last step and how long it has run, with no model call (Asides.kt, ported from the desktop and trimmed). Anything else goes to the brain as before.

## Newest: ported from capri-desktop (safety, check-ins, stopwatch, usage)

- **Safety line (Crisis.kt).** If you say you want to hurt yourself (English or Arabic, including Gulf phrasing), she answers herself with one short, warm, fixed line instead of the model: a well-known free number where one exists (US/CA 988, UK/IE 116 123, AU 13 11 14, NZ 1737) and findahelpline.com everywhere else, nothing guessed. Games and jokes ("kill myself in minecraft", "ابي اموت من الضحك") are not taken for real. Repeats at most once every 10 minutes.
- **Check-ins (Care.kt)** now match the desktop's: water, stretch, rest your eyes, bedtime (once per night), meals (noon windows), game break (a known game app in front for a long time) and bored (when you haven't talked to her). Timers start when you start using the phone and start over after 10 minutes away. Fixed canned lines in both languages, so they cost nothing. Switches and sliders under HER > LOOKING AFTER YOU.
- **Stopwatch.** "start the stopwatch / stop / how long", Arabic "شغل ساعة التوقيت / وقف". Survives restarts.
- **Usage line on HOME.** Her asks and approximate tokens for today and the last 7 days (an estimate of 4 characters per token, cloud brains only).
- The compile scan now runs against a real android.jar (API 34): remaining errors are only the libraries and the Gradle-generated `R`, none in new code.

## Newest: stacking skins from capri-desktop

- Import a `.capri-skin` (a zip with skin.json and PNG strips named like her animations) from MODS > "Import a mod, look or skin". Several skins **stack**: the bottom one is drawn whole, an accessory skin (`"accessory": true`, like cat ears or a hat) goes on top of whatever is under it. The list shows each skin's place in the stack ([1], [2]...). Tap a skin to turn it on or off (on puts it on top), hold it to remove it. Restart her to see changes.
- A strip is used only when it is exactly as tall as her frame (384 px) and a whole number of 116 px frames wide, with the same number of frames as her own strip; anything else is skipped. The strips are drawn onto her sheets once when a sheet loads, before her colours, so there is no extra cost while she animates and hair-coloured parts follow My Colors. Data only: only skin.json and plain PNG strips are read; folders, odd names and oversized files are refused (SkinStack.kt, Skins.kt, unit tested).
- Not done from the desktop spec: skins with a different number of frames than hers, moves of their own, per-strip speeds, and `_flipped` strips (she mirrors the normal strip).

## Newest: tap her and the pencil and voice pill appears (like capri-desktop)

- On the desktop app, clicking her shows a small dark pill with a pencil (write to her) and a sound wave (talk to her). Here, tapping her opened the type bar at once. Now a pill appears under her (above her near the bottom of the screen) with the same two icons in the same cyan on dark, drawn in code (CapriPill.kt). Pencil opens the type bar, wave starts listening. Tap her again, tap outside, or wait 7 seconds to close it. HER LOOK > "Tap her to get the pencil and voice pill": turn it off to get the type bar at once like before.
- Checked skins: the app already imports the desktop's ".capri" looks (CustomLook) and has mods. Desktop's stacking accessory skins (a cat-ears layer on top of an outfit) are not here yet.

## Newest: no more merge conflicts when uploading

- CI no longer commits the refreshed README back to GitHub (that made GitSync report merge conflicts on every upload). The README is refreshed inside the zip instead. The zip now has the project files at its root (no extra "proj" folder).

## Newest: native tool calls (experimental) and a first slice out of CapriService

- **Native tool calls**, off by default (HOME > MODE): the request carries one function, act(name, arg), and the provider returns her actions as structured data instead of her writing [[open:spotify]] in the middle of a sentence. Each call is converted back into the same tag, so permissions, confirmations and the 6-per-reply cap are the same code as before. Settings and system names (security, set, chaos, dictate) are never offered to a model, and an argument can't break out of its tag. If a provider answers 400 to tools, that provider falls back to the normal way by itself for the rest of the session. Only your own chat uses it (the game player and background lookups do not), and the answer then appears at once instead of streaming. ToolCalls.kt.
- **CapriService, first slice:** the bubble's page splitting moved to BubbleText.kt (unit tested). The rest of the 2900 lines is left alone on purpose: it shares state, and moving it without building on a device risks breaking her.

## Newest: sturdier action tags (Tags.kt)

- The actions inside her replies ([[open:spotify]] and the rest) were read with a strict pattern that broke when a model wrote a space around the colon, a full-width colon, or a "]" inside the argument (a link with [1] in it). All of those now work.
- **Safety cap:** at most 6 different tags are acted on in one reply, and the same tag with the same argument only once. A web page, a message or a screenshot that tricks her into printing fifty actions now does almost nothing. The existing Guarded and Lockdown rules apply on top, as before.

## Newest: her answer appears while it is being written (streaming)

- **Before:** she waited for the whole answer, up to two minutes on a slow server, showing only a blinking cursor, and then typed it out.
- **Now:** chat answers are requested as a stream (Sse.kt). The bubble shows the words as they arrive (tags like [[open:...]] and thinking blocks are hidden while they arrive), and when the full answer lands the text stays on screen instead of being typed again. The actions and the voice still start when the answer is complete, so nothing changes about what she does, only how soon you see it. A server that ignores streaming answers in one piece as before. Only your own chat messages stream; jobs, the game player and background lookups do not.

## Newest: sturdier brains (ProviderHealth)

- She now remembers which brain failed lately. A provider that just failed (busy 503, network, rate limit) is tried last for 30 s, then 2 min, then 5 min while it keeps failing (a refused key or no credits: 10 min), and goes back to the front the moment it answers once. A brain that is already known to be struggling is not retried with waits, so a dead provider no longer costs every message 5 seconds. Nothing is dropped: if every brain is cooling, the order stays as you set it. Works for chat and for the game player (both go through Brain.complete).

## Newest: more of capri-desktop: cinematic intros and Simple settings

- **Cinematic start-up intros** from capri-desktop's `assets/intros`: "Peek" (20 frames) and "Up close" (22 frames), full screen, touches pass through. Picked in HER LOOK > Intro style (Random, Peek, Up close, Glitch-in, None). The cinematic ones play at most once every 6 hours, so restarting her is never annoying; otherwise the old glitch-in plays (IntroPlan, unit tested). About 1.3 MB of frames, downsized to 768x432.
- **Simple settings** (HOME > MODE): hides the advanced sections (voice engines, cloud voices, ears, mods, tone, library, commands, tools, watching, extras, personality, data, credits...) like desktop's Simple and Advanced settings. One switch brings them back.
- Checked her clips against desktop's sprite folder: every clip desktop has is already here (the flipped ones are mirrors).

## Newest: audit pass

- Checked network timeouts, notification and alarm flags, receivers, cleanup on shutdown, foreground service types, chess draw rules, the update check and the browser. Nearly everything was already sound.
- Fixed: the Gemini voice list and the ElevenLabs voice list had no read timeout (a stalled server could hang that screen forever); "wake my PC" now asks first when it comes from a model reply instead of your own words.

## Newest: busy servers (HTTP 503) no longer break her or the game

- **Seen on a phone:** while playing, Gemini answered HTTP 503 "This model is currently experiencing high demand", she showed the whole JSON in her bubble and the game stopped ("ضاعت مني اللعبة").
- **Retry:** a busy answer (408, 429, 500, 502, 503, 504, 529) is retried twice after 1.5 s and 4 s. If it is still busy and the provider is Gemini, a lighter sibling is tried once (Pro, then Flash, then Flash-Lite) without changing your saved model. Her old "fix the model name" step is no longer triggered by a busy server (it could have swapped your model for nothing).
- **Short messages:** every error she shows or says is now one short line in your language (ApiErrors.kt), never JSON: busy, no internet, too slow, key refused, out of credits, rate limited.
- **The game keeps going:** if the model fails during a game she keeps roaming on her own, waits a little, and asks again; she only stops after 8 failures in a row.
- **Fewer model calls in matches:** while just roaming in a match she now roams twice by herself between each look at the model (about a third of the calls, so fewer busy errors and quicker movement). Storm, elimination and a stuck player still bring the model back at once.

## Newest: fix for the build that stopped at checkDebugAarMetadata

- **Fix:** the build failed because ML Kit (added for reading game screens) brings AndroidX libraries, and gradle.properties had android.useAndroidX=false. It is now true. The app itself uses no support-library code, so nothing else changes.

## Newest: compared with capri-desktop and CapriCore again

- **"Why is my phone slow?"** (also "ليش جوالي بطيء"): she reads free memory, free storage, battery, temperature, battery saver and thermal state on the phone and says what is wrong and what to do (PhoneHealth.kt). Nothing is sent anywhere. (Desktop got "why slow?" and a CPU/RAM panel.)
- **Wake my PC** ("wake my PC", "شغل الكمبيوتر"): sends a Wake-on-LAN magic packet over the Wi-Fi. Paste the PC's MAC in MORE > Wake my PC (WakeOnLan.kt). The PC needs Wake-on-LAN on in its BIOS and network card. (Desktop's Capri Remote does the same.)
- **Budgeted memory recall** (idea from CapriCore's tagged memory): when her notes grow past about 1500 characters, the prompt gets all pinned notes plus the ones that share words with what you just said, instead of everything (Memory.recall). Small lists are unchanged.
- Already in the app and left as is: rate-limit vs no-credits messages, custom OpenAI-compatible provider, "open my browser", Deezer and YouTube Music.

## Newest: Fortnite reads which screen it is, mode tile, mode line on HOME

- **Fortnite / shooters:** the phone now tells which screen it is on from the words it reads (lobby, searching or loading, battle bus, in the match, eliminated, victory) (GameScreens.kt). It waits out loading and searching by itself (no model call, up to about a minute), presses "Return to lobby" / "Leave match" after elimination or a win (never Spectate, never a line with a price), and gives the model the screen name. The Fortnite skill now mentions it and suggests Zero Build for a first match. Still no aiming or shooting at players.
- **Quick Settings tile "Capri: mode":** shows the current mode and moves to the next one on every tap.
- **HOME** shows the current mode (and "automatic" when she switched it herself).

## Newest: automatic modes, driving and meeting modes

- **Two new modes:** DRIVING (hands-free: she talks aloud, wake word and conversation on, no wandering, no pop-ins) and MEETING (completely silent and still). Say "driving mode" or "وضع الاجتماع".
- **Automatic modes** (switch on HOME > MODE, off by default): once a minute she checks the app in front, the battery and the clock. Maps/Waze/Careem open gives Driving; Zoom/Meet/Teams/Classroom gives Meeting; battery 15% or lower and not charging gives Battery saver; 23:00 to 06:00 gives Night. When that ends she puts back the mode you were in. A mode you pick by hand is never overridden, and Game/Meeting/Driving are not replaced by Night or Battery saver. Decision logic is AutoModes.kt (unit tested).

## Newest: she reads the game screen, stronger Fortnite, README updates itself

- **Fix:** the CI test run failed on one test (PerchClipsTest) because the sprite list file had been rewritten in a different layout; restored, and the new clips are now checked by that test too.
- **Reads the words on a game's screen** on the phone (Google ML Kit, English letters; the model ships in the app, nothing is sent). The game player now (1) presses obvious safe buttons itself before asking the model: Continue, Play again, Skip, Ready, Start, Play, Claim, Collect, Close... never on a screen or line that looks like a store, a price, an ad, a login or an install; a label pressed 3 times in a row without the model being asked is dropped; (2) gives the model the list of words with their pixel positions, and lets it press a button by name: {"t":"text","text":"READY"}; (3) warns the model when much of the screen is storm purple. Two switches in GAMES: read words, press safe buttons herself.
- **Roaming no longer pushes into walls:** when the screen does not change, she sidesteps, jumps and turns (alternating sides).
- **Fortnite skill rewritten:** lobby and popups, where to land, loot priority, the storm and the circle, getting unstuck, what to say after elimination. The skill budget in the prompt was raised from 2600 to 6000 characters (a longer skill would have been dropped entirely).
- She still does not aim at or shoot other players: that is automated aiming, against Epic's rules and a ban risk for the account.
- **README updates itself:** tools/update_readme.py rewrites the version/counts/skill-pack block and the list of new source files on every push to main (committed back as "[skip ci]"), and the GitHub Release text is the newest CHANGELOG section. Nobody has to edit the README for an update.

## Before: music apps, scam check, louder voice, talking on the ledge

- **Play in a named app:** "play Blinding Lights on Anghami / Spotify / Deezer / YouTube Music / Apple Music / SoundCloud / YouTube" and the Arabic forms ("شغل كاظم الساهر على انغامي"). Opens the app's own search, or its website if the app is not installed. New MUSIC setting picks the app used when you do not name one (from capri-desktop 0.9.7, plus Anghami).
- **Scam check:** share a message from WhatsApp/SMS/Telegram to Capri, or ask "is this a scam: ..." / "هل هذي رسالة نصب: ...". Runs on the phone, Arabic and English: fake brand links, shortened/IP/punycode links, requests for codes or card details, prizes, threats, fees and recharge cards, "my new number", delivery tricks, APK links. Real OTP messages that say "never share" are left alone.
- **Voice up to 200%** (CapriCore 1.2.2): the volume slider now goes to 200; above 100 uses Android's loudness enhancer.
- **She talks while perched or lying down:** perch_talk and laydown_talk from the desktop art (she no longer stands up to speak), the glitchy blink when lying, and clips carry on from the same frame when she starts or stops talking.
- **HOME:** she reacts differently to each poke (squash and hop with hearts, grin, glitch, bounce with notes) and blinks; new quick chips for scam check and music; tiles split into PLAY WITH HER and TOOLS AND FIXES.
- 28 new unit tests (MusicAppsTest, ScamCheckTest, VoiceGainTest). Still not built with Gradle or run on a device here.

## Before: Fortnite and survival games

- **Fortnite skill pack** (lobby, bus, landing, looting, staying in the circle, leaving after elimination). It never aims at or shoots players: automated aiming is cheating and risks a ban.
- **Control layout memory:** she finds your on-screen stick, camera area, jump and pickup buttons once and remembers them per game.
- **Roam mode:** in survival games, while nothing needs a decision she walks, sweeps the camera, jumps and picks up loot by herself for ~6 s at a time without waiting for the model, then looks again.

## Before: tidier settings and a new look

- **Tabs reorganised (7):** HOME, BRAIN, VOICE, **HER** (character, mods, look, colours, tone, life), **GAMES** (new: playing for you, fast eyes, game minutes, clip recording, Claude Code link), HANDS, MORE. The old "BEHAVIOR" tab was split because it mixed everything.
- "Looking after you" (water, stretch, late-night, doomscroll guard, battery) is its own folded section.
- **New look:** rounded cards instead of the red edge bar, rounded buttons and tiles, cyan section titles with a fold marker, a pill highlight on the active tab, a cleaner header.

## Before: fast eyes for games

- When she starts a game she asks Android's screen-capture permission once and then **watches the game live (20-60 frames a second)** instead of one screenshot a second. Her local rules react to what is happening now. Frames stay in memory, never saved or sent; the capture stops when she stops playing. Switch off with pref `fastEyes`.

## Before: she plays games better

Techniques taken from recent game-agent research ([PORTAL](https://arxiv.org/abs/2503.13356), [GameSense](https://arxiv.org/abs/2503.21263), Set-of-Mark prompting):
- **Grid on the screenshot** (cells A1, B1 ...): the model points at a cell instead of guessing pixels, so taps land where they should.
- **Real buttons list** from the accessibility tree is sent with every look, so menus are tapped by their actual position.
- **Stuck detection:** if the screen doesn't change after her actions, she is told and must try something else.
- **Fast policies:** for quick games the model writes small rules ("tap the lowest dark tile", "hold fire while a red patch is visible", "push the stick toward the target") and the phone runs them locally several times a second without asking the model, then reports what happened so she can improve the rules. Limit: Android allows about one screenshot per second, so conditions refresh at ~1 Hz; blind rules (spam a button) run faster.

## Before: the desktop's perch, for real

- She now moves like the PC version: walks to the bottom edge and **arrives** onto it, sits with her legs hanging, blinks (sometimes with a glitch), now and then glitches, **lies back along the ledge and naps**, sits up, and **leaves** with the proper leave clip. Music makes her sway on the ledge (perch_music).
- **Smaller APK (~40 MB less):** the Stockfish 16 network is no longer bundled; it downloads once in the background (Stockfish 11 plays until it is there).
- **Explore while I'm away:** menu item or "I'm away": she scrolls the open page and comments, stops when you tap her, the screen turns off or after 10 minutes.
- **Game skill packs** (`.capri-skill`, the desktop's format): six built in (runners, match-3, 2048, tower defense, idle/clicker, action/shooters) and you can import more in HER LIBRARY. She reads the ones that fit when she plays.
- **Library takes more:** `.docx` and `.html` files besides text.
- **Daily briefing:** "ملخص اليوم" / "briefing": weather for your city (set in Settings), today's reminders, and the top news, told in her words.
- **Deep thinking** toggle: she reasons harder on maths, code and decisions.
- **She researches by herself:** when she isn't sure (news, prices, scores, anything that may have changed) she searches the web, reads the results and the top page, and answers from them. "ابحثلي عن ..." / "search for ..." does it directly. Switch off in Settings.
- **Her own browser** (tile "HER BROWSER", or "open the browser", "go to example.com"): sites and searches, plus SUM UP / ASK CAPRI so she reads the page for you.
- **Chained jobs:** "open Spotify and search for X and play it" / "افتح يوتيوب وابحث عن ... وشغل اول نتيجة" run as one job.
- **She plays games for you:** "العبلي فورت نايت" / "play fortnite for me" opens the game and plays it: screenshot, decide, real multi-finger touches (joystick + fire button at once), repeat. She remembers each game's controls, never taps anything that looks like buying, stops when you tap her chip. Needs a brain that can see (Gemini etc.); good at puzzles, runners, idle and turn-based games, slow at twitch shooters.
- **She sits on other apps:** on the top edges of toolbars, cards, pictures and list rows in the app you have open (accessibility), and falls off when you scroll or switch app. Menu: "Sit on this screen".
- **Claude Code link (Husk mode):** Claude Code (in Termux on the phone, or on a PC on your Wi-Fi) reports its hooks to a tiny local server; she reacts to prompts, tools, notifications and when it finishes, and answers "what is Claude doing?". One-line setup is copied from Settings; `tools/capri-husk.sh`. She only watches.
- **Game clips:** keeps your last ~30 s of screen in small pieces; "clip that" / "سجلي المقطع" joins them into Movies/Capri. Asks Android's recording permission once.
- **Her chair emote** from the desktop (Qewiw's drawings): menu "Chair" or say "chair"/"كرسي"; tap it to close. 151 small WebP frames (~1.8 MB, `tools/make_chair.py`).
- **Shake her** and she gets dizzy and glitches. **Headphones** in/out, **unplugging the charger** and the first charge get a reaction.
- **Hanging:** she climbs to the top edge, dangles by her hands, then drops with real gravity. **PARTY** mode now mixes dance bursts, hanging, teleports and walks; new **NIGHT** mode (ledge, quiet, early naps).
- New mode **LEDGE**: she mostly sits and lies on the edge. Mode icons are plain glyphs now, no emoji.
- New sheets (from capri-desktop, `tools/add_pc_clips.py`): perch_arrive, perch_leave, perch_glitch, perch_blink_glitch, perch_music, idle_blink_glitch, laydown, laydown_blink, laydown_glitch, laydown_leave.

## Before that
- **More brains:** 11 new providers, added at the end of the list so saved settings keep working: Zhipu GLM, GitHub Models, SiliconFlow (free tiers), Perplexity, Moonshot Kimi, Qwen, Cohere, DeepInfra, Hyperbolic, plus Ollama and LM Studio under OWN SERVER (DeepSeek, Mistral, OpenAI, Claude, Grok, Together, Fireworks, SambaNova, Hugging Face, Gemini, Groq, NVIDIA, OpenRouter, Cerebras were already there: 27 in all).
- **Room camera:** the CAMERA button in her room shows your real room behind her, like the Room in the official Android app (no ARCore plane tracking). Asks for the camera permission only when you press it.
- **Angular look:** panels, inputs and chips use the desktop's sharp-cornered style instead of pills.
- **Back to her identity (cyberpunk, not a kids' app):** her room is now a rain-lit night-city apartment (skyline window, flickering CAPRI neon, terminal, cables, scanlines, data bits) instead of the pastel one; removed the emoji from menus, modes, chess chips, room buttons; lines are in her teasing-gremlin voice ("Hands. Watch the hands."); little pixel lights instead of sparkles.
- **MAINFRAME band on Home** (BRAIN / VOICE / CAPRI) like the desktop control panel.
- **KEYS:** long-press the launcher icon for Talk, Chess, Quiet, Type; three new Quick Settings tiles (Capri: talk / quiet / chess) next to the existing one; notification buttons stay.
- New tone: ROMANTIC (next to Capri, Calm, Pro, Wild).
- **"Accessibility currently unavailable":** Android marks the service dead after it is killed and ignores the switch. Capri now revives it herself (watchdog every 30 s, and a FIX ACCESSIBILITY tile) once she has the one-time permission `WRITE_SECURE_SETTINGS` (`adb shell pm grant app.capri.mobile android.permission.WRITE_SECURE_SETTINGS`, or the ROOT button). Without it she tries the older component-toggle trick.
- **Green mic dot:** the wake word keeps the mic open. It now listens only for N minutes (default 3, setting in the voice section, 0 = always) after you last touched or talked to her, so the dot is off the rest of the time. Companion mode turns the wake word on; switch mode or the toggle to stop it.
- **Looks:** little drifting lights around Capri that grow with the bond level.
- **Stockfish 16 with its neural network (NNUE)** on 64-bit phones, about 300 Elo above Stockfish 11. The 40 MB network is downloaded by the CI build (or `tools/get_net.sh` for local builds), ships inside the app and is verified on first use; if anything is wrong she silently uses Stockfish 11. APK is about 40 MB bigger.
- **Chess pilot never gives up mid-game:** when it loses track it re-reads the board from the pieces it learned and keeps trying (it used to stop and wait for you). A stuck move is retried instead of stopping. Capri steps off the board while playing instead of flickering.
- **Chess stuck on "thinking":** a second screenshot right after the first is refused by Android; the pilot treated that as "the board changed" and re-thought forever. It now retries the screenshot, and after 4 tries acts on the first look. Capri also no longer vanishes at every screenshot: she hides only when she is actually on the board, so she stays draggable.
- **Chess without words:** HOME tab has CHESS: PLAY FOR ME (starts the auto-player directly) and CHESS CHECK (tests overlay permission, accessibility, screenshot, board reading, engine, and names the broken step). The safety question no longer blocks the start.
- **In-app chess board:** pieces slide to their square (captured ones fade), drag and drop with your finger, soft shadows, richer colours, a haptic tick on every move, and she reacts when you take her piece or she takes yours.
- **"Play instead of me":** «العب مكاني» (and variants) now starts the auto-player; before it fell through to the chat model.
- **Play chess for me:** a live chip at the top of the screen shows what she is doing (looking for the board, board found, thinking, playing e2e4, waiting for their move; tap it to stop). If no board is visible she tells you after 4 seconds instead of staying silent. The safety question is asked only once, not every time (it used to expire unanswered, which looked like she did nothing).
- **Home:** greeting by time of day, day streak, her rotating thoughts, a box to talk to her straight from the app, one-tap phrases, sections fade in.
- **Her room:** wallpaper, curtains that sway, sunbeam/moonlight, desk with a flickering screen, cushion, neon heart (bond 2+), floating dust, vignette.

## Latest round
- **Modes:** seven one-tap modes (Normal, Quiet, Game, Study, Battery saver, Companion, Party), by voice («وضع الدراسة» / "study mode") or from the HOME tab or her menu.
- **One voice:** the ONE VOICE switch makes every language use the same cloud voice (Gemini, ElevenLabs or OpenAI).
- **Her room:** a scene that follows the real time of day and grows with the bond (rug, plant, lamp, shelf, string lights, poster). Pet, snack, play, dance, sit, sleep.
- **Perch:** she sometimes walks to the bottom of the screen and sits with her legs hanging over the edge (the desktop's perch art).
- **Specialists:** coder, writer, translator, maths, tutor and planner briefs for the matching questions; ordinary chat is untouched.
- **Guide, Security Center, encrypted library, safer action log, https-only for public addresses.**
- **Stockfish 11** built in (NDK), with the old engine as fallback. "Play chess for me" works in any word order.
- **Notes manager:** search, pin (★ she never forgets), edit and delete what she remembers (MORE tab).
- **Fish Audio** added as a voice engine and as an ONE VOICE option; docs/PARITY.md compares us with the two reference projects.
- Build fix: removed `abiFilters` (it clashes with the per-ABI APK split).

## Earlier
## Troubleshooting: "no such app" / scrolling videos does nothing

Android 11+ hides installed apps. Capri now asks for the installed-apps permission and also tries well-known package names, but on Xiaomi/POCO/HyperOS, Oppo and some Samsung phones you may have to allow it once: Settings > Apps > Capri > Permissions > Installed apps (or "Get installed apps") > Allow. The report in the app shows how many apps Capri can see.


## New in this update

- **More games with her:** Connect four, tic-tac-toe (she never loses on Hard) and rock-paper-scissors, next to chess. Say "play connect four", «نلعب اكس او», «العب حجر ورقة مقص».
- **Works with no AI at all:** «كم الساعة»، «اي يوم اليوم» (with the Hijri date), «كم البطارية», «شغل الكشاف», «ارفع الصوت», «مؤقت 5 دقايق», «صحيني الساعة 6», and the English versions.
- **Reminders that ring** (see above), a tidier Voice tab with a one-button offline setup, voice layers, and a fix for "no such app".

- **New look:** a bottom navigation bar, sections you can fold (tap a title; advanced ones start folded), tap-tiles for chess / games / test voice / test hands, an AWAKE / ASLEEP badge, and a setup checklist that also checks notifications and whether she can see your apps.
- **Mainframe look:** flat sections with the red rule and yellow `TITLE >` labels, pill buttons with cyan edges, a neon frame around every screen, and colour-set cards (Bubblegum, Cyber Cyan, Royal, Toxic) like the desktop mod cards.
- **Mini music player** like the desktop's (title, artist, progress, prev / play / next) while music plays; needs notification access. A **glitch-in intro** when she wakes up. A **search box** (the magnifier at the top) that finds any setting and jumps to it. Both can be switched off in Behavior.
- **Mods, rebuilt:** a gallery of mod cards (built in: Bubblegum, Cyber Cyan, Royal, Toxic, Robo Capri, Gulf Gremlin, Study Buddy, Business Mode) plus your own `.json` mods. One tap turns a mod on, one tap puts your old settings back. Colours, a few personality lines, nickname, tone and voice effects are all supported, and mods are data only (see [docs/MODS.md](docs/MODS.md)). A **WHO SHE IS** card describes her and shows your bond with her.
- **Smaller download:** the release now has `-arm64` and `-arm32` APKs (instead of one huge file with every CPU type), and her animation images are compressed with no quality loss.

## Chess commentary (new)
Capri now comments while you play chess, like CapriCore's chess skill: game start, captures, check, castling,
promotion, checkmate, draws, and short remarks about the opening / queen / endgame. Lines never repeat until the pool is used.
On the chess screen: **COMMENTS** picks which events she reacts to, **VOICE** makes the pet speak them aloud (needs the pet running).
Code: `ChessReactions.kt` (pure logic, tested in `ChessReactionsTest`).

## Pet motion polish (new)
Soft ground shadow, slow breathing, squash-and-stretch on landings and pets, a lean while she walks, a "!" when you pick her up,
new emotes (star / surprise / question / angry) and a Sparkle item in her menu. Chess shows captured pieces and the material lead.

Her AI brain can now float reactions (heart, star, surprise, question, angry) with the [[emote:x]] tag.

## Safety pass (new)
- She never types into a password box (`typeText` refuses), whoever asks.
- "Submit" is allowed for an explicit send/post/reply goal; a search goal may only submit a search box, not a chat or comment box.
- **WHAT SHE DID** (More tab): a log of every phone action she takes. What she types or copies is never stored in it.
- Signing key: releases are signed with `capri.keystore`; set `CAPRI_KEYSTORE_FILE` / `CAPRI_KEYSTORE_PASSWORD` / `CAPRI_KEY_PASSWORD` in CI for your own key (changing it later means users must reinstall once).

## Listening fix + new features
- **Mic / wake word**: pauses up to ~2s no longer cut you off; she shows what she hears live; real error messages (no internet, mic busy, language not installed...) instead of "didn't catch that"; automatic quiet retry when the recogniser is busy; wake word answers as soon as she hears her name and you pause (no waiting for the end of the sentence); falls back from offline to normal recognition if the offline language isn't installed.
- **Privacy shield** (Settings > Tools): card numbers, emails, phone numbers and codes are hidden from screen text before it goes to an online model.
- **Your own commands** (More tab): `phrase => answer [[tags]]`, with `{x}` placeholders. Runs instantly, no AI.
- **Plan first**: bigger phone jobs show a short plan and wait for your yes.
- Not built yet from the review: model router, offline queue, multi-agent, knowledge base, sync, widgets, plugin API.

## More from the review (new)
- **Fast brain** (Brain tab): short, simple chat goes to a quick provider; harder or longer questions and anything with a picture stay with the main brain. The job brain already existed.
- **Offline queue**: a message that fails for lack of internet is kept (up to 5) and sent when the connection is back.
- **Her library** (More tab): add .txt/.md files; the best matching passages go along with your question. Stored on the phone only.
- **Home-screen widget** (Capri): awake/asleep and waiting reminders; tap opens her.
- **Plugin API** (off by default, switch on in More): `adb shell am broadcast -n app.capri.mobile/.PluginReceiver -a app.capri.mobile.PLUGIN --es cmd say --es text "Hello"` (cmd `say` or `ask`). Works with Tasker/MacroDroid.
- Still not built: multi-agent review, cloud sync (use COPY MY SETTINGS), a visual skills studio.

## Auto brain + review fixes
- **Auto-pick brain** (Brain tab, on by default): code/maths, writing/translation, long text, pictures and quick chat each go to the best provider you have set up; the main brain is kept when it already fits. Offline stays offline. Short-chat "fast brain" still overrides if you set one.
- Bigger jobs: plan -> a second reviewer pass warns about risky steps -> your yes. Planner/reviewer calls are not saved in chat history.
- Backup file save/load (More tab) and one-tap command templates.
- Fixes from an independent code review: network-state permission (offline queue), validated-network check, wake word must open the sentence, mic mute no longer sticks, stale recogniser callbacks ignored, privacy shield no longer eats dates/timestamps (cards need a valid Luhn check), backups can't switch on the plugin API.

## Chess like CapriCore (new)
- **Real engine**: iterative deepening with a clock, transposition table, killer moves, check extensions, quiescence and a smarter evaluation. Levels: Easy / Medium / Hard / **Master** (thinks up to 6 s). Tested on mate-in-1, hanging queen and fork positions.
- **HINT** (arrow + best line in algebraic notation), **PLAY FOR ME** (she plays your move), **AUTO** (she plays your side every turn), live **eval bar**, last moves in notation, **FEN** copy/paste (take a position from chess.com or Lichess and play on from it).
- She **judges your moves** (blunder / mistake, and "mate in N" warnings) when she has searched properly. Toggle under COMMENTS.
- **Board on your screen**: say "what's the best move" while a chess app is open: she screenshots, a vision model reads the board as FEN, her engine finds the best move. Needs accessibility on and an online brain that sees images. A screenshot is read by an AI, so it can misread a piece: she says so, and you can paste the FEN on her chess screen to be sure. She does not tap the moves for you on other apps.

## Playing inside other chess apps (new)
Say **"play chess for me"** (or العبي عني) with a chess app open, **"coach me"** to only get pointers, **"stop chess"** to end it.
- She finds the board by its checkerboard pattern and reads which squares hold white or black pieces **from your screenshot, on the phone, with no AI and no network** (`BoardVision.kt`, tested on synthetic screenshots: both orientations, different board colours, move dots, highlighted squares).
- She follows the game from the opening position by working out which legal move explains each change (`ChessTracker`), also when the opponent replied between two looks. A game already under way needs an online vision brain once, to read its position.
- Her engine (`Engine`) picks the move; in play mode she taps the piece and the square (promotion: taps the destination again for the queen); in coach mode she slides her pointer to the from/to squares and says the move.
- Needs Android 11+ and her accessibility access. It stops itself if it loses the board or a move does not go through.
- **Fair play:** use it for practice, bots, or games where engine help is allowed. Using it in rated games against people breaks chess.com / Lichess rules and can get the account banned. She asks you to confirm before she starts playing.
- Not tested on a real device or real chess apps: piece themes, board borders, pop-ups and animations differ, so expect to tune thresholds in `BoardVision.kt` after trying it.

### Chess pilot hardening
- Move dots (even large ones), last-move tint, check glow, board frames, blur/noise, fractional cell sizes, small boards and four board colour themes are covered by tests (`BoardVisionRealisticTest`).
- `ChessPilotE2ETest` runs the whole loop against a pretend chess app (draws screenshots, accepts taps, has an engine opponent): she plays White and Black, follows a flipped board, handles promotion (extra tap), coach mode taps nothing, stops politely when the board is gone or a game under way can't be read.
- Before every tap she takes a fresh screenshot and checks the board is exactly where and how it was; one automatic re-read if she gets lost; stops after 10 idle minutes or when a move won't go through.

## Chess: full rules, a much stronger engine, sturdier pilot
- Rules: castling rights, en passant (with the pinned-pawn case), underpromotion, stalemate, insufficient material (incl. same-colour bishops), 50-move rule, threefold repetition, FEN half-move clock. Verified against the standard perft counts (6 positions) with both the rules code and the fast search board.
- Engine: new mutable board, PVS, transposition table, null-move, late-move reductions, killers/history, tapered evaluation (piece-square tables, mobility, pawn structure, king shelter, mop-up), repetition-aware search, ~100-move opening book. Depth ~11 in 1.5 s on a laptop. Levels: Easy/Medium are shallow with noise; Hard 1.8 s; Master 5 s. Default level is now Hard.
- Pilot: hides her bubble/body/cursor while taking the screenshot (they used to cover the board and stall her), taps then drags then slow taps if a move doesn't go through, looser board detection for wood/textured themes, 30 s limit on the online position reading, draws by repetition/50 moves/insufficient material.

## Scroll-for-me
- Reacts to what is actually on screen (needs an online vision brain; says SKIP when unclear), lets each video play ~28 s (setting `scrollDwell`), waits while you scroll yourself, and can only be started by your own words or the menu, never by a model reply.

## Chess, round 3: reads any game by itself, like CapriCore (and without its AI model)
- **Learns your chess app's pieces** from the opening position (per board theme, saved in a small file) and from then on reads any game under way from a screenshot, on the phone, no brain and no network. Shape matching of each square against the learned silhouettes, works for white or black at the bottom, and the last-move highlight tells whose move it is. If any piece is uncertain she refuses instead of guessing (then falls back to the online vision brain, if one is chosen).
- Commands: "learn my pieces" / "scan the board" / "تعلمي قطعي" / "شوفي الرقعة" say what she sees and learn the theme if the opening position is on screen.
- Coach mode draws a neon **arrow** over the other app's board (pref `chessArrow`, default on); `chessFrame` draws an outline around the board.
- Board grid is now aligned to the real square boundaries (sub-pixel), which also helps the tracker.
- In her own chess screen: **PGN import** (paste a whole game from chess.com/Lichess), **UNDO/REDO** to walk through it, **EXPLAIN** (engine finds the line, her brain says why).

## Chess, round 4: real Stockfish

- `app/src/main/cpp/` holds **Stockfish 11** (C++, GPL-3, see `stockfish/COPYING.txt`) plus `sf_jni.cpp`, a small bridge that runs Stockfish's normal UCI loop on an in-memory queue. Gradle builds it with the NDK into `libstockfish.so` (arm64 and arm32).
- `Stockfish.kt` loads it lazily. `Engine.analyse` (used by the hint, play-for-me, auto mode and the pilot at levels 3 and 4) asks Stockfish first and checks its move is legal; if the library is missing or answers nothing, Capri's own search plays instead. Levels 1 and 2 stay on the built-in weak engine on purpose.
- Build without it: `gradle assembleRelease -PwithStockfish=false`.
- Licence note: Stockfish is GPL-3, Capri is PolyForm Noncommercial. Shipping them together publicly needs the licence question settled, or build with `-PwithStockfish=false`.
- Test against a desktop build: compile the .cpp files into a shared library and run the tests with `-Dcapri.sf=/path/libstockfish.so` (`StockfishNativeTest`).
- "العب عني شطرنج" in any word order (and "play chess for me") now starts auto-play; before, only a few exact phrasings matched.

## Round 5: guide, security centre, tighter privacy
- **GUIDE** (HOME tile, or say "help" / «الدليل»): what Capri is, how the six tabs are arranged, and how to do each thing, in English and Arabic, with search and "try it" phrases that send the phrase to her. `Guide.kt` holds the text; her brain also gets the matching topic when you ask how to use her.
- **SECURITY CENTER** (HOME tile, or «مركز الأمان»): signing key (warns when the app is signed with the public key from the repo), safety level, privacy shield, library encryption, plugin API, accessibility, action log; each with a fix button.
- **Her library is now encrypted** (Android Keystore). An older plain-text library is locked the first time she reads it.
- **Action log** never keeps URL paths/queries, emails, phone numbers, card numbers or codes, and reminder/note/call text is not logged.
- **Plain http** is only used for this phone or a private network (keys or not); public addresses need https. The manifest still allows cleartext so a home server works; the app is the gate.
- Still not built: multi-agent, a voice-conversation mode, a companion room, splitting `MainActivity`/`CapriService`.

- Fixed: "stop watching" was caught by the stopwatch matcher (CI failure); matcher now needs whole word.

## Mod browser
- New "MOD BROWSER (capri-mods)" in the Mods tab: loads the same capri-mods index the desktop browses, search + filter, one-press Install/Reinstall (skins stack on her, settings mods are added to the list). Code mods, skills, tools and companions are hidden (PC only). The file extension decides the kind because the index's own "kind" is unreliable.
- ModDirectory.kt (pure parse/filter + download), ModJson.kt (JSON reader moved out of Mods.kt), ModDirectoryTest.

## Copied from the desktop
- Tap on her is the desktop's React: asleep -> wakes (nothing else); hanging -> lets go; otherwise the glitch clip, in the lying/perched versions when she is lying/perched. No squash, no random grin. The pill stays up while she is touched.
- Mainframe looks: Night City, Black, White, Grey (the desktop's 30-colour palettes, Neon.cs) for the whole app, her pill and her bubble. Settings > HER LOOK > App colours (restarts the screen).
- Chimes: the desktop's six synthesized sets (Glass, Pulse, Air, Shard, Burst, Crush) x sent/heard/listening, volume curve, 300/700 ms gaps (Chimes.kt, ChimePlayer.kt). Settings > SOUNDS: master switch, each chime, set, volume, play.
- Pop-ins: Rarely 20-40 / Sometimes 8-20 / Often 3-8 minutes, plus exact shortest/longest wait (Limits.popRangeMs). Modes that set popMin reset the preset.
- Game comments: Off / Events only / Chatty (pref gameTalk): Off silences screen comments while a game is in front; Chatty comments on most of it and checks twice as often.
- Blink clips: she already blinks with idle/perch/laydown blink strips (+ glitch blinks); the desktop's blink.png/blink_glitch.png are the Quest build's, not the PC's.
- Pill redrawn from Talk.cs line by line: square-cut pencil at 45 degrees with two gaps, the wave is five rounded bars (not square segments), labels placed by their ink bounds in the ShareTechMono font at 8.5 px x scale, the two edge slivers always drawn, and the glitch-in is the desktop's tear (bands slip sideways and take a pink/cyan tint). Follows the Mainframe look. Wave and TALK light in voice chat.

## What's new + theme-aware UI
- WhatsNew.kt: after an update a "What's new" dialog shows once (bump WhatsNew.VERSION by hand when there is news; never on a fresh install). Same text under Settings > WHAT'S NEW (replaces the old hard-coded list). The update check now shows the GitHub release notes in its dialog.
- Settings screen, speech bubble and neon frame colours now come from Night, so the White/Grey/Black looks no longer show white text on a white background.

- Test fix: ChessPilotE2ETest.promotionTakesTheExtraTap failed once on CI (timing: the quick level ran out of time on a busy runner); it now uses a slower level and checks any a7a8 promotion.

## Chess
- Five levels instead of four: EASY, MEDIUM, CLUB (new, Stockfish skill 8, about a club player), HARD (skill 15, about 2000 instead of full strength) and MASTER (full). Before, "Hard" was already superhuman, so there was a huge jump from Medium. A saved level moves up one so its meaning stays (Hard -> Hard, Master -> Master); the pilot keeps its think times.
- Engine.analyse takes a skill; her own search (no Stockfish) looks less far ahead at a lower skill.
- Game review (Review.kt + ChessActivity.review): the engine (220 ms a position) grades every move by how much it lost against its best, lichess-style win-chance accuracy per side, the worst moves with the better move; copyable. Forced moves are skipped.
- Opening names (Openings.kt, ~90 lines: Ruy Lopez, Italian, Sicilian with Najdorf/Dragon, French, Caro-Kann, Queen's Gambit, Indian defences, London, English...) shown under the board's status.
- Chess coach: eval graph in the review (EvalGraph), "Train my mistakes" (your worst five mistakes replayed as puzzles: two tries, then the move is shown), two-step hint (piece first), RESIGN, OFFER A DRAW (she accepts when her score is <= +0.3 and 10+ moves were played). Coach.kt is pure and tested.
