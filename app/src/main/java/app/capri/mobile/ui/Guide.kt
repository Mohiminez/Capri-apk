package app.capri.mobile

// The in-app guide: what Capri is, how the app is arranged, and how to do each thing. Plain data, so it can be searched and tested.
class GuideTopic(
    val id: String, val icon: String,
    val en: String, val ar: String,
    val bodyEn: String, val bodyAr: String,
    val tryEn: List<String> = emptyList(), val tryAr: List<String> = emptyList()
) {
    fun title(ar: Boolean) = if (ar) this.ar else en
    fun body(ar: Boolean) = if (ar) bodyAr else bodyEn
    fun tries(ar: Boolean) = if (ar) tryAr else tryEn
}

object Guide {
    val topics: List<GuideTopic> = listOf(
        GuideTopic("start", "★", "What is Capri? Start here", "شنو كابري؟ ابدأ من هنا",
            "Capri is a small character that lives on your screen. She walks over other apps, chats in her own personality, speaks out loud and, if you allow it, opens apps, taps, scrolls and types for you.\n\n" +
                "First setup, in order:\n1. HOME tab: allow \"floating over apps\".\n2. BRAIN tab: pick a brain (a free online one with a key, or a model that runs on the phone) and press CHECK.\n3. Optional: allow the microphone to talk to her.\n4. Optional: turn on accessibility so she can see and use the screen. On Android 13+ first open App info > the three dots > Allow restricted settings.\n5. Press WAKE HER UP.\n\n" +
                "The green and red marks in the SETUP section on HOME tell you what is still missing.",
            "كابري شخصية صغيرة تعيش على شاشتك. تتمشى فوق التطبيقات، تسولف بشخصيتها، تتكلم بصوت، وإذا سمحت لها تفتح تطبيقات وتضغط وتسوي سكرول وتكتب بدالك.\n\n" +
                "أول إعداد بالترتيب:\n١. تبويب الرئيسية: اسمح بـ«الظهور فوق التطبيقات».\n٢. تبويب العقل: اختار عقل (أونلاين مجاني بمفتاح، أو موديل يشتغل على الجوال) واضغط فحص.\n٣. اختياري: اسمح للمايك عشان تحچي وياها.\n٤. اختياري: شغّل صلاحية الوصول عشان تشوف الشاشة وتتحكم بيها. أندرويد 13 وفوق: أول شي معلومات التطبيق ← النقاط الثلاث ← السماح بالإعدادات المقيّدة.\n٥. اضغط صحّيها.\n\n" +
                "علامات الصح والغلط بقسم التجهيز بالرئيسية تقلك شنو ناقص.",
            listOf("hello", "what can you do?"), listOf("هلا", "شنو تقدرين تسوين؟")),

        GuideTopic("map", "▦", "How the app is arranged", "كيف التطبيق مرتب",
            "The bottom bar has six tabs:\n" +
                "• HOME: wake or stop her, her bond level, the MODE switch, tiles for chess, games, her room, guide and security, and the setup checklist.\n" +
                "• BRAIN: which AI answers (provider, key, model), the no-AI mode, the offline model on the phone, the fast brain and the auto-pick, and a CHECK button.\n" +
                "• VOICE: her voice engine (phone, Kokoro offline, Arabic offline, cloud voices), effects, and her ears: microphone and wake word.\n" +
                "• BEHAVIOR: her look, colours, tone, personality, mods, and how often she wanders, talks or comments.\n" +
                "• HANDS: accessibility, which tools she may use, the four safety levels, watching the screen, notifications and music.\n" +
                "• MORE: her notes about you, her library, your own commands, WHAT SHE DID (the action log), backup and data, what is new, credits.\n\n" +
                "The magnifier at the top searches every setting in every tab and jumps to it. Titles with a + can be folded; tap them.",
            "الشريط تحت فيه ستة تبويبات:\n" +
                "• الرئيسية: تصحيها أو توقفها، مستوى العلاقة، مفتاح الوضع، أزرار الشطرنج والألعاب وغرفتها والدليل والأمان، وقائمة التجهيز.\n" +
                "• العقل: منو يجاوب (المزوّد والمفتاح والموديل)، وضع بدون ذكاء، الموديل على الجوال، العقل السريع والاختيار التلقائي، وزر فحص.\n" +
                "• الصوت: محرّك صوتها (الجوال، Kokoro بدون نت، العربي بدون نت، سحابي)، المؤثرات، وأذنها: المايك وكلمة النداء.\n" +
                "• السلوك: شكلها وألوانها وأسلوبها وشخصيتها والمودات، وكم تتمشى وتحچي وتعلّق.\n" +
                "• اليدين: صلاحية الوصول، الأدوات المسموحة، مستويات الأمان الأربعة، مراقبة الشاشة، الإشعارات والموسيقى.\n" +
                "• المزيد: ملاحظاتها عنك، مكتبتها، أوامرك الخاصة، «وش سوّت على جوالك» (سجل الأعمال)، النسخ الاحتياطي والبيانات، الجديد، الشكر.\n\n" +
                "العدسة فوق تبحث بكل إعدادات كل التبويبات وتودّيك لها. العناوين اللي بيها + تنطوي، اضغط عليها."),

        GuideTopic("talk", "♫", "Talking to her", "الحچي وياها",
            "Type in the chat bubble, or use the microphone. With Wake word on (VOICE tab) you can say \"Capri, ...\" in English or \"كابري ...\" in Arabic, or just her name and wait for her \"yes?\".\n\n" +
                "Simple jobs work with no AI at all: time, date (with Hijri), battery, flashlight, volume, timers, alarms, reminders, opening apps, scrolling. Anything else goes to her brain.\n\n" +
                "Select text in any app and choose Ask Capri to translate or explain it, or share a picture, PDF or text file to Ask Capri.",
            "اكتب بفقاعة الدردشة أو استخدم المايك. لو شغّلت كلمة النداء (تبويب الصوت) كول «كابري ...» أو «Capri ...»، أو بس اسمها وانتظر ردها «نعم؟».\n\n" +
                "الأشياء البسيطة تشتغل بدون ذكاء اصطناعي: الساعة، التاريخ (مع الهجري)، البطارية، الكشاف، الصوت، المؤقتات، المنبهات، التذكيرات، فتح التطبيقات، السكرول. أي شي ثاني يروح لعقلها.\n\n" +
                "حدد نص بأي تطبيق واختار Ask Capri تترجمه أو تشرحه، أو شارك صورة أو PDF أو ملف نصي لـ Ask Capri.",
            listOf("what time is it", "remind me in 10 minutes to drink water", "timer 5 minutes"), listOf("كم الساعة", "ذكرني بعد 10 دقايق أشرب مي", "مؤقت 5 دقايق")),

        GuideTopic("hands", "☞", "Hands: she uses your phone", "اليدين: تتحكم بجوالك",
            "Turn on accessibility (HANDS tab) and she can open apps, tap by label, scroll, go back or home, type and press Send for you.\n\n" +
                "Four safety levels: Lockdown (she touches nothing), Guarded (default: risky taps such as pay, delete or send are refused unless you asked), Trusted, and Ask always (she asks before every action). She never types into a password box and never reads one.\n\n" +
                "Bigger jobs show a short plan and wait for your yes. WHAT SHE DID in MORE lists every action she took; typed text is never stored in it.",
            "شغّل صلاحية الوصول (تبويب اليدين) وتقدر تفتح تطبيقات وتضغط على الأزرار بأسمائها وتسوي سكرول وترجع وتكتب وتضغط إرسال بدالك.\n\n" +
                "أربع مستويات أمان: إغلاق كامل (ما تلمس شي)، حذر (الافتراضي: ترفض الضغطات الخطرة مثل الدفع والحذف والإرسال إلا إذا انت طلبتها)، موثوق، واسألني دائماً (تسألك قبل كل عمل). ما تكتب بخانة كلمة مرور أبداً وما تقراها.\n\n" +
                "الشغلات الكبيرة تعرض خطة قصيرة وتنتظر موافقتك. «وش سوّت على جوالك» بتبويب المزيد يسجّل كل عمل سوته، والنص اللي تكتبه ما ينحفظ بيه.",
            listOf("open WhatsApp and type hi", "scroll down", "go back"), listOf("افتح واتساب واكتب هلا", "سكرول لتحت", "ارجع")),

        GuideTopic("screen", "◉", "Screen: watch, point, scroll for me", "الشاشة: مراقبة وإشارة وسكرول عني",
            "• Watching: \"tell me when the download finishes\". She checks the screen and alerts you. Say \"stop watching\" to cancel.\n" +
                "• Pointing: \"circle the send button\" draws a glowing ring on it.\n" +
                "• Scroll for me: she scrolls short videos for you, only when YOU ask. Each video she waits, looks at the actual screen, and comments on what she really sees. She stops when you touch the screen, and never flips a video within 20 seconds of your own swipe. It needs an online brain that can see pictures.\n" +
                "• Doomscroll guard: a nudge when you scroll for too long (HER tab > LOOKING AFTER YOU).",
            "• المراقبة: «كوليلي لما ينتهي التحميل». تراقب الشاشة وتنبّهك. كول «وقفي المراقبة» تلغيها.\n" +
                "• الإشارة: «دوّري على زر الإرسال» ترسم حلقة مضيئة عليه.\n" +
                "• سكرول عني: تسوي سكرول للفيديوهات القصيرة بس لما انت تطلب. كل فيديو تنتظر، وتشوف الشاشة الفعلية، وتعلّق على اللي تشوفه فعلاً. توقف إذا لمست الشاشة، وما تقلب فيديو خلال 20 ثانية من سحبتك. تحتاج عقل أونلاين يشوف الصور.\n" +
                "• حارس السكرول: تنبيه إذا سكرولت وقت طويل (تبويب السلوك).",
            listOf("tell me when the download finishes", "circle the send button", "scroll for me"), listOf("كوليلي لما ينتهي التحميل", "دوري على زر الإرسال", "سكرولي الفيديوهات")),

        GuideTopic("chess", "♞", "Chess", "الشطرنج",
            "Play her: say \"let's play chess\" or press CHESS on HOME. Full rules (castling, en passant, promotion, check, mate, stalemate, repetition, fifty moves), undo and redo, play as white or black, hints, EXPLAIN (why this move), load a game from PGN or FEN.\n\n" +
                "Strength: she plays with Stockfish 16 (the strongest) once its 40 MB network file is on your phone, otherwise with Stockfish 11. To get the strong one: HOME > tile STRONG ENGINE > DOWNLOAD (Wi-Fi, keep the app open until it says installed). It downloads once from the official Stockfish GitHub. CHESS CHECK shows which engine is playing. Levels 1 and 2 are deliberately easy.\n\n" +
                "In another chess app (chess.com, Lichess...): \"play chess for me\" (she taps the pieces; use it for practice, bots or games where help is allowed, not rated games against people) or \"coach me\" (she only draws an arrow). The first time on a new board theme, open a NEW game and say \"learn my pieces\"; after that she can read any game by herself.",
            "تلعب وياها: كول «نلعب شطرنج» أو اضغط شطرنج بالرئيسية. كل القوانين (التبييت، الأخذ بالمرور، الترقية، الكش، المات، التعادل، التكرار، الخمسين نقلة)، تراجع وإعادة، العب أبيض أو أسود، تلميح، «اشرح» (ليش هالنقلة)، وتحميل لعبة من PGN أو FEN.\n\n" +
                "القوة: تلعب بـ Stockfish 16 (الأقوى) لما ينزل ملف شبكته (40 ميغا) على جوالك، وإلا بـ Stockfish 11. لتجيب الأقوى: الرئيسية ← زر المحرك القوي ← تنزيل (واي فاي، وخلي التطبيق مفتوح لحد ما يقول منزّل). ينزل مرة وحدة من GitHub الرسمي لـ Stockfish. فحص الشطرنج يبين أي محرك يلعب. المستويين 1 و2 سهلين قصداً.\n\n" +
                "بتطبيق شطرنج ثاني (chess.com، Lichess...): «العب عني شطرنج» (تلمس القطع هي؛ استخدمها للتدريب أو البوتات أو لعب يسمح بالمساعدة، مو اللعب المصنّف ضد ناس) أو «دربني» (ترسم سهم بس). أول مرة على ثيم جديد افتح لعبة جديدة وكول «تعلمي قطعي»، وبعدها تقرا أي لعبة لحالها.",
            listOf("let's play chess", "play chess for me", "coach me", "learn my pieces"), listOf("نلعب شطرنج", "العب عني شطرنج", "دربني", "تعلمي قطعي")),

        GuideTopic("modes", "\u25D1", "Modes and her room", "الأوضاع وغرفتها",
            "Modes change a whole bundle of settings with one tap (HOME > MODE, her menu, or by voice): Normal, Quiet (types only), Game (stays out of the way, light on battery), Study (silent, reminds you to drink and stretch), Battery saver, Companion (wake word and conversation mode, checks on you) and Party (max energy). A mode only changes its own switches.\n\n" +
                "Her room (HOME > HER ROOM): the window shows the real time of day, and a rug, a plant, a lamp and shelf, then string lights and a poster appear as your bond grows. Pet her, give her a snack (every 45 minutes), play, dance, let her sit or sleep. She also sometimes sits on the bottom edge of your screen on her own.",
            "الأوضاع تغيّر مجموعة إعدادات كاملة بضغطة (الرئيسية ← الوضع، أو قائمتها، أو بالصوت): عادي، هادئ (تكتب بس)، لعب (تبعد عن طريقك وخفيفة على البطارية)، دراسة (ساكتة وتذكّرك بالموية والحركة)، توفير بطارية، رفيقة (كلمة النداء ووضع المحادثة وتطمّن عليك)، وحفلة (أقصى طاقة). الوضع يغيّر مفاتيحه هو بس.\n\n" +
                "غرفتها (الرئيسية ← غرفتها): الشباك يبين الوقت الحقيقي، وتطلع سجادة ونبتة ولمبة ورف، وبعدها أضواء وبوستر كل ما تقربتوا. دلّعها، اعطيها اكلة (كل 45 دقيقة)، العب وياها، خليها ترقص أو تقعد أو تنام. وأحياناً تقعد لحالها على حافة شاشتك.",
            listOf("study mode", "game mode", "her room"), listOf("وضع الدراسة", "وضع اللعب", "غرفتك")),

        GuideTopic("games", "▣", "Games and fun", "ألعاب وتسلية",
            "Connect four, tic-tac-toe (she never loses on Hard) and rock-paper-scissors. Pet her, throw her, make clones, give her items, dance and sleep from her menu.",
            "أربعة بالصف، إكس أو (ما تخسر بالصعب) وحجر ورقة مقص. اربت عليها، ارميها، سوي نسخ منها، اعطيها أغراض، رقص ونوم من قائمتها.",
            listOf("play connect four", "make clones"), listOf("العب اربعة بالصف", "سوي نسخ")),

        GuideTopic("brain", "⚙", "The brain: online or on the phone", "العقل: أونلاين أو على الجوال",
            "BRAIN tab. Pick a provider (Gemini, Groq, OpenRouter, OpenAI-style, Claude...) and paste its key; leave Model empty to use the default. Keys are encrypted with the Android Keystore.\n\n" +
                "• Auto-pick: code, writing, long text, pictures and quick chat each go to the best provider you set up.\n" +
                "• Fast brain: short chat goes to a quick provider.\n" +
                "• On this phone: download a small model once; it works with no internet.\n" +
                "• No AI mode: only the built-in commands, nothing leaves the phone.\n" +
                "• If the internet drops, your message waits and is sent when it is back.",
            "تبويب العقل. اختار مزوّد (Gemini، Groq، OpenRouter، نمط OpenAI، Claude...) والصق مفتاحه، واترك الموديل فاضي للافتراضي. المفاتيح تنحفظ مشفرة بـ Android Keystore.\n\n" +
                "• الاختيار التلقائي: البرمجة والكتابة والنص الطويل والصور والسوالف السريعة كل واحد يروح لأفضل مزوّد عندك.\n" +
                "• العقل السريع: السوالف القصيرة تروح لمزوّد سريع.\n" +
                "• على الجوال: نزّل موديل صغير مرة وحدة وتشتغل بدون نت.\n" +
                "• وضع بدون ذكاء: بس الأوامر المدمجة، ولا شي يطلع من الجوال.\n" +
                "• إذا الانترنت انقطع رسالتك تنتظر وتنرسل لما يرجع."),

        GuideTopic("voice", "♪", "Her voice", "صوتها",
            "VOICE tab. Phone voice works at once. Kokoro (about 150 MB, once) is the Windows version's voice, offline, English. The Arabic voice (about 40 MB, once) works offline for Arabic. Cloud voices (Gemini, ElevenLabs, OpenAI-style) need a key. Speed, pitch, robot and glitch effects are there too. Press TEST VOICE on HOME to hear her.",
            "تبويب الصوت. صوت الجوال يشتغل فوراً. Kokoro (حوالي 150 ميجا مرة وحدة) هو صوت نسخة الويندوز، بدون نت، إنجليزي. الصوت العربي (حوالي 40 ميجا مرة وحدة) يشتغل بدون نت للعربي. الأصوات السحابية (Gemini، ElevenLabs، نمط OpenAI) تحتاج مفتاح. السرعة والنبرة والروبوت والتشويش موجودين بعد. اضغط تجربة الصوت بالرئيسية تسمعها."),

        GuideTopic("notes", "✎", "Notes, library and your own commands", "الملاحظات والمكتبة وأوامرك",
            "MORE tab.\n• Her notes about you: things she remembers. Say \"remember that...\"; you can edit or delete them.\n• Her library: add .txt or .md files; the best matching passages go with your question. Stored encrypted on the phone.\n• Your own commands: write phrase => answer [[tags]], with {x} placeholders. They run instantly with no AI.",
            "تبويب المزيد.\n• ملاحظاتها عنك: اللي تتذكره. كول «تذكّري إن...»؛ تقدر تعدّلها أو تمسحها.\n• مكتبتها: ضيف ملفات .txt أو .md وأفضل المقاطع المطابقة تروح وياه سؤالك. تنحفظ مشفرة بالجوال.\n• أوامرك الخاصة: اكتب العبارة => الجواب [[وسوم]] ويمكن تحط {x}. تشتغل فوراً بدون ذكاء اصطناعي.",
            listOf("remember that my sister's birthday is in May"), listOf("تذكري إن عيد ميلاد اختي بمايو")),

        GuideTopic("mods", "✦", "Looks and mods", "الأشكال والمودات",
            "HER tab > MODS. A gallery of mod cards (Bubblegum, Cyber Cyan, Royal, Toxic, Robo Capri, Gulf Gremlin, Study Buddy, Business Mode) and your own .json mods change colours, tone and personality lines. A .capri look made in the desktop editor changes her shape. One tap turns it on; one tap returns your old settings. Mods are data only, never code.",
            "تبويب السلوك > المودات. معرض بطاقات (Bubblegum، Cyber Cyan، Royal، Toxic، Robo Capri، Gulf Gremlin، Study Buddy، Business Mode) وملفات .json حقتك تغيّر الألوان والأسلوب وجمل الشخصية. ملف .capri من محرر الديسكتوب يغيّر شكلها. ضغطة تشغّله وضغطة ترجّع إعداداتك. المودات بيانات فقط، مو كود."),

        GuideTopic("quick", "\u03A3", "Quick answers: maths, units, dice, undo", "إجابات سريعة: حساب، وحدات، نرد، تراجع",
            "These work instantly, offline, and without using the brain:\n" +
                "• Maths: \"2+3*4\", \"(2+3)*4\", \"15% of 240\", \"add 15% to 100\", \"sqrt(9)\". Arabic digits work too.\n" +
                "• Units: length, weight, volume, speed, data, time and temperature, e.g. \"5 miles to km\", \"212 f to c\", \"1024 mb to gb\".\n" +
                "• Luck: \"flip a coin\", \"roll a d20\", \"pick a number between 1 and 10\", \"choose between pizza or burgers\".\n" +
                "• \"Open my browser / music / chat / maps\": she opens the app you use most of that kind and learns from what you open through her.\n" +
                "• \"Undo that\": puts back the last torch or volume change (within 15 minutes).\n" +
                "• \"What did you do lately?\": lists her last actions (the full list is in MORE > WHAT SHE DID).",
            "هذي تشتغل فوراً وبدون نت وبدون ما تستهلك العقل:\n" +
                "• حساب: «٢+٣*٤»، «(٢+٣)*٤»، «١٥٪ من ٢٤٠»، «add 15% to 100»، «sqrt(9)». والأرقام العربية تشتغل.\n" +
                "• وحدات: طول ووزن وحجم وسرعة وبيانات ووقت وحرارة، مثل «5 miles to km»، «212 f to c»، «1024 mb to gb».\n" +
                "• حظ: «اقلبي عملة»، «ارمي النرد»، «رقم عشوائي بين 1 و 10»، «اختاري بين البيتزا او البرجر».\n" +
                "• «افتح المتصفح / الموسيقى / الشات / الخرائط»: تفتح التطبيق اللي تستخدمه أكثر من هذا النوع، وتتعلم من اللي تفتحه عن طريقها.\n" +
                "• «تراجع»: ترجّع آخر تغيير بالكشاف أو الصوت (خلال 15 دقيقة).\n" +
                "• «وش سويتي؟»: تعرض آخر أفعالها (القائمة الكاملة في المزيد ← وش سوّت على جوالك).",
            listOf("15% of 240", "5 miles to km", "flip a coin", "open my browser", "undo that", "what did you do lately?"),
            listOf("١٥٪ من ٢٤٠", "5 miles to km", "اقلبي عملة", "افتح المتصفح", "تراجع", "وش سويتي؟")),

        GuideTopic("prayer", "\u262A", "Prayer & qibla", "الصلاة والقبلة",
            "Prayer times, qibla and the Hijri date, all offline (no internet, no location). Pick your city and method in MODS tab > PRAYER, QIBLA, HIJRI, then just ask:\n" +
                "• \"prayer times\" lists today's five times and sunrise.\n" +
                "• \"next prayer\" or \"when is maghrib\" gives the time and how long is left.\n" +
                "• \"qibla\" gives the bearing from your city, \"hijri date\" today's Hijri date.\n" +
                "• \"how many days until Ramadan\" (also Eid al-Fitr, Eid al-Adha, Ashura), \"when is iftar\" and \"when is suhoor\".\n" +
                "• By voice: \"my city is Basra\", \"remind me about prayers\" or \"stop prayer reminders\".\n" +
                "• Turn on \"Remind me at each prayer\" to get a notification (and her voice) at each prayer, or 5, 10 or 15 minutes before.\n" +
                "Times are calculated from the sun and are usually within a couple of minutes of the official table; check your mosque for the exact time. The Hijri date follows Umm al-Qura, and local moon sighting can differ by a day.",
            "مواقيت الصلاة والقبلة والتاريخ الهجري كلها بدون نت وبدون موقع. اختار مدينتك والطريقة من تبويب المودات ← الصلاة والقبلة والهجري، وبعدين اسأل:\n" +
                "• \"مواقيت الصلاة\" تعطيك أوقات اليوم مع الشروق.\n" +
                "• \"الصلاة الجاية\" أو \"متى المغرب\" تعطيك الوقت وكم باقي.\n" +
                "• \"القبلة\" تعطيك الاتجاه من مدينتك، و\"التاريخ الهجري\" تاريخ اليوم.\n" +
                "• \"كم باقي على رمضان\" (وعيد الفطر والأضحى وعاشوراء)، و\"متى الإفطار\" و\"وقت السحور\".\n" +
                "• بالصوت: \"مدينتي البصرة\" أو \"ذكرني بالصلاة\" أو \"وقف تذكير الصلاة\".\n" +
                "• فعّل \"ذكّرني عند كل صلاة\" عشان يجيك إشعار وصوتها بوقت كل صلاة، أو قبلها بـ5 أو 10 أو 15 دقيقة.\n" +
                "الأوقات محسوبة من الشمس وغالباً تفرق دقيقتين عن الجدول الرسمي، فتأكد من مسجدك. التاريخ الهجري على أم القرى وممكن يفرق يوم عن رؤية الهلال.",
            listOf("prayer times", "next prayer", "when is maghrib", "qibla", "hijri date"),
            listOf("مواقيت الصلاة", "الصلاة الجاية", "متى المغرب", "القبلة", "التاريخ الهجري")),

        GuideTopic("daily", "∑", "Instant answers (no internet)", "أجوبة فورية (بدون نت)",
            "These need no brain and no internet, and answer at once: \"how many days until 25 December\", \"how many days since 1 January\", \"what day is 1 January 2027\", \"what's the date in 3 weeks\", \"what time is it in Tokyo\", \"how old am I if I was born 1995\", \"generate a strong password 20\", \"split 120 between 4\", \"tip 15% on 80\". Also sums, percentages, unit conversion, coin and dice.",
            "هذي ما تحتاج عقل ولا نت وتجاوب فورا: \"كم باقي على 25 كانون الاول\"، \"شنو يوم 1 يناير 2027\"، \"شنو التاريخ بعد 3 اسابيع\"، \"كم الساعة في طوكيو\"، \"كم عمري لو مواليد 1995\"، \"سوي لي باسورد قوي 20\"، \"قسم 120 على 4\"، \"بقشيش 15% على 80\". وكذلك الحساب والنسب وتحويل الوحدات والعملة والنرد.",
            listOf("how many days until 25 December", "what time is it in Tokyo", "generate a strong password 20", "split 120 between 4"), listOf("كم باقي على 25 كانون الاول", "كم الساعة في طوكيو", "سوي لي باسورد قوي 20", "قسم 120 على 4")),

        GuideTopic("ownvoice", "♪", "Your own voice server (PC or Termux)", "سيرفر صوت خاص فيك (بيسي أو ترمكس)",
            "Any text-to-speech server that speaks the OpenAI /audio/speech format works as her voice, so a voice you own or are licensed to use can run on your PC and she speaks with it on the phone. Voice tab > engine OpenAI-style > Server URL = http://YOUR-PC-IP:PORT/v1 (same Wi-Fi), model and voice name as your server lists them. Examples of servers: Kokoro-FastAPI (port 8880), or a Chatterbox or XTTS server that has the OpenAI-style route. Use only voices you have the right to use.",
            "أي سيرفر تحويل نص لصوت يتكلم بصيغة OpenAI /audio/speech يشتغل كصوتها، فصوت تملكه أو مرخّص لك يشتغل على البيسي وتتكلم فيه على الجوال. تبويب الصوت > المحرك OpenAI-style > عنوان السيرفر = http://عنوان-البيسي:المنفذ/v1 (نفس الواي فاي)، والموديل واسم الصوت مثل ما يعرضهم سيرفرك. أمثلة: Kokoro-FastAPI (منفذ 8880)، أو سيرفر Chatterbox أو XTTS فيه مسار بصيغة OpenAI. استخدم أصوات لك حق فيها بس.",
            listOf("how do I use my own voice server"), listOf("كيف أستخدم سيرفر صوت خاص فيني")),

        GuideTopic("tools", "✎", "Capri tools & picture translate", "أدوات كابري وترجمة الصور",
            "Select text in any app and choose Capri tools: translate (on the phone, instant, free), explain, summarise, fix spelling, shorter, polite, casual, Gulf Arabic, or write a reply. In a text box, Replace swaps your selection for the result. Share a picture (screenshot, menu, sign, manga page) to Translate picture with Capri and it comes back with the text translated where it was; save it to Pictures/Capri or share it. Add the Quick Settings tiles Capri: translate, translate screen, and copied text (tools for whatever you last copied). Everything the phone translates is remembered, so repeated lines are instant and work offline; clear it in HANDS > TRANSLATE STORY GAMES.",
            "حدد نص بأي تطبيق واختر أدوات كابري: ترجم (على الجوال وفوري ومجاني)، اشرح، لخّص، صحّح، اختصر، بأدب، عفوي، لهجة خليجية، أو اكتب رد. بمربع الكتابة زر استبدل يبدل النص المحدد بالنتيجة. وشارك أي صورة (سكرين شوت، منيو، لافتة، صفحة مانغا) لـ Translate picture with Capri وترجع لك والنص مترجم بمكانه؛ احفظها بـ Pictures/Capri أو شاركها. أضف مربعات الإعدادات السريعة: ترجمة كابري، ترجمة الشاشة، والنص المنسوخ (أدوات لآخر شي نسخته). كل شي يترجمه الجوال ينحفظ، فالجمل المكررة تطلع فورا وبدون نت؛ والمسح من HANDS > TRANSLATE STORY GAMES.",
            listOf("translate this picture", "select text > Capri tools"), listOf("ترجم هالصورة", "حدد نص ثم أدوات كابري")),

        GuideTopic("translate", "⇄", "Translate games (Lens)", "ترجمة الألعاب (العدسة)",
            "One of her main features. Open any game or story and say \"translate\" or \"translate the game to Arabic\". She reads the words on the screen and translates them as you play, and it works even on games that draw their own text: the phone reads the picture itself (OCR for English and other Latin languages, Japanese, Korean and Chinese) and translates it on the phone, free, private and with no internet after a one-time language pack (about 30 MB per language; HANDS > TRANSLATE STORY GAMES > DOWNLOAD LANGUAGE PACKS). Where the game's text can be read directly, her brain translates the dialogue (better flow, names kept the same, one line per speaker as \"Name: translation\"), and if the brain is down the phone takes over by itself. You choose how it shows: a subtitle bar like a film, her speech bubble, or right on the screen over the original words like a camera translator. Say \"always translate this game\" and she starts by herself every time that game opens (\"stop always translating this game\" undoes it); \"stop translating\" ends it; \"translate the screen once\" does a single go. In the settings: language, engine (automatic, her brain only, the phone only), the language of the game's text, size, position, how long it stays, the original wording in brackets, and reading it out loud. It needs the accessibility permission (screen pictures need Android 11 or newer). For the on-screen style she briefly hides her own translation when she looks, so you may see a short blink. My words: write \"term = translation\" lines (names, skills, places) and they are always translated that way, by the brain and by the phone. Auto-polish: the phone's quick translation shows first and her brain swaps in a better one a moment later. The log keeps what was translated so you can read what you missed. Reading tools: she waits until typewriter text has finished before translating it; one dialogue box cut into lines is joined back into one paragraph; tiny OCR differences are not counted as new text; \"translate only the bottom\" (or the top, the middle, \"translate the whole screen\") reads just that part, remembered for each game, which is faster and sharper; a list of texts to ignore; and she looks less often while the screen is unchanged. If nothing readable shows up for a while she tells you the game may be blocking screenshots. The home screen has a TRANSLATE card with a START / STOP button.",
            "من ميزاتها الأساسية. افتح أي لعبة أو قصة وقل \"ترجم\" أو \"ترجم اللعبة للعربي\". تقرأ الكلام اللي على الشاشة وتترجمه وأنت تلعب، وتشتغل حتى على الألعاب اللي ترسم نصها بنفسها: الجوال يقرأ الصورة بنفسه (OCR للإنجليزي واللغات اللاتينية والياباني والكوري والصيني) ويترجم داخل الجوال، مجانا وبخصوصية وبدون نت بعد حزمة لغة مرة وحدة (حوالي 30 ميجا للغة؛ HANDS > ترجمة ألعاب القصص > نزّل حزم اللغات). وإذا نص اللعبة يتقرا مباشرة يترجم عقلها الحوار (سلاسة أحسن، أسماء ثابتة، سطر لكل متكلم \"الاسم: الترجمة\")، وإذا العقل طاح يشتغل الجوال لحاله. أنت تختار طريقة العرض: شريط ترجمة مثل الأفلام، أو فقاعة كلامها، أو على الشاشة فوق الكلام الأصلي مباشرة مثل مترجم الكاميرا. قل \"ترجم هذي اللعبة دايما\" وتبدأ لحالها كل ما اللعبة تنفتح (و\"لا تترجم هذي اللعبة تلقائي\" تلغيها)؛ \"وقف الترجمة\" توقفها؛ \"ترجم الشاشة الحين\" لمرة وحدة. من الإعدادات: اللغة، المحرك (تلقائي، عقلها بس، الجوال بس)، لغة نص اللعبة، الحجم، المكان، مدة البقاء، النص الأصلي بين أقواس، وقراءتها بصوت عالي. تحتاج صلاحية الوصول (صور الشاشة تحتاج أندرويد 11 أو أحدث). في العرض على الشاشة تخفي ترجمتها لحظة وهي تشوف، فممكن تشوف رمشة قصيرة. مصطلحاتي: اكتب أسطر \"الكلمة = الترجمة\" (أسماء، مهارات، أماكن) وتترجم دايم بنفس الشكل، بالعقل وبالجوال. التحسين التلقائي: ترجمة الجوال السريعة تظهر أول وبعدها عقلها يبدلها بأحسن منها. والسجل يحفظ اللي انترجم عشان تقرا اللي فاتك. أدوات القراءة: تنتظر لين النص اللي يظهر حرف حرف يخلص قبل ما تترجمه؛ صندوق الحوار المقطّع لأسطر يرجع فقرة وحدة؛ اختلافات الـOCR الصغيرة ما تنحسب نص جديد؛ \"ترجم الجزء السفلي بس\" (أو العلوي أو الوسط، و\"ترجم كل الشاشة\") تقرأ هالجزء بس، ويتذكرها لكل لعبة، وهذا أسرع وأوضح؛ قائمة نصوص تتجاهلها؛ وتقلل المسح لما الشاشة ما تتغير. وإذا ما طلع نص يتقرا لفترة تقولك يمكن اللعبة تمنع لقطات الشاشة. والصفحة الرئيسية فيها بطاقة ترجمة بزر ابدأ / وقف.",
            listOf("translate", "translate the game to Arabic", "translate only the bottom", "always translate this game", "translate the screen once", "stop translating"), listOf("ترجم", "ترجم اللعبة للعربي", "ترجم الجزء السفلي بس", "ترجم هذي اللعبة دايما", "ترجم الشاشة الحين", "وقف الترجمة")),

        GuideTopic("reminders", "⏰", "Reminders", "التذكيرات",
            "Say \"remind me tomorrow at 8am to call Mum\", \"remind me on 5 December at 9 to renew the pass\", \"remind me to take my pills at 8\" or \"remind me in 2 days to pay rent\". The task can come before or after the time. A date with no time rings at 9:00; a time with no am/pm is the next one that comes. Ask \"what reminders do I have\" to hear them, and say \"cancel the pills reminder\" or \"cancel all my reminders\" to remove them (prayer reminders are never touched).",
            "قل \"ذكرني بكرة الساعة ٨ الصبح اشتري خبز\" أو \"ذكرني بعد يومين ادفع الايجار\" أو \"remind me on 5 December at 9 to renew the pass\". المهمة قبل الوقت أو بعده. تاريخ بدون ساعة يرن 9:00، وساعة بدون ص/م تكون أقرب وحدة جاية. اسأل \"شنو تذكيراتي\" عشان تسمعها، وقل \"الغي تذكير خبز\" أو \"الغي كل التذكيرات\" عشان تشيلها (تذكيرات الصلاة ما تنلمس).",
            listOf("remind me tomorrow at 8am to call Mum", "what reminders do I have", "cancel the Mum reminder"), listOf("ذكرني بكرة الساعة ٨ اشتري خبز", "شنو تذكيراتي", "الغي تذكير خبز")),

        GuideTopic("ink", "\u270E", "Her pink ink", "حبرها الوردي",
            "Say \"draw me a cat\", \"write hi on my screen\" or \"draw a diagram of how rain forms\". She sketches it over your screen in glowing pink (lines, circles, arrows, curves, words) without touching your apps, for 25 seconds, or until you say \"clear your drawing\". It uses your brain, so a stronger brain draws better. It needs the show-over-other-apps permission.",
            "قل \"ارسمي لي قطة\" أو \"write hi on my screen\" أو \"draw a diagram of how rain forms\". ترسمها فوق شاشتك بوردي متوهج (خطوط ودوائر وأسهم ومنحنيات وكلمات) بدون ما تلمس تطبيقاتك، ٢٥ ثانية أو لين تقول \"امسحي الرسمة\". تستخدم عقلك، فكل ما كان أقوى رسم أحسن. وتحتاج إذن الظهور فوق التطبيقات.",
            listOf("draw me a cat", "write hi on my screen", "clear your drawing"),
            listOf("ارسمي لي قطة", "ارسمي لي بيت", "امسحي الرسمة")),

        GuideTopic("gifs", "\u25A3", "Her GIFs", "جيفاتها",
            "Save GIFs in the Mods tab under HER GIFS (ADD A GIF; up to 60, 8 MB each). Then say \"send me a gif\" for a random one or \"send the cat gif\" for a named one, and it plays in her speech bubble. She can pick one herself when it suits, and rests 45 seconds between GIFs. She will not send one while hidden.",
            "احفظ جيفات بتبويب المودات قسم جيفاتها (أضف جيف؛ لين ٦٠ وكل واحد لين ٨ ميجا). بعدين قل \"ارسل جيف\" لواحد عشوائي أو \"send the cat gif\" لواحد باسمه، ويتحرك داخل فقاعة كلامها. وتقدر تختار هي واحد إذا يناسب، وترتاح ٤٥ ثانية بين الجيفات. وما ترسل وهي مخفية.",
            listOf("send me a gif", "send the cat gif"),
            listOf("ارسل جيف", "وريني جيف قطة")),

        GuideTopic("along", "\u25B6", "Watch this with me", "شاهد معي",
            "Say \"watch this with me\" while a video, stream or match is on and she follows the screen like a friend on the couch: a short reaction when something happens, nothing when it doesn't, and she remembers what she said so she does not repeat it. \"Stop watching with me\" ends it, and it ends alone after 90 minutes. It needs her accessibility permission. Turn Vision on (BRAIN tab) with a brain that can see and she watches the picture itself, not just its text.",
            "قل \"شاهد معي\" وفيه فيديو أو بث أو مباراة، وتتابع الشاشة مثل صديق جنبك: ردة فعل قصيرة إذا صار شي، وسكوت إذا ما صار، وتتذكر اللي قالته عشان ما تكرر. \"وقف المشاهدة\" توقفها، وتوقف لحالها بعد ٩٠ دقيقة. تحتاج صلاحية الوصول. شغّل الرؤية (تبويب العقل) مع عقل يشوف وتشاهد الصورة نفسها مب بس نصها.",
            listOf("watch this with me", "stop watching with me"),
            listOf("شاهد معي", "وقف المشاهدة")),

        GuideTopic("lists", "\u2630", "Lists: shopping and to-do", "القوائم: التسوق والمهام",
            "She keeps shopping, to-do and plain lists on the phone, no internet needed. Say or type:\n" +
                "• \"add milk to my shopping list\", \"add call mum to my to-do list\", \"add eggs to my list\".\n" +
                "• \"what's on my shopping list\" reads it out. \"remove milk from my list\" takes one off, \"clear my to-do list\" empties it.\n" +
                "On HOME the LISTS card shows them; tap an item to tick it off.",
            "تحفظ قوائم التسوق والمهام والقوائم العادية على الجوال بدون نت. قل أو اكتب:\n" +
                "• \"ضيف حليب لقائمة التسوق\"، \"add call mum to my to-do list\"، \"ضيف بيض لقائمتي\".\n" +
                "• \"شنو في قائمة التسوق\" تقراها لك. \"شيل حليب من القائمة\" تشيل واحد، و\"امسح القائمة\" تفضيها.\n" +
                "في الرئيسية بطاقة القوائم تعرضها؛ اضغط على العنصر لشطبه.",
            listOf("add milk to my shopping list", "what's on my list", "remove milk from my list"),
            listOf("ضيف حليب لقائمة التسوق", "شنو في قائمتي", "شيل حليب من القائمة")),

        GuideTopic("shard", "\u25C7", "Shard: move her to another device", "الشارد: انقلها لجهاز ثاني",
            "A shard is Capri in one .capri-shard file: her notes about you, personality, voice and look settings and your companions. MODS tab > SHARD:\n" +
                "• EXPORT SHARD saves it to Downloads.\n" +
                "• To put one on her, open the file from the MODS import button. She asks first, and saves who she is now inside the app so you can go back.\n" +
                "• Keys, accounts, tokens and addresses never go in, and anything shaped like a key is cut out of her notes. Shards made by the PC app open here too.",
            "الشارد هو كابري بملف واحد .capri-shard: ملاحظاتها عنك وشخصيتها وإعدادات صوتها وشكلها ورفقاءك. تبويب المودات ← الشارد:\n" +
                "• صدّر الشارد يحفظه بالتنزيلات.\n" +
                "• عشان تطبقه، افتح الملف من زر الاستيراد بالمودات. تسألك أول، وتحفظ نسخة من حالتها الحالية بالتطبيق عشان ترجع.\n" +
                "• المفاتيح والحسابات والتوكنات والعناوين ما تدخل أبداً، وأي شي شكله مفتاح ينشال من ملاحظاتها. وشاردات تطبيق البيسي تنفتح هنا بعد.",
            listOf("export shard"), listOf("صدّر الشارد")),

        GuideTopic("companions", "\u2740", "Companions", "الرفقاء",
            "A companion is a different character to talk to: its own name, personality, three greetings and extra wake names. MODS tab > COMPANIONS:\n" +
                "• ADD THE SAMPLE: Pip (a bright sidekick) or Bramble (a sleepy night owl).\n" +
                "• MAKE A COMPANION: pick one of five templates, change the name, names and greetings, press Make and wear.\n" +
                "• SAVE TO DOWNLOADS: makes a .capri-companion file you can share; packs from the PC app and from the mod browser import the same way.\n" +
                "• BACK TO CAPRI puts her back. A companion changes who talks and how; her safety lines and what she is allowed to do stay exactly the same, and the picture stays Capri on the phone.",
            "الرفيق شخصية ثانية تحچي وياها: اسمها وشخصيتها وثلاث تحيات وأسماء نداء إضافية. تبويب المودات ← الرفقاء:\n" +
                "• أضف النموذج: Pip (رفيق مرح) أو Bramble (بومة نعسانة).\n" +
                "• سوّ رفيق: اختار واحد من خمس قوالب، غيّر الاسم والأسماء والتحيات، واضغط سوّه والبسه.\n" +
                "• احفظ بالتنزيلات: يسوي ملف .capri-companion تشاركه؛ وحزم البيسي ومتصفح المودات تنستورد بنفس الطريقة.\n" +
                "• ارجع كابري ترجعها. الرفيق يغيّر منو يحچي وكيف؛ خطوط الأمان وصلاحياتها تبقى نفسها، والشكل يبقى كابري على الجوال.",
            listOf("(open MODS and scroll to COMPANIONS)"), listOf("(افتح المودات وانزل لـ الرفقاء)")),

        GuideTopic("privacy", "⛨", "Privacy and security", "الخصوصية والأمان",
            "• Privacy shield: card numbers, emails, phone numbers and codes are hidden from screen text before it goes to an online model.\n• Keys are encrypted with the Android Keystore; your library is encrypted too.\n• Password boxes are never read or typed into.\n• Risky taps are refused unless you asked.\n• Security Center (HOME tile) shows the state of all of this in one place, with fixes.",
            "• درع الخصوصية: أرقام البطاقات والايميلات والهواتف والأكواد تنخفي من نص الشاشة قبل لا يروح لموديل أونلاين.\n• المفاتيح مشفرة بـ Android Keystore؛ ومكتبتك مشفرة هم.\n• خانات كلمات المرور ما تنقرا ولا ينكتب بيها.\n• الضغطات الخطرة ترفضها إلا إذا انت طلبتها.\n• مركز الأمان (زر بالرئيسية) يعرض حالة كل هذا بمكان واحد وياه الحلول."),

        GuideTopic("fix", "⚠", "Something not working?", "في شي مو شغال؟",
            "• \"No such app\" or she can't open apps: Settings > Apps > Capri > Permissions > Installed apps (or Get installed apps) > Allow. Needed on Xiaomi, POCO, Oppo and some Samsung phones.\n• Accessibility turns itself off or is greyed out: App info > the three dots > Allow restricted settings, then turn it on again.\n• She stops after a while: let Capri ignore battery optimisation (HOME setup checklist).\n• No voice: pick another engine in the VOICE tab and press TEST VOICE.\n• No reply: BRAIN tab > CHECK shows why (wrong key, no internet...).\n• She doesn't react to \"play chess for me\": say it on the chess app's screen with the game open; she needs accessibility on.\n• A crash: MORE tab > SOMETHING WRONG? shows the last error you can copy and send.",
            "• «ما لقيت التطبيق» أو ما تقدر تفتح تطبيقات: الإعدادات ← التطبيقات ← Capri ← الأذونات ← التطبيقات المثبتة ← سماح. مطلوب على شاومي وبوكو وأوبو وبعض سامسونك.\n• صلاحية الوصول تطفي لحالها أو رمادية: معلومات التطبيق ← النقاط الثلاث ← السماح بالإعدادات المقيّدة، وبعدين شغّلها.\n• توقف بعد فترة: خلي كابري يتجاهل توفير البطارية (قائمة التجهيز بالرئيسية).\n• ما اكو صوت: اختار محرّك ثاني بتبويب الصوت واضغط تجربة الصوت.\n• ما ترد: تبويب العقل ← فحص يبين السبب (مفتاح غلط، ما اكو نت...).\n• ما تتفاعل مع «العب عني شطرنج»: كولها وانت بشاشة تطبيق الشطرنج واللعبة مفتوحة؛ وتحتاج صلاحية الوصول شغالة.\n• كراش: تبويب المزيد ← في مشكلة؟ يعرض آخر خطأ تنسخه وتبعثه."),

        GuideTopic("more", "☰", "Widget, plugin API and backup", "الودجت وواجهة الإضافات والنسخ الاحتياطي",
            "• Home-screen widget: shows awake or asleep and waiting reminders; tap opens her.\n• Plugin API (off by default, switch it on in MORE): other apps such as Tasker or MacroDroid can make her say or answer something.\n• Backup: save and load your settings to a file in MORE. Settings carry over when you install a new version on top of the old one.",
            "• ودجت الشاشة الرئيسية: يبين صاحية أو نايمة والتذكيرات المنتظرة؛ ضغطة تفتحها.\n• واجهة الإضافات (مطفية افتراضياً، شغّلها من المزيد): تطبيقات ثانية مثل Tasker وMacroDroid تخليها تحچي أو تجاوب.\n• النسخ الاحتياطي: احفظ وحمّل إعداداتك بملف من المزيد. الإعدادات تبقى إذا ثبّت نسخة جديدة فوق القديمة.")
    )

