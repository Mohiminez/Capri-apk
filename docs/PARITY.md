# Parity: Capri Android vs the two reference projects / المقارنة

Status: **Have** = built in, **Partial** = there but simpler, **PC-only** = needs a desktop/GPU, not possible on a phone, **No** = deliberately not done.

| Feature / الميزة | capri-desktop | CapriCore | Capri Android (this) |
|---|---|---|---|
| Animated overlay pet, drag, idle walks | yes | yes | Have |
| Perch on the screen edge | yes | yes | Have |
| Chat with several AI providers | yes | yes | Have (provider chain + fallback) |
| Screen reading / vision | yes | yes | Have |
| Voice in/out, wake word, talk mode | yes | yes | Have |
| Same voice in every language | partial | yes (Chatterbox) | Have: ONE VOICE (Gemini / ElevenLabs / OpenAI / Fish Audio) |
| Capri's own anime voice | no | yes (trained adapter, NVIDIA GPU) | PC-only / No: the voice actress's voice is not cloned. Use Fish Audio with a voice you own or are licensed to use |
| Memory of the user | yes | yes | Have + Notes manager (search, pin, edit, delete) |
| Skills / custom commands | yes | yes | Have (custom skills, action tags) |
| Bond / affection levels | yes | partial | Have (Charm) |
| Room / companion scene | no | partial | Have (Her room) |
| Modes | partial | no | Have: 7 modes |
| Specialist agents | no | yes | Have: 6 specialists |
| Chess with strong engine | no | no | Have: Stockfish 11 |
| In-app guide | no | no | Have |
| Security centre, encrypted library | no | no | Have |
| Crash-loop recovery (keeps keys, resets the rest) | yes | yes | Have: Safe mode dialog |
| Deep thinking | no | yes | Have: also for the on-phone model |
| Spotify / Discord control | yes (desktop) | yes | Have: Spotify via music + media keys, Discord call buttons via accessibility |
| Local GPU models | yes | yes | PC-only |
| Interface themes (presets + custom hue) | no | yes | Have: Night City + 4 CapriCore-style accents + custom |
| Exo 2 interface font | no | yes | Have (English UI) |
| Initiative (speaks first, quiet hours, hourly limit) | partial | yes | Have: rules before the model, no screen/process watching on the phone |
| CTX meter | no | yes | Have (estimate) |
| User tools | no | yes (scripts) | Partial: web tools as one-line definitions, no scripts on a phone |
| Recorded workflows / computer control | no | yes (beta) | Have for safe actions: record, save and replay by voice; jobs via the job agent |
| Screen observation / follow videos and gameplay | Along | yes | Have: change detection, scene memory with freshness, quiet gap, less-of-that; cloud or on-phone brain instead of a local vision model |
| Chat attachments | no | yes | Have: pictures and text files |
| Chess arrow style | no | yes | Have: route, line, head, colour, thickness, glow |
| 50+ interface languages | partial | yes | Have in a different way: English and Arabic by hand, 43 more translated on the phone by your own brain (quality depends on the brain; no hand review) |
| Character artwork, icon | own | CapriCore artwork has separate rights | Not copied |

Everything marked Have is covered by unit tests except what needs a real phone (overlay, microphone, Stockfish on-device).
