package app.capri.mobile

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.util.Linkify
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

// The HANDS tab
// Moved out of MainActivity.kt so each file stays a size a person can hold in their head; they are extensions of MainActivity.

internal fun MainActivity.buildHands() {
    val a = section(t("ACCESSIBILITY", "صلاحية الوصول"))
    val st = body(a, "", 16f, Night.white, true)
    refreshers.add {
        st.text = when {
            CapriAccess.instance != null -> "\u25CF " + t("ON: she can see and use your phone", "شغّال: تقدر تشوف وتستخدم جوالك")
            CapriAccess.enabledInSettings(this) -> "\u25D0 " + t("Switched on but not connected. Press RECONNECT below.", "مشغّلة بس مو متصلة. اضغط إعادة الاتصال تحت.")
            else -> "\u25CB " + t("OFF", "مطفي")
        }
    }
    btn(a, t("RECONNECT HER HANDS", "إعادة اتصال اليدين")) {
        if (CapriAccess.instance != null) toast(t("Already connected.", "متصلة أصلاً."))
        else if (!CapriAccess.enabledInSettings(this)) toast(t("Switch her on in accessibility settings first.", "شغّلها من إعدادات إمكانية الوصول أول."))
        else {
            CapriAccess.rebind(this)
            toast(t("Reconnecting...", "أعيد الاتصال..."))
            page.postDelayed({ refresh() }, 2500)
        }
    }
    note(a, t("With it she reads your screen, taps, types and scrolls with her own cursor, and takes screenshots.\n\nTo turn it on: 1) Open app info, tap the three dots and choose Allow restricted settings (Android 13+). 2) Open accessibility settings, find Capri under Installed apps and switch it on.\n\nOn POCO or Xiaomi phones also open app info > Other permissions and allow Display pop-up windows while running in the background and Start in the background, and set battery to No restrictions.",
        "بها تقرأ شاشتك وتضغط وتكتب وتسحب بمؤشرها هي وتاخذ لقطات شاشة.\n\nلتشغيلها: ١) افتح «معلومات التطبيق» واضغط النقاط الثلاث واختر «السماح بالإعدادات المقيّدة» (أندرويد ١٣ وما فوق). ٢) افتح إعدادات «إمكانية الوصول»، وابحث عن كابري تحت «التطبيقات المثبّتة» وشغّلها.\n\nإذا كان جوالك POCO أو Xiaomi: من معلومات التطبيق > الأذونات الأخرى فعّل «عرض النوافذ المنبثقة أثناء التشغيل في الخلفية» و«البدء في الخلفية»، وخلّ البطارية «بدون قيود»."))
    btn(a, t("1. OPEN APP INFO", "١. معلومات التطبيق")) { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
    btn(a, t("2. OPEN ACCESSIBILITY SETTINGS", "٢. إعدادات إمكانية الوصول"), true) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

    shizukuSection()

    val tools = section(t("TOOLS SHE MAY USE", "الأدوات المسموحة لها"), false)
    note(tools, t("Switch off anything you don't want her touching, on top of the Security level.", "أطفئ أي شي ما تبيها تستخدمه، فوق مستوى الأمان."))
    toggle(tools, t("Open apps and links", "فتح التطبيقات والروابط"), "tool_apps", true)
    toggle(tools, t("Look at my screen", "رؤية شاشتي"), "tool_screen", true)
    toggle(tools, t("Tap, type, scroll and jobs", "الضغط والكتابة والسحب والمهام"), "tool_control", true)
    toggle(tools, t("Music, media and volume", "الموسيقى والميديا والصوت"), "tool_media", true)
    toggle(tools, t("Timers, alarms and reminders", "المؤقتات والمنبهات والتذكيرات"), "tool_alerts", true)
    toggle(tools, t("Torch, maps, search and clipboard", "الكشاف والخرائط والبحث والحافظة"), "tool_device", true)
    toggle(tools, t("She searches the web by herself when she's not sure (reads results and the top page)", "تبحث بالنت لحالها لما ما تكون متأكدة (تقرأ النتائج وأول صفحة)"), "tool_web", true)
    toggle(tools, t("Deep thinking: she reasons harder on maths, code and decisions (slower, uses more of your key)", "تفكير عميق: تفكر أكثر بالحسابات والكود والقرارات (أبطأ وتستهلك مفتاحك أكثر)"), "deep", false)
    toggle(tools, t("Fresh context: every question starts from an empty conversation (no old answers leak in; the chat on screen stays)", "سياق نظيف: كل سؤال يبدأ من الصفر (ما تتداخل الأجوبة القديمة؛ المحادثة على الشاشة تبقى)"), FreshContext.PREF, false)
    edit(tools, t("City for her daily briefing (say \"briefing\")", "مدينة ملخص اليوم (قل \"ملخص اليوم\")"), prefs.getS("briefCity", "")) { prefs.putS("briefCity", it) }
    toggle(tools, t("Weather, Wikipedia and what's playing", "الطقس وويكيبيديا والأغنية الحالية"), "tool_lookup", true)
    btn(tools, t("TEST HER HANDS", "اختبار اليدين"), true) {
        if (CapriAccess.instance == null) toast(t("Turn on accessibility first.", "شغّل صلاحية الوصول أول."))
        else if (!Settings.canDrawOverlays(this)) toast(t("Allow floating over apps first.", "اسمح بالظهور فوق التطبيقات أول."))
        else startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_TEST))
    }

    val w = section(t("WATCHING", "المراقبة"))
    toggle(w, t("She watches my screen and comments (uses your key)", "تراقب شاشتي وتعلّق (تستهلك مفتاحك)"), "watch", false)
    slider(w, t("Seconds between glances", "الثواني بين كل نظرة"), "watchSecs", 20, 180, 60)
    toggle(w, t("Send screenshots too, not just screen text (needs a model that sees images)", "أرسل لقطات شاشة وليس النص فقط (يحتاج موديل يفهم الصور)"), "vision", false)
    toggle(w, t("Show me a short plan and wait for my yes before bigger phone jobs", "اعرض لي خطة قصيرة وانتظر موافقتي قبل المهام الكبيرة على الجوال"), "planFirst", true)
    toggle(w, t("Privacy shield: hide card numbers, emails, phone numbers and codes from the screen text before it goes to an online model", "درع الخصوصية: أخفي أرقام البطاقات والايميلات والأرقام والرموز من نص الشاشة قبل ما يروح لموديل أونلاين"), "shield", true)
    note(w, t("Game mode (Home tab) makes her comment only while a game is open. Online brains receive what is on your screen when she looks; password fields are never read. The offline model keeps everything on the phone.",
        "وضع اللعب (في الرئيسية) يخليها تعلّق فقط وقت ما تكون لعبة مفتوحة. المزوّدات الأونلاين تستلم اللي على شاشتك لما تشوف، وحقول كلمات المرور ما تنقرأ أبداً. الموديل المحلي يبقي كل شي على جوالك."))

    body(w, t("WATCH ALONG (say: watch this with me)", "تفرّج معي (قول: تفرج معي)"), 14f, muted)
    slider(w, t("How often she looks (seconds)", "كل كم ثانية تطالع"), "alongEvery", 10, 300, Along.LOOK_SECONDS)
    slider(w, t("Least time between her comments (seconds)", "أقل وقت بين تعليقاتها (ثواني)"), "alongGap", 10, 600, Along.GAP_SECONDS)
    slider(w, t("Stops by itself after (minutes)", "توقف لحالها بعد (دقايق)"), "alongMinutes", 5, 180, Along.MAX_MINUTES)
    note(w, t("She skips the brain when the screen did not change, keeps quiet for 10 seconds after you talk, and remembers what she saw so you can ask about it. Say: less of that, to stop a kind of comment.", "تتخطى العقل إذا الشاشة ما تغيرت، وتسكت ١٠ ثواني بعد ما تحچي، وتتذكر اللي شافته عشان تسألها عنه. قول: قللي من هالنوع، توقف نوع تعليق."))

    val tr = section(t("TRANSLATE STORY GAMES", "ترجمة ألعاب القصص"))
    note(tr, t("Say \"translate\" while you play. She reads the story on the screen and shows only the new lines, as \"Name: translation\".", "قل \"ترجم\" وأنت تلعب. تقرأ القصة من الشاشة وتعرض الجديد بس: \"الاسم: الترجمة\"."))
    tr.addView(tagLine("// BASICS", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
    val langNames = listOf("", "Arabic", "English", "French", "Spanish", "German", "Turkish", "Russian", "Japanese", "Korean", "Chinese", "Persian", "Kurdish", "Hindi", "Italian", "Portuguese")
    val langLabels = listOf(t("My language", "لغتي"), "العربية", "English", "Français", "Español", "Deutsch", "Türkçe", "Русский", "日本語", "한국어", "中文", "فارسی", "کوردی", "हिन्दी", "Italiano", "Português")
    body(tr, t("Translate into", "الترجمة إلى"), 13f, muted)
    spin(tr, langLabels, langNames.indexOf(prefs.getS("translateTo", "")).coerceAtLeast(0)) { prefs.putS("translateTo", langNames[it]) }
    body(tr, t("Translate with", "الترجمة بواسطة"), 13f, muted)
    spin(tr, listOf(t("Automatic (the phone reads the picture and translates; her brain for text it can read)", "تلقائي (الجوال يقرأ الصورة ويترجم؛ وعقلها للنص اللي يتقرا)"), t("Her brain only (best for dialogue, needs internet and uses your key)", "عقلها بس (الأفضل للحوار، يحتاج نت ويستهلك مفتاحك)"), t("The phone only (free, private, works with no internet after a one-time pack)", "الجوال بس (مجاني وخاص ويشتغل بدون نت بعد حزمة مرة وحدة)")), prefs.getI("translateEngine", 0)) { prefs.putI("translateEngine", it) }
    body(tr, t("Show it as", "طريقة العرض"), 13f, muted)
    spin(tr, listOf(t("Subtitle bar (like a film)", "شريط ترجمة (مثل الأفلام)"), t("Her speech bubble", "فقاعة كلامها"), t("Right on the screen over the original words (like a camera translator)", "على الشاشة فوق الكلام الأصلي مباشرة (مثل مترجم الكاميرا)")), prefs.getI("translateStyle", 0)) { prefs.putI("translateStyle", it) }
    body(tr, t("Arabic style (her brain's translation)", "أسلوب العربي (ترجمة عقلها)"), 13f, muted)
    spin(tr, listOf(t("Clear standard Arabic", "فصحى واضحة وسهلة"), t("Gulf / Iraqi colloquial", "عامية خليجية / عراقية")), prefs.getI("translateDialect", 0)) { prefs.putI("translateDialect", it) }
    tr.addView(tagLine("// READING", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
    body(tr, t("The game's text is in", "نص اللعبة بلغة"), 13f, muted)
    val fromNames = listOf("", "English", "Japanese", "Korean", "Chinese", "French", "Spanish", "German", "Russian", "Turkish", "Italian", "Portuguese")
    val fromLabels = listOf(t("Detect it myself", "اكتشفها بنفسك"), "English", "日本語", "한국어", "中文", "Français", "Español", "Deutsch", "Русский", "Türkçe", "Italiano", "Português")
    spin(tr, fromLabels, fromNames.indexOf(prefs.getS("translateFrom", "")).coerceAtLeast(0)) { prefs.putS("translateFrom", fromNames[it]) }
    body(tr, t("Which part of the screen to read", "أي جزء من الشاشة تقرأ"), 13f, muted)
    spin(tr, listOf(t("The whole screen", "كل الشاشة"), t("Bottom half (dialogue boxes)", "النص السفلي (صناديق الحوار)"), t("Bottom third", "الثلث السفلي"), t("Top half", "النص العلوي"), t("Middle band", "الشريط الأوسط")), prefs.getI("translateArea", 0)) { prefs.putI("translateArea", it) }
    note(tr, t("A smaller area reads faster, ignores the HUD and is sharper. Per game: say \"translate only the bottom\" inside the game.", "منطقة أصغر أسرع وأوضح وتتجاهل الواجهة. لكل لعبة: قل \"ترجم الجزء السفلي بس\" داخل اللعبة."))
    body(tr, t("How often she looks", "كل كم تشوف"), 13f, muted)
    spin(tr, listOf(t("Fast (2 s, uses more battery)", "سريع (ثانيتين، يصرف بطارية أكثر)"), t("Normal (3 s)", "عادي (3 ثواني)"), t("Slow (5 s, saves battery)", "بطيء (5 ثواني، يوفر بطارية)")), prefs.getI("translateSpeed", 1)) { prefs.putI("translateSpeed", it) }
    body(tr, t("Texts to ignore (one per line), like TAP TO CONTINUE or your player name", "نصوص تتجاهلها (سطر لكل واحد) مثل TAP TO CONTINUE أو اسمك باللعبة"), 13f, muted)
    tr.addView(EditText(this).apply {
        setHint("TAP TO CONTINUE\nAUTO\nSKIP"); setText(prefs.getS("translateIgnore", "")); setTextColor(Night.white); setHintTextColor(Night.faint); textSize = 14f
        setSingleLine(false); minLines = 2; gravity = Gravity.TOP
        addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { prefs.putS("translateIgnore", e?.toString() ?: "") }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
    })
    btn(tr, t("DOWNLOAD LANGUAGE PACKS NOW (English, Japanese, Korean, Chinese)", "نزّل حزم اللغات الحين (إنجليزي، ياباني، كوري، صيني)")) {
        val to = Lens.tag(prefs.getS("translateTo", "").ifBlank { Translate.defaultTarget(L.ar) })
        if (to == null) toast(t("The on-phone translator doesn't have this language; her brain will do it.", "مترجم الجوال ما عنده هذي اللغة؛ عقلها بيترجم."))
        else {
            toast(t("Downloading... keep the app open. About 30 MB per language.", "جاري التنزيل... خلك في التطبيق. حوالي 30 ميجا لكل لغة."))
            Thread {
                var ok = 0
                for (src in listOf("en", "ja", "ko", "zh")) if (src != to && OfflineTranslate.prepare(src, to, 300)) ok++
                runOnUiThread { toast(t("Language packs ready: $ok", "حزم اللغات الجاهزة: $ok")) }
            }.start()
        }
    }
    note(tr, t("Packs are downloaded once (needs internet), after that the phone translates by itself.", "الحزم تنزل مرة وحدة (تحتاج نت)، وبعدها الجوال يترجم لحاله."))
    tr.addView(tagLine("// LOOK", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
    body(tr, t("Text size", "حجم الخط"), 13f, muted)
    spin(tr, listOf(t("Small", "صغير"), t("Medium", "وسط"), t("Large", "كبير")), prefs.getI("translateSize", 1)) { prefs.putI("translateSize", it) }
    body(tr, t("Bar position", "مكان الشريط"), 13f, muted)
    spin(tr, listOf(t("Bottom", "تحت"), t("Higher up (above game buttons)", "أعلى (فوق أزرار اللعبة)")), prefs.getI("translatePos", 0)) { prefs.putI("translatePos", it) }
    slider(tr, t("Seconds the bar stays after the last line", "ثواني بقاء الشريط بعد آخر سطر"), "translateHold", 8, 120, 30)
    toggle(tr, t("Show the original wording too, in [brackets]", "اعرض النص الأصلي كمان بين [أقواس]"), "translateBi", false)
    toggle(tr, t("Read the translation out loud", "اقرأ الترجمة بصوت عالي"), "translateSpeak", false)
    tr.addView(tagLine("// QUALITY", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
    toggle(tr, t("Let her brain polish the phone's quick translation a moment later (better meaning and flow)", "خلّ عقلها يحسّن ترجمة الجوال السريعة بعد لحظة (معنى وسلاسة أحسن)"), "translatePolish", true)
    body(tr, t("My words (one per line: term = translation), like names and skills", "مصطلحاتي (سطر لكل واحد: الكلمة = الترجمة) مثل الأسماء والمهارات"), 13f, muted)
    tr.addView(EditText(this).apply {
        setHint("Mira = ميرا\nShadow Blade = نصل الظل"); setText(prefs.getS("translateGlossary", "")); setTextColor(Night.white); setHintTextColor(Night.faint); textSize = 14f
        setSingleLine(false); minLines = 3; gravity = Gravity.TOP
        addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { prefs.putS("translateGlossary", e?.toString() ?: "") }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
    })
    tr.addView(tagLine("// AUTO GAMES", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
    val autoBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    tr.addView(autoBox)
    fun fillAuto() {
        autoBox.removeAllViews()
        val apps = Translate.autoApps(prefs.getS("translateApps", ""))
        if (apps.isEmpty()) note(autoBox, t("No games on the auto list. Open a game and say \"always translate this game\", and she will translate it by herself every time you open it.", "ما في ألعاب بقائمة الترجمة التلقائية. افتح لعبة وقل \"ترجم هذي اللعبة دايما\" وتترجمها لحالها كل ما تفتحها."))
        else {
            body(autoBox, t("Translated automatically:", "تترجمها تلقائيا:"), 13f, muted)
            for (pkg in apps) {
                val label = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
                btn(autoBox, t("REMOVE ", "شيل ") + label) { prefs.putS("translateApps", Translate.removeApp(prefs.getS("translateApps", ""), pkg)); fillAuto() }
            }
        }
    }
    fillAuto()
    refreshers.add { fillAuto() }
    tr.addView(tagLine("// LOG", Night.alpha(Night.pink, 220)).apply { setPadding(0, dp(14), 0, dp(2)) })
    val logBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    tr.addView(logBox)
    fun fillLog() {
        logBox.removeAllViews()
        val last = TranslateLog.last(prefs.getS("translateLog", ""), 30)
        body(logBox, t("What she translated lately (newest at the bottom)", "آخر شي ترجمته (الأحدث تحت)"), 13f, muted)
        if (last.isEmpty()) note(logBox, t("Nothing yet.", "ما في شي لحد الحين."))
        else body(logBox, last.joinToString("\n"), 13f, text)
        btn(logBox, t("COPY THE LOG", "انسخ السجل")) {
            (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("capri", prefs.getS("translateLog", "")))
            toast(t("Copied", "اننسخ"))
        }
        btn(logBox, t("CLEAR THE LOG", "امسح السجل")) { prefs.putS("translateLog", ""); fillLog() }
        body(logBox, t("Phone translation memory: ${TransMemory.count(this)} sentences kept, so repeated lines are instant and work offline.", "ذاكرة الترجمة على الجوال: ${TransMemory.count(this)} جملة محفوظة، فالجمل المكررة تطلع فورا وبدون نت."), 13f, muted)
        btn(logBox, t("CLEAR THE TRANSLATION MEMORY", "امسح ذاكرة الترجمة")) { TransMemory.clear(this); fillLog() }
    }
    fillLog()
    refreshers.add { fillLog() }

    val n = section(t("NOTIFICATIONS AND MUSIC", "الإشعارات والموسيقى"))
    val ns = body(n, "", 14f, cyan)
    refreshers.add {
        val on = (Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: "").contains(packageName)
        ns.text = t("Notification access: ", "صلاحية الإشعارات: ") + if (on) t("on", "شغّالة") else t("off", "مطفية")
    }
    toggle(n, t("She mentions new messages and calls (who from, not the text)", "تخبرك بالرسائل والمكالمات الجديدة (من مين وليس النص)"), "readNotifs", false)
    toggle(n, t("Include a short bit of the message text", "تضيف جزءاً قصيراً من نص الرسالة"), "readNotifContent", false)
    btn(n, t("OPEN NOTIFICATION ACCESS", "افتح صلاحية الإشعارات")) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }

    val x = section(t("EXTRAS", "إضافات"), false)
    note(x, t("Select any text in any app and choose \"Ask Capri\" (or use Share). Add the Capri tile to your quick settings to start and stop her. Hold her to talk, tap her to type, tap the menu button for games, dictation and pranks.",
        "حدّد أي نص في أي تطبيق واختر «Ask Capri» (أو من قائمة المشاركة) عشان تشرحه أو تترجمه. أضف مربع Capri للإعدادات السريعة عشان تشغلها وتوقفها. اضغط عليها مطوّلاً للكلام، واضغط عليها للكتابة، وزر القائمة فيه الألعاب والإملاء والمقالب. وامسح على راسها وشوف وش يصير."))
}

/** SHIZUKU: optional. Nothing here is needed for her to work. */
internal fun MainActivity.shizukuSection() {
    val s = section(t("SHIZUKU (OPTIONAL)", "شيزوكو (اختياري)"), false)
    note(s, t("With the free Shizuku app running, one button gives Capri her permissions, and she can use its screenshot and tap when Android's own fail. Screens that block pictures stay blocked.",
        "إذا تطبيق شيزوكو المجاني شغّال، زر واحد يعطي كابري صلاحياتها، وتستخدم لقطته وضغطته إذا فشلت حقة أندرويد. الشاشات اللي تمنع التصوير تبقى ممنوعة."))
    val st = body(s, "", 14f, Night.white, true)
    refreshers.add {
        st.text = when (ShizukuLink.state(this)) {
            ShizukuLink.State.NOT_INSTALLED -> "\u25CB " + t("Not installed", "مو منزّل")
            ShizukuLink.State.NOT_RUNNING -> "\u25D0 " + t("Installed, not running. Open it and press Start.", "منزّل بس مو شغّال. افتحه واضغط Start.")
            ShizukuLink.State.NEEDS_PERMISSION -> "\u25D0 " + t("Running. Press ALLOW.", "شغّال. اضغط اسمح.")
            ShizukuLink.State.READY -> "\u25CF " + t("Ready", "جاهز")
        }
    }
    btn(s, t("GET / OPEN SHIZUKU", "نزّل / افتح شيزوكو")) { ShizukuLink.open(this) }
    btn(s, t("ALLOW", "اسمح")) { ShizukuLink.request(); page.postDelayed({ refresh() }, 3000) }
    btn(s, t("SET UP EVERYTHING", "جهّز كل شي"), true) {
        if (!ShizukuLink.ready(this)) toast(t("Shizuku is not ready yet.", "شيزوكو مو جاهز للحين."))
        else {
            val steps = ShizukuLink.steps(this)
            android.app.AlertDialog.Builder(this).setTitle(t("Give these permissions?", "أعطي هالصلاحيات؟"))
                .setMessage(steps.joinToString("\n") { "\u2022 " + t(it.en, it.ar) })
                .setNegativeButton(t("CANCEL", "إلغاء"), null)
                .setPositiveButton(t("YES", "نعم")) { _, _ ->
                    val app = applicationContext
                    Thread {
                        val ok = steps.count { ShizukuLink.run(it.cmd) }
                        runOnUiThread { CapriAccess.revive(app); toast(t("Done: $ok of ${steps.size}", "تم: $ok من ${steps.size}")); refresh() }
                    }.start()
                }.show()
        }
    }
    btn(s, t("SHOW THE COMMANDS FIRST", "وريني الأوامر أول")) {
        android.app.AlertDialog.Builder(this).setTitle("Shizuku").setMessage(ShizukuLink.steps(this).joinToString("\n\n") { it.cmd }).setPositiveButton("OK", null).show()
    }
    toggle(s, t("Use Shizuku for screenshots when Android's fail", "استخدم شيزوكو للقطات إذا فشلت حقة أندرويد"), "shzShot", true)
    toggle(s, t("Use Shizuku to tap when Android refuses", "استخدم شيزوكو للضغط إذا رفض أندرويد"), "shzTap", true)
}
