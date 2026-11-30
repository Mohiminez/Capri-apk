package app.capri.mobile

/**
 * What changed, shown once after an update (like capri-desktop's News) and kept under Settings > WHAT'S NEW.
 * [VERSION] is bumped by hand when there is real news, not on every build, so the build number never makes it pop up for nothing.
 * Pure, so it is unit tested.
 */
object WhatsNew {
    const val VERSION = 60

    class Item(val en: String, val ar: String)

    val items = listOf(
        Item("Version 0.6. The look is rebuilt around who she is: Capri from Cyberpunk Edgerunners, an Arasaka construct living in Night City. Dark glass panels with cut corners and neon edges, red Arasaka glow and scanlines, mono tags like // HOST BOND and // PRAYER SYNC, and no more system title bar. Home: her portrait, the greeting, the date and Hijri date; the next prayer; your token ring; reminders; eight quick shortcuts. All four Mainframe looks still work, and settings search and jumping to a section work as before.",
            "الإصدار 0.6. الشكل انبنى على شخصيتها: كابري من Cyberpunk Edgerunners، كيان من أراساكا يعيش في نايت سيتي. لوحات زجاج داكن بزوايا مقطوعة وحواف نيون، توهج أحمر أراساكا وخطوط مسح، وعناوين صغيرة مثل // HOST BOND و// PRAYER SYNC، وانشال شريط العنوان حق النظام. الرئيسية: صورتها والتحية والتاريخ والهجري؛ الصلاة الجاية؛ حلقة التوكن؛ التذكيرات؛ وثمانية اختصارات. مظاهر الواجهة الأربعة تشتغل وبحث الإعدادات مثل قبل."),
        Item("Mods no longer clash. Two mods with the same internal name used to overwrite each other, and two full skins used to mix their sprites; now every install gets its own name, and only the newest full skin is used (accessories still stack on top).",
            "المودات ما عادت تتعارض. مودين بنفس الاسم الداخلي كانوا يمسحون بعض، وسكنين كاملين كانوا يخلطون الصور؛ الحين كل تثبيت ياخذ اسم خاص، وما يشتغل إلا أحدث سكن كامل (والإضافات تنحط فوقه)."),
        Item("Prayer asks got smarter: \"how many days until Ramadan\" (also Eid al-Fitr, Eid al-Adha, Ashura, the Hijri new year) with the date, \"when is iftar\" and \"when is suhoor\", and you can set it by voice: \"my city is Basra\", \"remind me about prayers\", \"stop prayer reminders\". She also tells you once a day when you reach 90% and 100% of your own token budget.",
            "أسئلة الصلاة صارت أذكى: \"كم باقي على رمضان\" (وعيد الفطر والأضحى وعاشوراء ورأس السنة الهجرية) مع التاريخ، و\"متى الإفطار\" و\"وقت السحور\"، وتقدر تضبطها بالصوت: \"مدينتي البصرة\"، \"ذكرني بالصلاة\"، \"وقف تذكير الصلاة\". وتنبهك مرة باليوم لما توصل ٩٠٪ و١٠٠٪ من ميزانية التوكن."),
        Item("AI usage panel (Brain tab, top): tokens used today and over 7 days, per provider, counted from what the provider really reports for every answer (chat, games, phone jobs, translation). Where the provider says what is left (Groq, OpenAI, Mistral...) it shows that; and you can set your own daily token budget to see a bar and what is left. Versions now look like other apps: 0.7 for the next big update, 0.6.1 for a fix.",
            "لوحة استهلاك الذكاء (تبويب العقل، فوق): التوكن المستخدم اليوم وخلال ٧ أيام، لكل مزوّد، محسوب من اللي يرجّعه المزوّد فعلاً مع كل رد (محادثة، ألعاب، مهام الجوال، ترجمة). وإذا المزوّد يقول وش المتبقي (Groq وOpenAI وMistral...) يعرضه؛ وتقدر تحدد ميزانية يومية خاصة بك عشان يطلع شريط والمتبقي. والإصدارات الحين مثل باقي التطبيقات: ٠.٧ للتحديث الجاي، و٠.٦.١ لإصلاح."),
        Item("Mod browser now shows a preview picture for each skin and mod, says in plain words what installing it does (skin, settings mod, companion) and what happens afterwards, and has a button that translates a mod's English description into Arabic with her brain. Installed mods also say what they change. Versions look like normal apps now, and we are still in the 0.x test stage (this one is 0.6).",
            "متصفح المودات الحين يعرض صورة معاينة لكل سكن ومود، ويشرح بالعربي وش يسوي التثبيت (سكن، مود إعدادات، رفيق) وشنو يصير بعده، وفيه زر يترجم وصف المود من الإنجليزي للعربي بعقلها. والمودات المثبتة تقول وش تغيّر. والإصدارات صارت مثل التطبيقات العادية ولسه بمرحلة التجارب 0.x (هذا 0.6)."),
        Item("Prayer reminders: turn on \"Remind me at each prayer\" (Mods tab > Prayer) and she sends a notification and says it when the time comes, or 5, 10 or 15 minutes before. They are put back after a restart and topped up every day.",
            "تذكير الصلاة: فعّل \"ذكّرني عند كل صلاة\" (تبويب المودات ← الصلاة) وتجيك إشعار وتقولها بوقتها، أو قبلها بـ5 أو 10 أو 15 دقيقة. ترجع بعد إعادة التشغيل وتتجدد كل يوم."),
        Item("Shard (new in capri-desktop, now here): export her as one .capri-shard file with her notes about you, personality, voice and look settings and your companions, and open it on another phone (or a PC shard here) to put her on it. She asks first and keeps a copy of who she was. Keys and tokens never go in.",
            "الشارد (جديد بالأصلي وصار عندك): صدّرها بملف واحد .capri-shard فيه ملاحظاتها عنك وشخصيتها وإعدادات صوتها وشكلها ورفقاءك، وافتحه على جوال ثاني (أو شارد من البيسي) عشان تنقلها. تسألك قبل وتحفظ نسخة من حالتها. المفاتيح والتوكنات ما تدخل أبداً."),
        Item("Prayer times, qibla and the Hijri date, fully offline (no internet, no location): pick your city and method in the Mods tab, then ask \"prayer times\", \"next prayer\", \"when is maghrib\", \"qibla\" or \"hijri date\". 26 Iraqi and Gulf cities plus 8 methods (Umm al-Qura, Gulf, Kuwait, Qatar, Jafari...) and Hanafi Asr. Calculated from the sun, so check your mosque for the exact minute.",
            "مواقيت الصلاة والقبلة والتاريخ الهجري بدون نت وبدون موقع: اختار مدينتك والطريقة من تبويب المودات، وبعدين اسأل \"مواقيت الصلاة\" أو \"الصلاة الجاية\" أو \"متى المغرب\" أو \"القبلة\" أو \"التاريخ الهجري\". ٢٦ مدينة عراقية وخليجية و٨ طرق حساب والعصر الحنفي. الحساب من الشمس، فتأكد من مسجدك للدقيقة الدقيقة."),
        Item("She now answers maths on her own, instantly and offline: \"15% of 240\", \"2+3*4\", \"5 miles to km\", \"98.6 f to c\", \"1024 mb to gb\" (works in Arabic too, with Arabic digits). Also \"flip a coin\", \"roll a d20\", \"pick a number between 1 and 10\", \"choose between pizza or burgers\", and \"what did you do lately?\" lists her recent actions.",
            "صارت تحل الحسابات بنفسها فوراً وبدون نت: «١٥٪ من ٢٤٠»، «٢+٣*٤»، «5 miles to km»، «98.6 f to c»، «1024 mb to gb» (وبالعربي بعد مع الأرقام العربية). وكمان: «اقلبي عملة»، «ارمي النرد»، «رقم عشوائي بين 1 و 10»، «اختاري بين البيتزا او البرجر»، و«وش سويتي؟» تعرض آخر أفعالها."),
        Item("Say \"undo that\" (or \"put it back\") and she puts back the last torch or volume change she made (within 15 minutes). A companion's own speaking pace is used for her voice.",
            "قل «تراجع» أو «رجعها» وترجّع آخر تغيير سوته بالكشاف أو الصوت (خلال 15 دقيقة). وسرعة كلام الرفيق تنطبق على صوتها."),
        Item("Say the kind of app instead of its name: \"open my browser\", \"my music\", \"my chat\", \"my maps\". She opens the one you use most (she learns from what you open through her). Two sample companions, Pip and Bramble, can be added with one press, and a worn companion's name shows in the chess card.",
            "قل نوع التطبيق بدل اسمه: «افتح المتصفح»، «الموسيقى»، «الشات»، «الخرائط». تفتح اللي تستخدمه أكثر (تتعلم من اللي تفتحه عن طريقها). وفي رفيقين نموذجيين، Pip وBramble، تضيفهم بضغطة، واسم الرفيق اللي لابسه يطلع ببطاقة الشطرنج."),
        Item("Companions: wear a different character (own name, personality, greetings and wake names). Make one in the app from five templates, import a .capri-companion pack from the PC, or install one from the mod browser. Her safety lines still apply; the picture stays Capri.",
            "الرفقاء: البس شخصية ثانية (اسم وشخصية وتحيات وأسماء نداء). سوّ واحد من التطبيق من خمس قوالب، أو استورد حزمة .capri-companion من البيسي، أو ثبّت واحد من متصفح المودات. خطوط الأمان تبقى شغالة والشكل يبقى كابري."),
        Item("Chess screen redesigned: Capri has her own card (face, level, what she has taken, what she says), your bar sits under the board with captured pieces and the material lead, a status pill changes colour for check / her turn / game over, the moves scroll along a strip with the opening's name, and the five main buttons are in one row. Five board looks (Neon, Classic, Wood, Ice, Midnight) under MORE, plus flip the board and copy the game as PGN.",
            "شاشة الشطرنج انعاد تصميمها: كابري لها بطاقتها (وجهها، مستواها، اللي أكلته، وكلامها)، وشريطك تحت الرقعة فيه القطع اللي أكلتها والفرق بالمادة، وشريط حالة يتغير لونه (كش / دورها / نهاية اللعبة)، والنقلات تمر بشريط مع اسم الافتتاحية، والأزرار الخمسة الأساسية بصف واحد. وخمس أشكال للرقعة (نيون، كلاسيك، خشب، جليد، منتصف الليل) تحت «المزيد»، مع قلب الرقعة ونسخ اللعبة بصيغة PGN."),
        Item("Chess coach: the review now has an eval graph and a \"Train my mistakes\" button that replays your worst positions as puzzles. Hint is gentler (first press names the piece, second shows the move). You can resign or offer a draw (she accepts only when she is not better).",
            "مدرّب الشطرنج: المراجعة فيها رسم بياني للتقييم وزر \"تدرّب على أخطائي\" يعيد أسوأ مواقفك كتمارين. التلميح صار ألطف (أول ضغطة تسمّي القطعة وتاني ضغطة تبيّن النقلة). وتقدر تستسلم أو تعرض تعادل (تقبل بس إذا ما هي أحسن)."),
        Item("Chess: REVIEW THE GAME grades every move (best, good, inaccuracy, mistake, blunder), gives you and Capri an accuracy percentage and lists the moves that cost the most with the better move. The board also names the opening (Ruy Lopez, Sicilian Najdorf, Queen's Gambit...).",
            "الشطرنج: زر \"راجع اللعبة\" يقيّم كل نقلة (ممتازة، كويسة، دقة ناقصة، غلطة، فادحة)، ويعطيك ولكابري نسبة دقة، ويعرض النقلات اللي كلّفت أكثر مع الأفضل. واللوحة تسمّي الافتتاحية (روي لوبيز، سيسيليان ناجدورف، قمبيت الملكة...)."),
        Item("Chess: five levels now (Easy, Medium, Club, Hard, Master). Hard used to be full strength, so the jump from Medium was huge; Club fills the gap and Hard is about 2000.",
            "الشطرنج: خمس مستويات (سهل، متوسط، نادي، صعب، خبير). الصعب كان بكامل قوة المحرك فكان فيه قفزة كبيرة من المتوسط، فالنادي يسدّ الفجوة والصعب صار تقريباً ٢٠٠٠."),
        Item("Mod browser: browse the community capri-mods list inside the app, search it, and install skins and settings mods with one press (Mods tab).",
            "متصفح المودات: تتصفح قائمة مودات الناس داخل التطبيق، تبحث، وتثبّت السكنات ومودات الإعدادات بضغطة وحدة (تبويب المودات)."),
        Item("Her tap pill (TYPE | TALK) is now drawn exactly like the PC version, with the same glitch-in, and tapping her reacts like the PC: she wakes if asleep, lets go if hanging, otherwise she glitches.",
            "قائمة الضغطة (كتابة | مايك) صارت مرسومة نفس البيسي بالضبط ومعها تشويش الظهور، والضغطة عليها تتصرف مثل البيسي: تصحى إذا نايمة، تنزل إذا معلّقة، وإلا تسوي glitch."),
        Item("App colours: Night City, Black, White and Grey, the same four Mainframe looks as the desktop (Settings > Her look).",
            "ألوان التطبيق: Night City وBlack وWhite وGrey، نفس أربعة ثيمات المين فريم في البيسي (الإعدادات > شكلها)."),
        Item("Sounds: the desktop's six chime sets (Glass, Pulse, Air, Shard, Burst, Crush) with volume and a switch for each chime.",
            "الأصوات: مجموعات التنبيه الست حق البيسي (Glass وPulse وAir وShard وBurst وCrush) مع مستوى الصوت ومفتاح لكل صوت."),
        Item("Pop-ins: Rarely, Sometimes or Often, or exact shortest and longest waits. Game comments: Off, Events only or Chatty.",
            "الإطلالات: نادراً أو أحياناً أو كثير، أو أقصر وأطول انتظار بالدقايق. تعليقها على الألعاب: طافي أو الأحداث بس أو كثيرة الكلام."),
        Item("Replies: choose how long her replies run, how much of the chat she remembers, and how long her bubbles stay up (Settings > Her tone).",
            "الردود: اختر طول ردودها، قد إيش تتذكر من المحادثة، وكم تبقى فقاعتها ظاهرة (الإعدادات > أسلوبها)."),
        Item("She looks after you: water, stretch, rest your eyes, bedtime, meals, game breaks. Say \"start the stopwatch\" and she times it. If you say something worrying, she answers herself with a warm line and a helpline.",
            "تهتم فيك: موية، تمطّط، راحة عيون، نوم، أكل، استراحة ألعاب. قل \"شغّل ساعة التوقيت\" وتحسبها لك. وإذا قلت شي يقلق، ترد بنفسها بكلمة دافية ورقم مساعدة."),
        Item("While she works on a job or plays a game for you, say \"stop\" to cancel it, or \"how's it going\" and she tells you where she is.",
            "وهي تشتغل على مهمة أو تلعب عنك، قل \"وقف\" عشان تلغيها، أو \"وين وصلت\" وتقول لك وين وصلت."),
        Item("Skins stack: turn on several .capri-skin files and they layer, newest on top. Her sitting and lying clips are now 60 frames at 30 fps like the PC. She glitches in with red tendrils when she starts.",
            "السكنات تتراكم: فعّل عدة سكنات وتتطبق فوق بعض، الأحدث فوق. حركات جلوسها واستلقائها صارت 60 إطار بسرعة 30 مثل البيسي. وتدخل بتشويش وخيوط حمراء لما تشتغل."),
        Item("Settings home shows roughly how many tokens you used today and this week.",
            "الرئيسية تعرض تقريباً كم توكن استخدمت اليوم وهالأسبوع.")
    )

    fun text(ar: Boolean): String = items.joinToString("\n\n") { "• " + (if (ar) it.ar else it.en) }

    /** Show it when the person has not seen this version of the news, except on a brand new install (nothing to have changed from). */
    fun due(seen: Int, fresh: Boolean): Boolean = !fresh && seen != VERSION
}
