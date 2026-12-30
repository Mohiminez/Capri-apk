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

// The VOICE tab
// Moved out of MainActivity.kt so each file stays a size a person can hold in their head; they are extensions of MainActivity.

internal fun MainActivity.buildVoice() {
    // ---- 1. quick setup: one button gets both offline voices, one button gives her the Capri sound ----
    val q = section(t("QUICK SETUP", "تجهيز سريع"))
    note(q, t("Two voices on your phone, no key, no internet after the download: Kokoro (the same voice as the Windows version) for English, and an Arabic voice. One button gets both (about 190 MB).",
        "صوتين على جوالك، بدون مفتاح وبدون نت بعد التنزيل: Kokoro (نفس صوت نسخة الويندوز) للإنجليزي، وصوت عربي. زر واحد ينزّلهم الثنين (حوالي ١٩٠ ميجا)."))
    val qst = body(q, "", 14f, cyan)
    val qbtn = btn(q, t("GET BOTH OFFLINE VOICES", "نزّل الصوتين الأوفلاين"), true) { }
    fun quickState() {
        val k = Kokoro.ready(this, prefs.getB("kokoroHd", false))
        val a = ArabicTts.ready(this, prefs.getB("arabicHd", false))
        qst.text = (if (k) "\u25CF " else "\u25CB ") + t("English (Kokoro)", "الإنجليزي (Kokoro)") + "     " + (if (a) "\u25CF " else "\u25CB ") + t("Arabic", "العربي")
    }
    qbtn.setOnClickListener {
        qbtn.isEnabled = false
        bg("voices-download", this) {
            var err: String? = null
            if (!Kokoro.ready(this, prefs.getB("kokoroHd", false)))
                err = Kokoro.download(this, prefs.getB("kokoroHd", false)) { p, name -> runOnUiThread { qst.text = t("English voice... ", "الصوت الإنجليزي... ") + p + "%  (" + name + ")" } }
            if (err == null && !ArabicTts.ready(this, prefs.getB("arabicHd", false)))
                err = ArabicTts.download(this, prefs.getB("arabicHd", false)) { p, name -> runOnUiThread { qst.text = t("Arabic voice... ", "الصوت العربي... ") + p + "%  (" + name + ")" } }
            runOnUiThread {
                qbtn.isEnabled = true
                if (err == null) {
                    prefs.putI("ttsEngine", Voice.KOKORO)
                    if (prefs.getS("kokoroVoice", "").isBlank()) prefs.putS("kokoroVoice", "capri")
                    if (prefs.getI("arVoice", 0) == 0 && prefs.getSecret("voiceKey").isEmpty()) prefs.putI("arVoice", 4)
                    toast(t("Done. English uses Kokoro and Arabic uses the offline voice. Press Test.", "تم. الإنجليزي يستخدم Kokoro والعربي الصوت الأوفلاين. اضغط جرّب."))
                    showTab(2)
                } else { quickState(); qst.text = t("Failed: ", "فشل: ") + err }
            }
        }
    }
    quickState()
    btn(q, t("GIVE HER THE CAPRI SOUND (young, playful, a bit glitchy)", "اعطها صوت كابري (صغيرة، مشاكسة، شوية قلتش)")) {
        prefs.putI("ttsSpeed", 106); prefs.putI("ttsPitch", 100); prefs.putI("arPitch", 130)
        prefs.putI("voiceLayers", 25); prefs.putI("voiceGlitch", 6); prefs.putI("voiceRobot", 0)
        toast(t("Done. Press Test to hear her.", "تم. اضغط جرّب تسمعها."))
        showTab(2)
    }
    toggle(q, t("She talks out loud", "تتكلم بصوت مسموع"), "voice", true)
    toggle(q, t("Start with her voice off every time (privacy)", "تبدأ وصوتها مقفل كل مرة (للخصوصية)"), "startSilent", false)
    btn(q, t("TEST THE VOICE", "جرّب الصوت"), true) { testVoice() }

    // ---- 2. which engine ----
    val o = section(t("VOICE ENGINE", "محرّك الصوت"), false)
    note(o, t("Offline = Kokoro and the Arabic voice above. Cloud = Groq, Gemini, ElevenLabs, OpenAI with your key (further down). The phone voice is the basic fallback.",
        "أوفلاين = Kokoro والصوت العربي فوق. سحابي = Groq وGemini وElevenLabs وOpenAI بمفتاحك (تحت). صوت الجوال هو الاحتياط الأساسي."))
    spin(o, Voice.engines, prefs.getI("ttsEngine", 0)) {
        prefs.putI("ttsEngine", it)
        voiceNameE?.setText(prefs.getS(voiceKeyOf(it), if (it == Voice.KOKORO) "capri" else ""))
    }
    toggle(o, t("ONE VOICE: speak every language (Arabic, English, ...) in the same voice. Uses your Gemini, ElevenLabs or OpenAI voice for all of them; with an ElevenLabs cloned voice she sounds like the same person in every language",
        "صوت واحد: تحچي كل اللغات (عربي، إنجليزي، ...) بنفس الصوت. تستخدم صوت Gemini أو ElevenLabs أو OpenAI حقك لكلها؛ ومع صوت مستنسخ من ElevenLabs تبقى نفس الشخص بكل لغة"), "oneVoice", false)

    // ---- 3. English ----
    val k = section(t("ENGLISH: THE WINDOWS VOICE (KOKORO)", "الإنجليزي: صوت الويندوز (Kokoro)"))
    note(k, t("The same model the Windows version speaks with. English only.", "نفس الموديل اللي تتكلم فيه نسخة الويندوز. إنجليزي فقط."))
    val kst = body(k, "", 14f, cyan)
    val kbtn = btn(k, "", true) { }
    fun kokoroState() {
        val hd = prefs.getB("kokoroHd", false)
        val ok = Kokoro.ready(this, hd)
        kst.text = if (ok) "\u25CF " + t("Downloaded. Voice: ", "منزّل. الصوت: ") + prefs.getS("kokoroVoice", "capri") else "\u25CB " + t("Not downloaded yet.", "ما نزّلته للحين.")
        kbtn.text = if (ok) t("DELETE THE KOKORO FILES", "احذف ملفات Kokoro") else t("DOWNLOAD THE KOKORO VOICE", "نزّل صوت Kokoro")
    }
    kbtn.setOnClickListener {
        val hd = prefs.getB("kokoroHd", false)
        if (Kokoro.ready(this, hd)) { Kokoro.delete(this); kokoroState(); return@setOnClickListener }
        kbtn.isEnabled = false
        kst.text = t("Downloading... 0%", "جاري التنزيل... 0%")
        bg("kokoro-download", this) {
            val err = Kokoro.download(this, hd) { p, name -> runOnUiThread { kst.text = t("Downloading... ", "جاري التنزيل... ") + p + "%  (" + name + ")" } }
            runOnUiThread {
                kbtn.isEnabled = true
                if (err == null) {
                    prefs.putI("ttsEngine", Voice.KOKORO)
                    if (prefs.getS("kokoroVoice", "").isBlank()) prefs.putS("kokoroVoice", "capri")
                    toast(t("Done. Kokoro is now her voice. Press Test the voice.", "تم. Kokoro صار صوتها. اضغط «جرّب الصوت»."))
                    showTab(2)
                } else { kokoroState(); kst.text = t("Failed: ", "فشل: ") + err }
            }
        }
    }
    toggle(k, t("Full quality model (310 MB instead of 88 MB)", "الموديل الكامل (310 ميجا بدل 88)"), "kokoroHd", false) { kokoroState(); quickState() }
    btn(k, t("PICK A KOKORO VOICE", "اختر صوت Kokoro")) {
        val list = Kokoro.voices(this)
        if (list.isEmpty()) toast(t("Download the Kokoro voice first.", "نزّل صوت Kokoro أول."))
        else pickDialog(t("Pick a voice", "اختر صوتاً"), list) { prefs.putS("kokoroVoice", list[it]); kokoroState(); toast(list[it]) }
    }
    note(k, t("\"capri\" and \"johnny\" are their own mixes of synthetic voices. af_* and am_* are American women and men, bf_* and bm_* are British.", "\"capri\" و \"johnny\" خلطاتهم الخاصة من أصوات صناعية. af_* و am_* أمريكي نساء ورجال، وbf_* و bm_* بريطاني."))
    kokoroState()

    // ---- 4. Arabic ----
    val ar = section(t("ARABIC", "العربي"))
    note(ar, t("Kokoro has no Arabic, so Arabic text uses the voice chosen here. The offline one (Meta MMS, about 40 MB) reads Standard Arabic clearly, so dialect words sound like a news reader; the pitch slider makes it younger.",
        "Kokoro ما يدعم العربي، فالنص العربي يستخدم الصوت اللي تختاره هنا. الأوفلاين (Meta MMS، حوالي ٤٠ ميجا) ينطق الفصحى بوضوح، فالعامية تطلع بنطق مذيع؛ وشريط النبرة يخليه أصغر."))
    spin(ar, listOf(t("Automatic (Groq Saudi, else Gemini, else the offline voice, else phone)", "تلقائي (Groq سعودي، وإلا Gemini، وإلا الصوت الأوفلاين، وإلا الجوال)"), t("Phone voice", "صوت الجوال"), t("Gemini voice (free key)", "صوت Gemini (مفتاح مجاني)"), t("Groq Saudi voice (free key)", "صوت Groq السعودي (مفتاح مجاني)"), t("Offline Arabic voice (no key)", "الصوت العربي الأوفلاين (بدون مفتاح)")), prefs.getI("arVoice", 0)) { prefs.putI("arVoice", it) }
    val ast = body(ar, "", 14f, cyan)
    val abtn = btn(ar, "", true) { }
    fun arabicState() {
        val ok = ArabicTts.ready(this, prefs.getB("arabicHd", false))
        ast.text = if (ok) "\u25CF " + t("Downloaded.", "منزّل.") else "\u25CB " + t("Not downloaded yet.", "ما نزّلته للحين.")
        abtn.text = if (ok) t("DELETE THE ARABIC VOICE FILES", "احذف ملفات الصوت العربي") else t("DOWNLOAD THE ARABIC VOICE", "نزّل الصوت العربي")
    }
    abtn.setOnClickListener {
        val hd = prefs.getB("arabicHd", false)
        if (ArabicTts.ready(this, hd)) { ArabicTts.delete(this); arabicState(); return@setOnClickListener }
        abtn.isEnabled = false
        ast.text = t("Downloading... 0%", "جاري التنزيل... 0%")
        bg("arabic-download", this) {
            val err = ArabicTts.download(this, hd) { p, name -> runOnUiThread { ast.text = t("Downloading... ", "جاري التنزيل... ") + p + "%  (" + name + ")" } }
            runOnUiThread {
                abtn.isEnabled = true
                if (err == null) {
                    prefs.putI("arVoice", 4)
                    if (prefs.getI("ttsEngine", 0) == Voice.PHONE) prefs.putI("ttsEngine", Voice.ARABIC)
                    toast(t("Done. Arabic now uses the offline voice. Press Test the voice.", "تم. العربي الحين يستخدم الصوت الأوفلاين. اضغط «جرّب الصوت»."))
                    showTab(2)
                } else { arabicState(); ast.text = t("Failed: ", "فشل: ") + err }
            }
        }
    }
    slider(ar, t("Her Arabic voice pitch (130 = young and playful)", "نبرة صوتها بالعربي (130 = صغيرة ومشاكسة)"), "arPitch", 80, 160, 130)
    toggle(ar, t("Full quality model (114 MB instead of 39 MB)", "الموديل الكامل (114 ميجا بدل 39)"), "arabicHd", false) { arabicState(); quickState() }
    arabicState()

    // ---- 5. effects (same sliders as the desktop) ----
    val fx = section(t("EFFECTS", "المؤثرات"))
    body(fx, t("One-press looks for her voice (these only set the sliders below, on top of the voice you picked)", "أشكال جاهزة لصوتها بضغطة (تضبط المؤشرات تحت بس، فوق الصوت اللي اخترته)"), 14f, muted)
    for (pr in VoicePreset.all) {
        btn(fx, (if (L.ar) pr.ar else pr.en).uppercase(), pr.key == "night") {
            for ((k, v) in pr.values) prefs.putI(k, v)
            toast(t("Voice look set: ", "تم ضبط الصوت: ") + (if (L.ar) pr.ar else pr.en)); showTab(tab)
        }
    }
    note(fx, t("Voice effects from the PC version (on the voices made on the phone: Kokoro and Arabic; cloud voices stay as they are)", "مؤثرات الصوت من نسخة البيسي (على الأصوات اللي تتصنع بالجوال: Kokoro والعربي؛ الأصوات السحابية تبقى مثل ما هي)"))
    spin(fx, VoiceFx.presets.map { if (L.ar) it.ar else it.en }, VoiceFx.indexOf(prefs.getS(VoiceFx.PREF, "halo"))) { prefs.putS(VoiceFx.PREF, VoiceFx.presets[it].key) }
    slider(fx, t("Volume % (above 100 boosts her up to 200%)", "مستوى الصوت % (فوق 100 يرفعها لين 200%)"), "ttsVolume", VoiceGain.MIN, VoiceGain.MAX, 100)
    slider(fx, t("Speed %", "السرعة %"), "ttsSpeed", 60, 160, 100)
    slider(fx, t("Pitch %", "حدّة الصوت %"), "ttsPitch", 60, 160, 100)
    slider(fx, t("Voice layers % (a higher and a lower copy of her voice, like the desktop)", "طبقات الصوت % (نسخة أعلى ونسخة أوطى من صوتها، مثل الديسكتوب)"), "voiceLayers", 0, 100, 0)
    slider(fx, t("Robot %", "روبوت %"), "voiceRobot", 0, 100, 0)
    slider(fx, t("Glitch %", "قلتش %"), "voiceGlitch", 0, 100, 0)

    // ---- music: where songs play when you don't name an app ----
    val wol = section(t("WAKE MY PC", "إيقاظ الكمبيوتر"), false)
    body(wol, t("Her PC's MAC address, so \"wake my PC\" can switch it on over your Wi-Fi (Wake-on-LAN must be on in the PC's BIOS)", "عنوان MAC حق الكمبيوتر، عشان «شغل الكمبيوتر» يشغله عبر الواي فاي (لازم Wake-on-LAN مفعّل بالبايوس)"), 14f, muted)
    edit(wol, "AA:BB:CC:DD:EE:FF", WakeOnLan.pretty(prefs.getS("wolMac", "")).ifEmpty { prefs.getS("wolMac", "") }) { prefs.putS("wolMac", it.trim()) }
    note(wol, t("Windows: run ipconfig /all and copy Physical Address. Then say: wake my PC.", "ويندوز: شغّل ipconfig /all وانسخ Physical Address. بعدها قل: شغل الكمبيوتر."))

    val mu = section(t("MUSIC", "الموسيقى"), false)
    val musicApps = MusicApps.all
    body(mu, t("Where she plays songs when you don't say an app", "وين تشغل الأغاني إذا ما ذكرت تطبيق"), 14f, muted)
    spin(mu, listOf(t("The phone's choice", "اختيار الجوال")) + musicApps.map { it.name },
        musicApps.indexOfFirst { it.key == prefs.getS("musicApp", "") } + 1) { prefs.putS("musicApp", if (it == 0) "" else musicApps[it - 1].key) }
    note(mu, t("Or say it each time: play Blinding Lights on Anghami / Spotify / Deezer / YouTube Music.", "أو قلها كل مرة: شغل كاظم الساهر على انغامي / سبوتيفاي / ديزر / يوتيوب ميوزك."))

    // ---- 6. cloud voices ----
    val c = section(t("CLOUD VOICES (OPTIONAL, NEED A KEY)", "أصوات سحابية (اختياري، تحتاج مفتاح)"), false)
    note(c, t("Remember her last replies so a repeated line plays at once, free (kept in memory only)", "تحفظ آخر ردودها الصوتية عشان الجملة المكررة تشتغل فوراً ومجاناً (بالذاكرة فقط)"))
    val rcSizes = listOf(0, 4, 8, 16)
    spin(c, listOf(t("Off", "مقفل"), "4", "8", "16"), rcSizes.indexOf(prefs.getI("replyCache", ReplyCache.DEFAULT)).coerceAtLeast(0)) { prefs.putI("replyCache", rcSizes[it]); if (it == 0) Voice.clearReplies() }
    note(c, t("Groq's Orpheus is free and has a Saudi Arabic voice. Gemini is free with your Gemini key. ElevenLabs and OpenAI are paid. Groq asks you to accept the Orpheus terms once at console.groq.com.",
        "Groq Orpheus مجاني وفيه صوت سعودي. Gemini مجاني بمفتاحك. ElevenLabs وOpenAI مدفوعين. Groq يطلب منك الموافقة على شروط Orpheus مرة وحدة من console.groq.com."))
    edit(c, t("Voice key (empty = use the brain key)", "مفتاح الصوت (فاضي = يستخدم مفتاح العقل)"), prefs.getSecret("voiceKey"), password = true) { prefs.putSecret("voiceKey", it) }
    voiceNameE = edit(c, t("Voice (ElevenLabs id, Gemini name, or OpenAI/Groq voice)", "الصوت (معرّف ElevenLabs أو اسم صوت Gemini أو صوت OpenAI/Groq)"),
        prefs.getS(voiceKeyOf(prefs.getI("ttsEngine", 0)), if (prefs.getI("ttsEngine", 0) == Voice.KOKORO) "capri" else "")) {
        prefs.putS(voiceKeyOf(prefs.getI("ttsEngine", 0)), it.trim())
    }
    voiceModelE = edit(c, t("Voice model (optional)", "موديل الصوت (اختياري)"), prefs.getS("voiceModel", "")) { prefs.putS("voiceModel", it.trim()) }
    voiceUrlE = edit(c, t("Server URL (Groq / OpenAI / Kokoro only)", "عنوان السيرفر (فقط لـ Groq / OpenAI / Kokoro)"), prefs.getS("voiceUrl", "")) { prefs.putS("voiceUrl", it.trim()) }
    note(c, t("Other options: a Kokoro server on your PC, Groq, OpenAI. Kokoro has no Arabic; for Arabic use Groq (Saudi) or Gemini.",
        "خيارات ثانية: سيرفر Kokoro على الكمبيوتر، أو Groq، أو OpenAI. Kokoro ما يدعم العربي، للعربي استخدم Groq (سعودي) أو Gemini."))
    btn(c, t("PRESETS: GROQ, OPENAI, KOKORO", "إعدادات جاهزة: Groq وOpenAI وKokoro")) {
        val names = listOf(t("Groq Orpheus (free, English + Saudi Arabic)", "Groq Orpheus (مجاني، إنجليزي وعربي سعودي)"), "OpenAI tts-1", t("Kokoro server on this phone or PC", "سيرفر Kokoro على الجوال أو الكمبيوتر"))
        pickDialog(t("Pick a preset", "اختر إعداداً جاهزاً"), names) { n ->
            prefs.putI("ttsEngine", Voice.OPENAI)
            when (n) {
                0 -> { voiceUrlE?.setText("https://api.groq.com/openai/v1"); voiceModelE?.setText(if (L.ar) "canopylabs/orpheus-arabic-saudi" else "canopylabs/orpheus-v1-english"); voiceNameE?.setText(Voice.groqVoices[0]) }
                1 -> { voiceUrlE?.setText("https://api.openai.com/v1"); voiceModelE?.setText("tts-1"); voiceNameE?.setText("nova") }
                else -> { voiceUrlE?.setText("http://127.0.0.1:8880/v1"); voiceModelE?.setText("kokoro"); voiceNameE?.setText("af_heart") }
            }
            toast(if (n == 0) t("Groq asks you to accept the Orpheus terms once in its console before it works.", "Groq يطلب منك الموافقة على شروط Orpheus مرة وحدة من الكونسول قبل ما يشتغل.") else t("Done. Press Test the voice.", "تم. اضغط «جرّب الصوت»."))
            showTab(2)
        }
    }
    btn(c, t("PRESETS: GROQ, OPENAI, KOKORO SERVER", "إعدادات جاهزة: Groq وOpenAI وسيرفر Kokoro")) {
        val names = listOf(t("Groq Orpheus (free, English + Saudi Arabic)", "Groq Orpheus (مجاني، إنجليزي وعربي سعودي)"), "OpenAI tts-1", t("Kokoro server on this phone or PC", "سيرفر Kokoro على الجوال أو الكمبيوتر"))
        pickDialog(t("Pick a preset", "اختر إعداداً جاهزاً"), names) { n ->
            prefs.putI("ttsEngine", Voice.OPENAI)
            when (n) {
                0 -> { voiceUrlE?.setText("https://api.groq.com/openai/v1"); voiceModelE?.setText(if (L.ar) "canopylabs/orpheus-arabic-saudi" else "canopylabs/orpheus-v1-english"); voiceNameE?.setText(Voice.groqVoices[0]) }
                1 -> { voiceUrlE?.setText("https://api.openai.com/v1"); voiceModelE?.setText("tts-1"); voiceNameE?.setText("nova") }
                else -> { voiceUrlE?.setText("http://127.0.0.1:8880/v1"); voiceModelE?.setText("kokoro"); voiceNameE?.setText("af_heart") }
            }
            toast(if (n == 0) t("Groq asks you to accept the Orpheus terms once in its console before it works.", "Groq يطلب منك الموافقة على شروط Orpheus مرة وحدة من الكونسول قبل ما يشتغل.") else t("Done. Press Test the voice.", "تم. اضغط «جرّب الصوت»."))
            showTab(2)
        }
    }
    btn(c, t("PICK A CLOUD VOICE", "اختر صوتاً سحابياً")) { pickVoice() }

    val e = section(t("HER EARS", "أذنها"))
    note(e, t("The phone's recogniser is free but weaker for Arabic dialects. \"Her own ears\" use Whisper (Groq is free and fast).",
        "تعرّف الجوال على الصوت مجاني بس أضعف مع اللهجات العربية. «أذنها الخاصة» تستخدم Whisper (وGroq مجاني وسريع)."))
    toggle(e, t("Wake word: say \"Capri\" / \"كابري\" and then what you want (uses the microphone and some battery while the screen is on)", "كلمة النداء: قل \"كابري\" ثم طلبك (تستخدم المايك وشوية بطارية والشاشة شغّالة)"), "wakeWord", false)
    slider(e, t("Wake word listens for this many minutes after you last touched or talked to her (0 = always; the green mic dot only shows while she listens)", "كلمة النداء تسمع كم دقيقة بعد آخر مرة لمستها أو حكيت وياها (0 = دايماً؛ النقطة الخضراء للمايك تطلع بس وقت ما تسمع)"), "wakeIdleMin", 0, 30, 3)
    note(e, t("Examples: \"Capri, open WhatsApp\", \"hey Capri\" then wait for her \"yes?\". Works best with the phone recogniser.", "أمثلة: \"كابري افتحي واتساب\"، \"اهلا كابري\" وانتظر ترد \"نعم؟\". تشتغل أحسن مع تعرّف الجوال."))
    spin(e, listOf(t("Phone recogniser", "تعرّف الجوال"), t("Her own ears (Whisper)", "أذنها الخاصة (Whisper)")), prefs.getI("sttEngine", 0)) { prefs.putI("sttEngine", it) }
    note(e, t("Language she listens in (separate from the app language)", "لغة السماع (مستقلة عن لغة التطبيق)"))
    spin(e, SpeechLang.options.map { if (L.ar) it.ar else it.en }, SpeechLang.indexOf(prefs.getS(SpeechLang.PREF, ""))) { prefs.putS(SpeechLang.PREF, SpeechLang.tagAt(it)) }
    edit(e, t("Ears key (empty = Groq key, then brain key)", "مفتاح الأذن (فاضي = مفتاح Groq ثم مفتاح العقل)"), prefs.getSecret("sttKey"), password = true) { prefs.putSecret("sttKey", it) }
    sttUrlE = edit(e, t("Ears server URL (empty = Groq)", "عنوان سيرفر الأذن (فاضي = Groq)"), prefs.getS("sttUrl", "")) { prefs.putS("sttUrl", it.trim()) }
    sttModelE = edit(e, t("Ears model (empty = whisper-large-v3-turbo)", "موديل الأذن (فاضي = whisper-large-v3-turbo)"), prefs.getS("sttModel", "")) { prefs.putS("sttModel", it.trim()) }
    btn(e, t("PRESETS: GROQ, OPENAI", "إعدادات جاهزة: Groq وOpenAI")) {
        pickDialog(t("Pick a preset", "اختر إعداداً جاهزاً"), listOf("Groq whisper-large-v3-turbo", "OpenAI whisper-1")) { n ->
            if (n == 0) { sttUrlE?.setText("https://api.groq.com/openai/v1"); sttModelE?.setText("whisper-large-v3-turbo") }
            else { sttUrlE?.setText("https://api.openai.com/v1"); sttModelE?.setText("whisper-1") }
        }
    }
    toggle(e, t("Conversation mode: she listens again after answering, until you say bye", "وضع المحادثة: بعد ما تجاوب تسمعك مرة ثانية، لين تقول «باي»"), "convo", false)
    toggle(e, t("...but only listen again when she asked me something (like the desktop follow-up)", "...بس تسمع مرة ثانية إذا سألتني سؤال (مثل المتابعة بالديسكتوب)"), "convoQuestionsOnly", false)
}