    private fun norm(s: String): String = s.lowercase()
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
        .replace(Regex("[\\u064B-\\u0652]"), "")

    /** Topics matching every word of [q] (title counts double), best first. Empty query returns all topics in order. */
    fun search(q: String, ar: Boolean): List<GuideTopic> {
        val words = norm(q).split(Regex("\\s+")).filter { it.length >= 2 }
        if (words.isEmpty()) return topics
        return topics.map { t ->
            val title = norm(t.en + " " + t.ar)
            val all = norm(t.en + " " + t.ar + " " + t.bodyEn + " " + t.bodyAr + " " + t.tryEn.joinToString(" ") + " " + t.tryAr.joinToString(" "))
            val hit = words.all { all.contains(it) }
            Pair(t, if (!hit) 0 else 1 + words.count { title.contains(it) } * 2)
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }

    private val aboutApp = Regex("how do i|how to|where (?:is|do|can)|settings?|capri|this app|set ?up|كيف|شلون|وين|اعدادات|التطبيق|كابري|اشغل|افعل", RegexOption.IGNORE_CASE)

    /** When the question is about using Capri herself, the best-matching guide topic rides along so she answers from facts, not guesses. */
    fun context(q: String): String {
        if (!aboutApp.containsMatchIn(norm(q))) return ""
        val words = norm(q).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 4 }.toSet()
        if (words.size < 2) return ""
        val best = topics.map { t -> val all = norm(t.en + " " + t.ar + " " + t.bodyEn + " " + t.bodyAr); val title = norm(t.en + " " + t.ar)
                Triple(t, words.count { all.contains(it) }, words.count { title.contains(it) }) }
            .filter { it.second >= 3 }.map { Pair(it.first, it.second + 4 * it.third) }.maxByOrNull { it.second } ?: return ""
        return "\nFrom Capri's own guide (use only if the question is about using Capri):\n- " + best.first.en + ": " + best.first.bodyEn.take(700).replace('\n', ' ')
    }

    fun find(id: String): GuideTopic? = topics.firstOrNull { it.id == id }
}
