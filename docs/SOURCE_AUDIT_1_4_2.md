# Audit of the CapriCore 1.4.2 source against this app

Method: the module list of `apps/desktop`, `packages/*` and the docs were compared with this app. Only ideas are reimplemented; no code, pictures, voices or text of the desktop app are copied (its code is GPL-3.0, its art and voices have separate rights).

## Done (here)
chat and context meter, request router (auto brain), dialogue-style guard, initiative, interface translation (own implementation), reminders and timers (now with "time left"), music listening, Discord and music-app control, web search with page reading, owner notes and memory, attachments, screen clips, thinking mode, wake phrase, chess with arrows, diagnostics, what's-new, update check, user web tools, workflows, per-character chat and notes, roaming interval, teleport look and gone time, glitch settings, scanlines, pose gallery, voice follow-up (closing phrases, questions only), password-protected private memory box.

## Not applicable on a phone
Windows helpers (native helper, escape stop, window observer, audio endpoints, virtual cable, call audio setup), Steam launch/library/screen text, NPU and big local-model setup, PC resource monitor, installer and updater packages, desktop-editor coding bridge, 3D Character Studio (mannequin, grip rig, docking), local keep-warm pings (they only touch loopback servers on a PC), Linux/Mac previews.

## Left out on purpose
Johnny Silverhand's picture and voice, the character portraits and the Cyberpunk lore pack (a third party's art and game content), ChatGPT subscription sign-in (terms of service), and any copy of the desktop app's pictures or icon. Johnny's text personality is written and parked behind `Characters.JOHNNY_READY`.

## Added after a second pass (0.8.1)
Fresh context mode, a listening language separate from the app language, a voice reply cache, and a voice profile per character (Johnny is now on). Johnny's picture and the actor's or voice actress's real voices are still not copied.

## Still open
Nothing known. (Coding mode on a picked project folder is done, untested on a device; a per-character look is done: skins and custom look follow the chosen character.)
