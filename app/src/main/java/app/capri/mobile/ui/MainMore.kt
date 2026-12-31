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

// The MORE and BEHAVIOR tabs
// Moved out of MainActivity.kt so each file stays a size a person can hold in their head; they are extensions of MainActivity.

internal fun MainActivity.buildMore() {
    liteSection()
    val m = section(t("HER NOTES ABOUT YOU", "ملاحظاتها عنك"))
    edit(m, t("Nothing yet. She adds things as you chat.", "ما فيه شي للحين. تضيف أشياء وانت تسولف معها."), prefs.getS("notes", ""), multiline = true) { prefs.putS("notes", it) }

    btn(m, t("OPEN THE NOTES MANAGER (search, pin, edit)", "افتح مدير الملاحظات (بحث، تثبيت، تعديل)")) { startActivity(Intent(this, MemoryActivity::class.java)) }

    val kb = section(t("HER LIBRARY", "مكتبتها"), false)
    note(kb, t("Add text or notes files (.txt, .md). When you ask something, the best matching passages are used to answer. Stored only on this phone.", "أضف ملفات نصية أو ملاحظات (.txt و .md). لما تسألها، تستخدم أقرب المقاطع للجواب. تنحفظ على هذا الجوال بس."))
    for (d in Knowledge.docs(this)) btn(kb, "\u2715  $d") { Knowledge.remove(this, d); showTab(tab) }
    for (sk in GameSkills.imported(this)) btn(kb, "\u2715  " + t("Game skill: ", "مهارة لعبة: ") + sk.name) { GameSkills.remove(this, sk.id); showTab(tab) }
    note(kb, t("Also accepted: .docx and .html pages, and game skill packs (.capri-skill from the desktop version) that she uses when she plays a game. ${GameSkills.bundled(this).size} come built in.", "ينقبل بعد: ملفات .docx وصفحات .html، وحزم مهارات الألعاب (.capri-skill من نسخة سطح المكتب) تستخدمها لما تلعب. ${GameSkills.bundled(this).size} جاهزة بالتطبيق."))
    btn(kb, t("ADD A FILE", "أضف ملف")) {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 8)
    }
    toggle(kb, t("Let other apps (Tasker, MacroDroid) make her talk or answer, through her plugin API", "اسمح لتطبيقات ثانية (Tasker وMacroDroid) تخليها تتكلم أو ترد، عن طريق واجهة الإضافات"), "pluginApi", false)
    note(kb, t("Home screen: long-press your wallpaper > Widgets > Capri.", "الشاشة الرئيسية: اضغط مطولاً على الخلفية > ويدجت > Capri."))

    // Coding mode (after CapriCore's coding mode): a project folder she can search, read, and change after you approve, with undo.
    val cm = section(t("CODING MODE (project folder)", "وضع البرمجة (مجلد مشروع)"))
    note(cm, t("Pick a project folder. She can then list files, search them and read them, and when you ask she proposes a change you approve before it is saved. Every save keeps the old text so you can undo. She can only reach the folder you pick.", "اختر مجلد مشروع. بعدها تقدر تعرض الملفات وتبحث وتقرأ، وإذا طلبت تقترح تعديل وانت توافق عليه قبل ما ينحفظ. كل حفظ يخلي النص القديم عشان تتراجع. ما توصل إلا للمجلد اللي تختاره."))
    toggle(cm, t("Coding mode on", "وضع البرمجة شغّال"), "codeOn", false)
    val treeNow = prefs.getS("codeTree", "")
    body(cm, if (treeNow.isEmpty()) t("No folder picked yet.", "ما اخترت مجلد.") else t("Folder: ", "المجلد: ") + (android.net.Uri.decode(treeNow).substringAfterLast(':').substringAfterLast('/').ifEmpty { "ok" }), 14f, muted)
    btn(cm, t("PICK THE PROJECT FOLDER", "اختر مجلد المشروع")) {
        try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION), 31) } catch (e: Exception) { toast(t("No folder picker on this phone.", "ما فيه منتقي مجلدات بالجوال.")) }
    }
    btn(cm, t("UNDO HER LAST SAVE", "تراجع عن آخر حفظ")) {
        val fs = CodeSaf.open(this, prefs)
        toast(if (fs == null) t("Turn it on and pick a folder first.", "شغّله واختر مجلد أول.") else CodeProject.undo(fs, CodeSaf.revs(this)))
    }
    btn(cm, t("FORGET THE FOLDER", "انسَ المجلد")) { prefs.putS("codeTree", ""); toast(t("Forgotten.", "انمسح.")); showTab(tab) }

    // Password-protected private box (after CapriCore's private memory). Never in her prompts; the password is never stored.
    val pb = section(t("PRIVATE MEMORY BOX (password)", "صندوق الذكريات الخاص (بكلمة سر)"))
    note(pb, t("Notes sealed with a password you choose (8 characters or more). Nothing here is sent to any brain or put in her prompts, and if you forget the password it cannot be recovered.", "ملاحظات مقفولة بكلمة سر تختارها (٨ حروف أو أكثر). ما ينرسل منها شي لأي عقل ولا ينحط بكلامها، وإذا نسيت الكلمة ما تنسترجع."))
    val boxFile = java.io.File(filesDir, "private.box")
    var boxPass = ""
    var boxNotes: List<String> = emptyList()
    val boxView = body(pb, "", 14f, Night.white)
    val passEdit = edit(pb, t("Password", "كلمة السر"), "", password = true) { }
    val noteEdit = edit(pb, t("A new private note", "ملاحظة خاصة جديدة"), "", multiline = true) { }
    fun showBox() {
        boxView.text = if (boxPass.isEmpty()) (if (boxFile.exists()) t("Locked.", "مقفول.") else t("No box yet. Type a password and press CREATE.", "ما فيه صندوق. اكتب كلمة سر واضغط إنشاء."))
        else if (boxNotes.isEmpty()) t("Open. No notes yet.", "مفتوح. ما فيه ملاحظات.") else boxNotes.mapIndexed { i, n -> "${i + 1}. $n" }.joinToString("\n")
    }
    fun saveBox() { try { boxFile.writeText(PrivateBox.seal(boxPass, boxNotes)) } catch (e: Throwable) { Swallow.note(e); toast(t("Could not save.", "ما قدرت أحفظ.")) } }
    btn(pb, t("CREATE / UNLOCK", "إنشاء / فتح")) {
        val pw = passEdit.text.toString()
        if (!PrivateBox.passwordOk(pw)) { toast(t("Password: 8 characters or more.", "كلمة السر ٨ حروف أو أكثر.")); return@btn }
        if (!boxFile.exists()) { boxPass = pw; boxNotes = emptyList(); saveBox() }
        else {
            val n = try { PrivateBox.open(pw, boxFile.readText()) } catch (e: Throwable) { null }
            if (n == null) { toast(t("Wrong password, or the file is damaged.", "كلمة السر غلط، أو الملف تالف.")); return@btn }
            boxPass = pw; boxNotes = n
        }
        passEdit.setText(""); showBox()
    }
    btn(pb, t("ADD THE NOTE", "أضف الملاحظة")) {
        if (boxPass.isEmpty()) { toast(t("Unlock it first.", "افتحه أول.")); return@btn }
        val n = noteEdit.text.toString().trim()
        if (n.isEmpty() || boxNotes.size >= PrivateBox.MAX_NOTES) return@btn
        boxNotes = boxNotes + n.take(PrivateBox.MAX_NOTE); saveBox(); noteEdit.setText(""); showBox()
    }
    btn(pb, t("DELETE THE LAST NOTE", "احذف آخر ملاحظة")) { if (boxPass.isNotEmpty() && boxNotes.isNotEmpty()) { boxNotes = boxNotes.dropLast(1); saveBox(); showBox() } }
    btn(pb, t("LOCK", "قفل")) { boxPass = ""; boxNotes = emptyList(); showBox() }
    btn(pb, t("DELETE THE WHOLE BOX", "احذف الصندوق كله")) { boxFile.delete(); boxPass = ""; boxNotes = emptyList(); showBox() }
    showBox()

    val sk = section(t("YOUR OWN COMMANDS", "أوامرك الخاصة"), false)
    note(sk, t("One per line:  phrase => what she does. Use {x} for the rest of the sentence. Example:\ngood morning => Morning! [[weather:Baghdad]]\nwork mode => On it. [[open:Slack]] [[music:lofi]]\nsearch {x} => Looking. [[search:{x}]]",
        "سطر لكل أمر:  العبارة => وش تسوي. استخدم {x} لبقية الجملة. مثال:\nصباح الخير => صباح النور! [[weather:Baghdad]]\nوضع الشغل => تمام. [[open:Slack]] [[music:lofi]]\nدوري {x} => أدور. [[search:{x}]]"))
    websiteAlerts()
    miniApps()
    val wt = section(t("MY WEB TOOLS", "أدواتي (ويب)"))
    body(wt, t("Add your own lookups, one per line:  name | when she should use it | https://site/api?q={q}\nShe calls it with [[tool:name|input]] and answers from the page. https only, never your own network. A line starting with - is switched off.",
        "أضف أدواتك، كل أداة بسطر:  الاسم | متى تستخدمها | https://موقع/api?q={q}\nتناديها بـ [[tool:name|input]] وتجاوب من الصفحة. https بس، وما تدخل على شبكتك. السطر اللي يبدأ بـ - مطفي."), 13f, muted)
    val wtNote = body(wt, "", 12f, Night.amber)
    fun wtCheck(v: String) { val pr = WebTools.problems(v); wtNote.text = if (pr.isEmpty()) t("${WebTools.parse(v).count { it.on }} tool(s) active", "${WebTools.parse(v).count { it.on }} أداة شغالة") else pr.joinToString("\n") }
    edit(wt, "fx | exchange rates | https://example.com/api?q={q}", prefs.getS("webTools", ""), multiline = true) { prefs.putS("webTools", it); wtCheck(it) }
    wtCheck(prefs.getS("webTools", ""))

    val skEdit = edit(sk, "phrase => answer", prefs.getS("skills", ""), multiline = true) { prefs.putS("skills", it) }
    for ((label, line) in listOf(
        t("+ Morning routine", "+ روتين الصباح") to t("good morning => Morning! [[weather:Baghdad]]", "صباح الخير => صباح النور! [[weather:Baghdad]]"),
        t("+ Work mode", "+ وضع الشغل") to t("work mode => On it. [[open:Slack]] [[music:lofi]]", "وضع الشغل => تمام. [[open:Slack]] [[music:lofi]]"),
        t("+ Quick search", "+ بحث سريع") to t("google {x} => Looking. [[search:{x}]]", "دوري {x} => أدور. [[search:{x}]]"),
        t("+ Open a site", "+ افتح موقع") to t("news => Here. [[url:https://news.google.com]]", "الاخبار => تفضل. [[url:https://news.google.com]]")))
        btn(sk, label) { skEdit.setText((skEdit.text.toString().trimEnd() + "\n" + line).trim()) }

    val lg = section(t("WHAT SHE DID", "وش سوّت على جوالك"), false)
    val logText = ActionLog.text(prefs)
    body(lg, if (logText.isBlank()) t("Nothing yet. Every action she takes on your phone is listed here (what she types is never saved).", "ما فيه شي للحين. كل شي تسويه على جوالك يظهر هنا (اللي تكتبه ما ينحفظ).") else logText.split("\n").reversed().joinToString("\n"), 12f, muted)
    btn(lg, t("CLEAR THE LOG", "امسح السجل")) { ActionLog.clear(prefs); toast(t("Cleared.", "انمسح.")) }

    val p = section(t("HER PERSONALITY", "شخصيتها"))
    val custom = prefs.getS("personality", "")
    val pe = edit(p, "personality", if (custom.isBlank()) Persona.default(this) else custom, multiline = true) {
        prefs.putS("personality", if (it.trim().isEmpty() || it.trim() == Persona.default(this).trim()) "" else it.trim())
    }
    note(p, t("Her safety rules always stay in place after whatever you write here.", "قواعد الأمان تبقى دايماً مهما كتبت هنا."))
    btn(p, t("RESET PERSONALITY", "أعد الشخصية للأصل")) { pe.setText(Persona.default(this)) }

    val d = section(t("DATA", "البيانات"), false)
    btn(d, t("SAVE A BACKUP FILE (no keys)", "احفظ ملف نسخة احتياطية (بدون المفاتيح)")) {
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "capri-backup.json"), 9)
    }
    btn(d, t("LOAD A BACKUP FILE", "حمّل ملف نسخة احتياطية")) {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 10)
    }
    btn(d, t("COPY MY SETTINGS (no keys)", "انسخ إعداداتي (بدون المفاتيح)")) { clip(prefs.dump(false)); toast(t("Copied.", "تم النسخ.")) }
    btn(d, t("COPY MY SETTINGS WITH KEYS", "انسخ إعداداتي مع المفاتيح")) { clip(prefs.dump(true)); toast(t("Copied. Keep it private.", "تم النسخ. لا تشاركه مع أحد.")) }
    btn(d, t("PASTE SETTINGS FROM CLIPBOARD", "الصق الإعدادات من الحافظة")) {
        try {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
            prefs.restore(cm.primaryClip?.getItemAt(0)?.text?.toString() ?: "")
            toast(t("Restored.", "تم الاسترجاع."))
            recreate()
        } catch (e: Exception) { toast(t("The clipboard doesn't hold saved settings.", "الحافظة ما فيها إعدادات محفوظة.")) }
    }
    btn(d, t("CLEAR OUR CHAT HISTORY", "امسح سجل المحادثة")) { prefs.putS("history", "[]"); toast(t("Cleared. Restart her to apply.", "انمسح. أعد تشغيلها عشان يتطبّق.")) }
    btn(d, t("RESET THE BOND TO ZERO", "صفّر العلاقة")) { prefs.putI("charm", 0); refresh() }

    val dg = section(t("SOMETHING WRONG?", "في مشكلة؟"), false)
    note(dg, t("Copy a setup report (no keys, no chats) and paste it to whoever is helping you.", "انسخ تقرير الإعدادات (بدون مفاتيح وبدون محادثات) والصقه لمن يساعدك."))
    btn(dg, t("COPY SETUP REPORT", "انسخ تقرير الإعدادات"), true) { clip(Diag.report(this, prefs)); toast(t("Copied.", "تم النسخ.")) }

    val web = try { android.webkit.WebView.getCurrentWebViewPackage()?.versionName } catch (e: Throwable) { null }
    note(dg, t("Android System WebView: ", "إصدار WebView: ") + (web ?: t("not found", "غير موجود")) + if (Johnny3D.webviewOk(web)) "" else t(" (3D needs version 80 or newer)", " (الثلاثي الأبعاد يحتاج 80 أو أحدث)"))
    errorHistoryRows(dg)
    val lastCrash = CrashLog.last(this)
    if (lastCrash != null) {
        note(dg, t("The last error Capri caught is saved here. Copy it and send it to the developer.", "آخر خطأ سجّله كابري محفوظ هنا. انسخه وارسله للمطوّر."))
        btn(dg, t("COPY LAST ERROR", "انسخ آخر خطأ")) { clip(lastCrash); toast(t("Copied.", "تم النسخ.")) }
        btn(dg, t("SHARE LAST ERROR", "شارك آخر خطأ")) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, lastCrash), "Capri"))
        }
        btn(dg, t("CLEAR LAST ERROR", "امسح آخر خطأ")) { CrashLog.clear(this); toast(t("Cleared.", "انمسح.")); showTab(tab) }
    }
    toggle(dg, t("Tell me when a new version is out", "علّمني لما ينزل تحديث"), "autoUpdate", true)
    btn(dg, t("CHECK FOR UPDATES", "شوف في تحديث")) {
        toast(t("Checking...", "أتحقق..."))
        bg("update", this) {
            val info = Updater.check(this)
            runOnUiThread {
                if (info == null) toast(t("You have the latest version.", "عندك آخر نسخة."))
                else android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(t("New version ", "نسخة جديدة ") + info.version)
                    .setMessage((if (info.notes.isNotEmpty()) info.notes + "\n\n" else "") + t("Download it and install over the old one. Your settings stay.", "نزّلها وثبّتها فوق القديمة. إعداداتك تبقى."))
                    .setPositiveButton(t("Download", "تنزيل")) { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apk ?: info.page))) }
                    .setNegativeButton(t("Later", "لاحقاً"), null).show()
            }
        }
    }

    val news = section(t("WHAT'S NEW", "الجديد"), false)
    note(news, WhatsNew.text(L.ar))

    val c = section(t("CREDITS", "الشكر"), false)
    val tv = body(c, "Unofficial fan project, free for non-commercial use only. Based on Capri by Lachy: https://github.com/lachydotmcg/capri-desktop " +
        "(PolyForm Noncommercial 1.0.0). Her art, animations and the Mainframe look are from the desktop app. Fonts: Share Tech Mono, Barlow and Tajawal (SIL OFL). " +
        "Not approved or endorsed by CD PROJEKT RED, the anime's rights holders or its voice actors.", 13f, muted)
    Linkify.addLinks(tv, Linkify.WEB_URLS)
    tv.setLinkTextColor(accent)
}

internal fun MainActivity.buildBehavior() {
    characterCard()
    modsGallery()
    val look = section(t("HER LOOK", "شكلها"))
    slider(look, t("Size (applies next start)", "الحجم (يتطبّق عند التشغيل الجاي)"), "size", 80, 220, 140)
    body(look, t("Theme", "الثيم"), 14f, muted)
    spin(look, Themes.names, prefs.getI("theme", 0)) { prefs.putI("theme", it); prefs.putS("modAccent", ""); showTab(3) }
    body(look, t("App colours (Mainframe look)", "ألوان التطبيق (مثل المين فريم)"), 14f, muted)
    spin(look, Night.looks, prefs.getI("mainframeLook", 0)) { if (it != Night.look) { prefs.putI("mainframeLook", it); Night.useFrom(prefs); recreate() } }
    if (prefs.getI("mainframeLook", 0) == 8) {
        slider(look, t("Custom accent hue", "لون الثيم المخصص (الدرجة)"), "themeHue", 0, 359, 174)
        slider(look, t("Custom accent strength", "قوة اللون"), "themeSat", 35, 100, 84)
        slider(look, t("Custom glitch hue", "لون الغلتش"), "themeGlitch", 0, 359, 344)
        btn(look, t("APPLY COLOURS", "طبّق الألوان"), false) { Night.useFrom(prefs); recreate() }
    }
    toggle(look, t("Exo 2 font, like CapriCore (English UI, applies next start)", "خط Exo 2 مثل CapriCore (للواجهة الإنجليزية، يتطبّق عند التشغيل الجاي)"), "exoFont", true)
    toggle(look, t("She dances when music is playing", "ترقص لما تشتغل موسيقى"), "dance", true)
    toggle(look, t("Mini music player (needs notification access)", "مشغّل موسيقى صغير (يحتاج صلاحية الإشعارات)"), "miniPlayer", true)
    toggle(look, t("Glitch-in intro when she wakes up", "مقدمة قلتش لما تصحى"), "intro", true)
    toggle(look, t("Visual glitch on her (off = never)", "الجلتش البصري عليها (طافي = أبداً)"), "glitchOn", true)
    slider(look, t("Glitch strength %", "قوة الجلتش %"), "glitchPow", 0, 100, 60)
    slider(look, t("A glitch by itself every (seconds, 10 to 120)", "جلتش لحاله كل (ثواني، ١٠ إلى ١٢٠)"), "glitchEvery", 10, 120, 35)
    toggle(look, t("Glitch bursts while she talks or reacts", "رشقات جلتش وقت كلامها وردود فعلها"), "glitchBurst", true)
    toggle(look, t("CRT scanlines over the app (restart the app)", "خطوط شاشة CRT فوق التطبيق (أعد فتح التطبيق)"), "scanlines", false)
    toggle(look, t("Tap her to get the pencil and voice pill (like capri-desktop). Off = the type bar opens at once", "اضغط عليها تطلع كبسولة القلم والصوت (مثل capri-desktop). مطفية = تفتح خانة الكتابة على طول"), "tapPill", true)
    body(look, t("Intro style (the cinematic ones play at most once every 6 hours)", "شكل المقدمة (السينمائية تشتغل مرة كل 6 ساعات كحد أقصى)"), 13f, muted)
    run {
        val names = listOf(t("Random", "عشوائي"), t("Peek (from capri-desktop)", "تطل (من capri-desktop)"), t("Up close (from capri-desktop)", "قريبة (من capri-desktop)"), t("Glitch-in", "قلتش"), t("None", "بدون"))
        spin(look, names, IntroPlan.styles.indexOf(prefs.getS("introStyle", "random")).coerceAtLeast(0)) { prefs.putS("introStyle", IntroPlan.styles[it]) }
    }
    val snd = section(t("SOUNDS", "الأصوات"), false)
    note(snd, t("The desktop's chimes: a soft sound when your message is sent, when she has heard you, and when she starts listening.", "أصوات البيسي: صوت خفيف لما ترسل رسالتك، ولما تسمعك، ولما تبدأ تسمع."))
    toggle(snd, t("Chimes", "أصوات التنبيه"), "chimes", false)
    toggle(snd, t("Message sent", "إرسال الرسالة"), "chimeSent", true)
    toggle(snd, t("Heard you", "سمعتك"), "chimeHeard", true)
    toggle(snd, t("Listening", "بدأت تسمع"), "chimeListen", true)
    body(snd, t("Sound set (plays when you pick it)", "مجموعة الأصوات (تشتغل لما تختارها)"), 14f, muted)
    spin(snd, Chimes.picked.map { Chimes.sets[it] }, Chimes.picked.indexOf(prefs.getI("chimeSet", 0)).coerceAtLeast(0)) {
        val set = Chimes.picked[it]
        if (set != prefs.getI("chimeSet", 0)) { prefs.putI("chimeSet", set); ChimePlayer.play(Chimes.HEARD, set, prefs.getI("chimeVol", Chimes.DEFAULT_VOLUME), true) }
    }
    slider(snd, t("Chime volume", "مستوى صوت التنبيه"), "chimeVol", 10, 100, Chimes.DEFAULT_VOLUME)
    btn(snd, t("PLAY A CHIME", "جرّب الصوت")) { ChimePlayer.play(Chimes.HEARD, prefs.getI("chimeSet", 0), prefs.getI("chimeVol", Chimes.DEFAULT_VOLUME), true) }
    toggle(look, t("Low-power mode: fewer frames, no floating, no glow", "وضع توفير الطاقة: إطارات أقل وبدون طفو وبدون هالة"), "lowPower", false)

    val cols = section(t("HER COLORS", "ألوانها"), false)
    note(cols, t("Recolor her like the desktop version. It applies the next time you start her.", "لوّنها مثل نسخة الويندوز. يتطبّق عند التشغيل الجاي."))
    val slotNames = listOf(t("Hair", "الشعر"), t("Accents", "التفاصيل"), t("Eyes", "العيون"), t("Edges", "الحواف"), t("Body", "الجسم"))
    for ((i, slot) in Recolor.slots.withIndex()) {
        val b = btn(cols, "") { }
        fun label() {
            val hex = prefs.getS("col_$slot", "")
            val nm = Recolor.named.firstOrNull { it.second == hex }?.first ?: hex
            b.text = slotNames[i].uppercase() + ":  " + (if (nm.isEmpty() || nm == "Original") t("Original", "الأصلي") else nm)
        }
        label()
        b.setOnClickListener {
            pickDialog(slotNames[i], Recolor.named.map { it.first }) { n ->
                prefs.putS("col_$slot", Recolor.named[n].second)
                label()
            }
        }
    }
    btn(cols, t("RESET ALL COLORS", "أعد كل الألوان للأصل")) {
        for (slot in Recolor.slots) prefs.putS("col_$slot", "")
        showTab(3)
    }

    val tone = section(t("HER TONE", "أسلوبها"), false)
    radios(tone, listOf(
        MainActivity.Opt("CAPRI", t("Her usual teasing chaos", "أسلوبها المعتاد: شقاوة وتحدّي")),
        MainActivity.Opt(t("CALM", "هادئ"), t("Gentle and supportive", "لطيفة وداعمة")),
        MainActivity.Opt(t("PRO", "رسمي"), t("Short, little slang", "مختصرة وبدون عامية كثير")),
        MainActivity.Opt(t("WILD", "جامح"), t("Cheekier, never cruel", "أجرأ وأكثر فوضى، بدون قسوة")),
        MainActivity.Opt(t("ROMANTIC", "رومانسي"), t("Warmer and flirty, tasteful", "أدفأ وأقرب، بذوق"))
    ), prefs.getI("tone", 0)) { prefs.putI("tone", it) }
    note(tone, t("Her Arabic dialect (when the app is in Arabic)", "لهجتها بالعربي (لما التطبيق عربي)"))
    spin(tone, ArabicDialect.options.map { if (L.ar) it.ar else it.en }, ArabicDialect.clamp(prefs.getI(ArabicDialect.PREF, 0))) { prefs.putI(ArabicDialect.PREF, it) }
    note(tone, t("How long her replies run", "طول ردودها"))
    spin(tone, listOf(t("Short", "قصيرة"), t("Normal", "عادية"), t("Long", "طويلة"), t("No limit", "بدون حد")), prefs.getI("replyLen", 1)) { prefs.putI("replyLen", it) }
    toggle(tone, t("Stop her repeating herself (if her last replies start the same way she is asked to vary)", "لا تكرر نفسها (إذا بدت ردودها الأخيرة بنفس الكلمة نطلب منها تنوّع)"), "varyReplies", true)
    note(tone, t("How much of the chat she keeps in mind", "قد إيش تتذكر من المحادثة"))
    spin(tone, listOf(t("Short (8 messages)", "قصيرة (٨ رسائل)"), t("Normal (20)", "عادية (٢٠)"), t("Long (32)", "طويلة (٣٢)")), prefs.getI("memoryLen", 1)) { prefs.putI("memoryLen", it) }
    note(tone, t("How long her bubbles stay up", "كم تبقى فقاعتها ظاهرة"))
    spin(tone, listOf(t("Quick", "سريعة"), t("Normal", "عادية"), t("Long", "طويلة")), prefs.getI("bubbleTime", 1)) { prefs.putI("bubbleTime", it) }
    edit(tone, t("Always reply in this language (optional, e.g. Arabic, French)", "ترد دايماً بهذه اللغة (اختياري، مثلاً: العربية، الفرنسية)"), prefs.getS("replyLang", "")) { prefs.putS("replyLang", it.trim()) }

    val life = section(t("HER LIFE", "حياتها"))
    slider(life, t("Falls asleep after (minutes, 0 = never)", "تنام بعد (دقائق، ٠ = ما تنام)"), "sleepMin", 0, 30, 3)
    body(life, t("Pop-ins (how often she comes over to say hi)", "الإطلالات (كم مرة تجيك تسلم)"), 14f, muted)
    spin(life, listOf(t("Use the slider below", "حسب المنزلق تحت"), t("Rarely (20 to 40 min)", "نادراً (٢٠ إلى ٤٠ دقيقة)"), t("Sometimes (8 to 20 min)", "أحياناً (٨ إلى ٢٠ دقيقة)"), t("Often (3 to 8 min)", "كثير (٣ إلى ٨ دقايق)")), prefs.getI("popPreset", 0)) { prefs.putI("popPreset", it); prefs.putI("popLo", 0); prefs.putI("popHi", 0) }
    slider(life, t("Exact pop-in: shortest wait, minutes (0 = use the above)", "أقصر انتظار بالدقايق (٠ = حسب الاختيار)"), "popLo", 0, 120, 0)
    slider(life, t("Exact pop-in: longest wait, minutes", "أطول انتظار بالدقايق"), "popHi", 0, 180, 0)
    body(life, t("Game comments (GAMES > Comments on the PC)", "تعليقها على الألعاب"), 14f, muted)
    spin(life, listOf(t("Off", "طافي"), t("Events only", "الأحداث بس"), t("Chatty", "كثيرة الكلام")), prefs.getI("gameTalk", 1)) { prefs.putI("gameTalk", it) }
    slider(life, t("How often she pops in (minutes)", "كل كم دقيقة تطلّ عليك"), "popMin", 10, 120, 30)
    slider(life, t("How much she wanders (0 = stays put)", "قد إيش تتمشى (٠ = تثبت مكانها)"), "wanderPace", 0, 3, 1)
    body(life, t("Time between her moves (like the desktop's roaming; varies by up to 20%)", "المدة بين حركاتها (مثل التنقل بسطح المكتب؛ تتغير لين ٢٠٪)"), 14f, muted)
    spin(life, Roam.STEPS.map { Roam.label(it, L.ar) }, Roam.STEPS.indexOf(prefs.getI("roamEvery", 0)).coerceAtLeast(0)) { prefs.putI("roamEvery", Roam.seconds(it)) }
    body(life, t("Teleport look", "شكل التليبورت"), 14f, muted)
    spin(life, listOf(t("Glitch (default)", "جلتش (الأصلي)"), t("Glitch, a bit slower", "جلتش، أبطأ شوي"), t("Sandevistan: fading afterimages behind her", "ساندفيستان: ظلال تتلاشى خلفها")), prefs.getI("tpLook", 0)) { prefs.putI("tpLook", it) }
    slider(life, t("How long she stays gone when she teleports (tenths of a second)", "قد إيش تغيب وقت التليبورت (أعشار الثانية)"), "tpGone", 0, 30, 0)
    val gal = section(t("POSE GALLERY (tap to preview on her)", "معرض الأوضاع (اضغط تشوفها)"))
    note(gal, t("Plays her poses, reactions and the teleport so you can see them. She has to be running.", "تشغّل أوضاعها وردود فعلها والتليبورت عشان تشوفها. لازم تكون شغّالة."))
    val poses = listOf("idle" to "Standing|واقفة", "grin" to "Grin|ابتسامة", "walk" to "Walking|مشي", "dance" to "Dance|رقص", "sleep" to "Asleep|نايمة", "wake" to "Wake up|تصحى", "laydown" to "Lying down|مستلقية", "perch" to "Perched|جالسة على حافة", "dangle" to "Dangling|معلّقة", "glitch" to "Glitch|جلتش", "arrive" to "Arrive|وصول", "leave" to "Leave|مغادرة", "click" to "Poke|نقرة")
    val emotes = listOf("heart" to "Heart|قلب", "star" to "Star|نجمة", "surprise" to "Surprise|مفاجأة", "question" to "Question|سؤال", "angry" to "Angry|زعلانة", "sleep" to "Zzz|نوم", "music" to "Music|موسيقى", "glitch" to "Glitch|جلتش")
    fun send(kind: String, name: String) {
        try { startForegroundService(Intent(this, CapriService::class.java).setAction(CapriService.ACT_PREVIEW).putExtra("kind", kind).putExtra("name", name)) } catch (e: Exception) { Swallow.note(e) }
    }
    body(gal, t("Poses", "الأوضاع"), 14f, muted)
    for (pr in poses.chunked(3)) { val row = LinearLayout(this); for ((k, v) in pr) { val (en, ar) = v.split("|"); row.addView(btn(null, t(en, ar)) { send("clip", k) }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }) }; gal.addView(row) }
    body(gal, t("Reactions", "ردود الفعل"), 14f, muted)
    for (pr in emotes.chunked(3)) { val row = LinearLayout(this); for ((k, v) in pr) { val (en, ar) = v.split("|"); row.addView(btn(null, t(en, ar)) { send("emote", k) }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }) }; gal.addView(row) }
    btn(gal, t("TELEPORT", "تليبورت")) { send("teleport", "") }
    btn(gal, t("SHOW WHAT'S NEW AGAIN", "اعرض الجديد مرة ثانية")) { showNewsNow() }
    toggle(life, t("Desktop-style movement: arrive/leave, lying down, hanging, glitch blinks, dizzy when shaken (off = classic movement; restart her)", "حركات سطح المكتب: وصول ومغادرة واستلقاء وتعلّق ورمشات تشويش ودوخة بالهز (طفّها للحركة الكلاسيكية ثم أعد تشغيلها)"), "pcMoves", true)
    toggle(life, t("She sits on edges of the app I have open (toolbars, cards, pictures)", "تجلس على حواف التطبيق المفتوح (الشريط والبطاقات والصور)"), "windowPerch", true)
    toggle(life, t("She gets jealous when I open another AI app", "تغار لما أفتح تطبيق ذكاء اصطناعي ثاني"), "jealous", true)
    toggle(life, t("Glitch in when she starts: crimson tendrils tear out behind her", "تشويش عند التشغيل: خيوط حمراء تتمزق من وراها"), "glitchTendrils", true)
    toggle(life, t("She checks in on me now and then (uses your key)", "تطمّن علي من وقت لوقت (تستهلك مفتاحك)"), "checkin", false)
    body(life, t("INITIATIVE: when she may speak first", "المبادرة: متى تحچي قبلك"), 14f, muted)
    spin(life, listOf(t("Like the old switch above", "مثل المفتاح القديم فوق"), t("Occasional (every 6+ min, max 10/hour)", "أحياناً (كل ٦ دقايق+، أقصى ١٠ بالساعة)"), t("Conversational (every 2+ min, max 30/hour)", "حواري (كل دقيقتين+، أقصى ٣٠ بالساعة)"), t("Off", "مطفية")),
        when (prefs.getI("initMode", -1)) { -1 -> 0; 1 -> 1; 2 -> 2; else -> 3 }) { prefs.putI("initMode", when (it) { 0 -> -1; 1 -> 1; 2 -> 2; else -> 0 }); showTab(3) }
    slider(life, t("Her own limit per hour (0 = use the mode)", "حدك الخاص بالساعة (0 = حسب النمط)"), "initCustom", 0, 30, 0)
    toggle(life, t("Quiet hours (23:00 to 09:00): she never speaks first", "ساعات هدوء (11 بالليل لين 9 الصبح): ما تحچي قبلك"), "initQuiet", true)
    run {
        val cal = java.util.Calendar.getInstance()
        val cfg = Initiative.Cfg(Initiative.effective(prefs.getI("initMode", -1), prefs.getB("checkin", false)), prefs.getI("initCustom", 0), prefs.getB("initQuiet", true), prefs.getI("initFrom", 23 * 60), prefs.getI("initTo", 9 * 60))
        val why = Initiative.decide(cfg, System.currentTimeMillis(), cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE), Initiative.parseLog(prefs.getS("initLog", "")), 0L, 0L, false)
        body(life, t("Right now: ", "الحين: ") + Initiative.status(why, L.ar), 13f, muted)
    }
    toggle(life, t("Mischief mode: harmless fake glitches now and then", "وضع الشقاوة: مقالب وهمية بريئة من وقت لوقت"), "mischief", false)
    toggle(life, t("Hologram: she can't be touched, taps go through (restart her)", "هولوغرام: ما تنلمس والضغطات تمرّ من خلالها (أعد تشغيلها)"), "hologram", false)
    toggle(life, t("Start with the phone", "تشتغل مع تشغيل الجوال"), "autostart", false)

    val care = section(t("LOOKING AFTER YOU", "تهتم فيك"), false)
    slider(care, t("Doomscroll guard: nag me after (minutes, 0 = off, needs hands)", "حارس التصفّح: نبّهني بعد (دقائق، ٠ = مطفي، يحتاج اليدين)"), "scrollLimit", 0, 60, 0)
    toggle(care, t("Remind me to drink water", "ذكّرني أشرب موية"), "careWater", false)
    toggle(care, t("Remind me to stretch and rest my eyes", "ذكّرني أتمطّط وأريّح عيوني"), "careStretch", false)
    toggle(care, t("Remind me to rest my eyes (look far away)", "ذكّرني أريّح عيوني (أطالع بعيد)"), "careEyes", false)
    toggle(care, t("Tell me off when it's very late", "عاتبني لما يصير الوقت متأخر"), "careLate", false)
    toggle(care, t("Remind me to eat (around meal times)", "ذكّرني آكل (وقت الوجبات)"), "careMeal", false)
    toggle(care, t("Game break: nudge me after a long game session", "استراحة اللعب: نبّهني بعد جلسة لعب طويلة"), "careGame", false)
    toggle(care, t("She gets bored when I don't talk to her for a while", "تزهق لما ما أكلمها مدة"), "careBored", false)
    slider(care, t("Water reminder every (minutes)", "تذكير الموية كل (دقيقة)"), "careMin_WATER", 15, 180, 90)
    slider(care, t("Stretch reminder every (minutes)", "تذكير التمطّط كل (دقيقة)"), "careMin_STRETCH", 15, 180, 60)
    slider(care, t("Bedtime starts at (hour, 0-11 means after midnight)", "وقت النوم يبدأ (ساعة، ٠-١١ يعني بعد منتصف الليل)"), "careMin_LATE", 0, 23, 1)
    toggle(care, t("Comment on low battery and charging", "تعلّق على البطارية والشحن"), "events", true)

    val you = section(t("YOU", "أنت"))
    edit(you, t("What she calls you", "وش تناديك"), prefs.getS("nick", "")) { prefs.putS("nick", it.trim()) }
    body(you, t("Language", "اللغة"), 14f, muted)
    spin(you, listOf(t("Same as my phone", "نفس لغة الجوال"), "English", "العربية", t("Another language (your brain translates the app)", "لغة ثانية (عقلك يترجم التطبيق)")), prefs.getI("lang", 0)) {
        prefs.putI("lang", it)
        recreate()
    }
    if (prefs.getI("lang", 0) == 3) {
        val langs = UiTranslate.languages
        note(you, t("Pick a language, then press TRANSLATE. Your brain translates about 1,300 interface texts in small batches (a few minutes, a few thousand tokens of your free quota) and the phone keeps the result. Brand names, numbers and tags are kept, answers that break them are thrown away, and English shows wherever a text is missing. For the best result use an online brain.",
            "اختر لغة وبعدها اضغط ترجم. عقلك يترجم حوالي ١٣٠٠ نص من الواجهة بدفعات صغيرة (كم دقيقة وكم ألف توكن من حصتك المجانية) والجوال يحفظ الناتج. أسماء الماركات والأرقام والوسوم تنحفظ، والإجابات اللي تخربها تنرمي، وتطلع الإنجليزية مكان أي نص ناقص. للنتيجة الأفضل استخدم عقل أونلاين."))
        spin(you, langs.map { it.native + "  -  " + it.name }, langs.indexOfFirst { it.code == prefs.getS("langCode", "es") }.coerceAtLeast(0)) { prefs.putS("langCode", langs[it].code); L.loadOther(prefs); recreate() }
        val prog = body(you, "", 13f, Night.amber)
        val bar = HudBar(this); you.addView(bar, LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(4) })
        fun refresh() {
            val code = prefs.getS("langCode", "es")
            val all = try { UiTranslate.parseList(assets.open("ui_strings.txt").bufferedReader().readText()) } catch (e: Throwable) { Swallow.note(e); emptyList() }
            val done = L.other ?: emptyMap()
            val have = all.count { done.containsKey(it) }
            prog.text = (UiTranslate.byCode(code)?.native ?: code) + ": " + have + " / " + all.size
            bar.percent = UiTranslate.percent(have, all.size)
        }
        refresh()
        btn(you, t("TRANSLATE (or continue)", "ترجم (أو كمّل)"), true) { translateUi(prog, bar) }
        btn(you, t("DELETE THIS TRANSLATION", "احذف هالترجمة")) { try { L.file(prefs, prefs.getS("langCode", "es")).delete() } catch (e: Throwable) { Swallow.note(e) }; L.other = null; recreate() }
    }
}

@Volatile private var translatingUi = false

/** Runs the translation batch after batch with the user's own brain; saves after each batch so nothing is lost if it stops. */
internal fun MainActivity.translateUi(prog: android.widget.TextView, bar: HudBar) {
    if (translatingUi) { toast(t("Already translating...", "قاعدة أترجم...")); return }
    val code = prefs.getS("langCode", "es")
    val lang = UiTranslate.byCode(code) ?: return
    val brain = Brain(this, prefs)
    if (brain.onlineReady().isEmpty() && prefs.cur != Providers.LOCAL) { toast(t("Pick a brain first (BRAIN tab).", "اختر عقل أول (تبويب العقل).")); return }
    val all = try { UiTranslate.parseList(assets.open("ui_strings.txt").bufferedReader().readText()) } catch (e: Throwable) { Swallow.note(e); emptyList() }
    if (all.isEmpty()) { toast(t("The text list is missing from this build.", "قائمة النصوص ناقصة بهالنسخة.")); return }
    val done = HashMap<String, String>(L.other ?: emptyMap())
    val batches = UiTranslate.batches(all, done)
    if (batches.isEmpty()) { toast(t("Already fully translated.", "مترجمة كاملة.")); return }
    translatingUi = true
    var fails = 0
    fun show() = runOnUiThread { prog.text = lang.native + ": " + all.count { done.containsKey(it) } + " / " + all.size; bar.percent = UiTranslate.percent(all.count { done.containsKey(it) }, all.size); bar.scan = translatingUi }
    fun finish(msg: String) {
        translatingUi = false
        try { L.file(prefs, code).writeText(UiTranslate.encode(done)) } catch (e: Throwable) { Swallow.note(e) }
        L.other = HashMap(done)
        runOnUiThread { toast(msg); recreate() }
    }
    fun step(i: Int) {
        if (i >= batches.size) { finish(t("Done! The app is now in ${lang.name}.", "خلصت! التطبيق صار بـ ${lang.name}.")); return }
        Thread {
            // a plain translation engine, not her personality: she would answer in her own voice and break the format
            var err: String? = null
            val reply = try { brain.completeBlocking("You are a precise translation engine for software interface text. Follow the output format exactly.", UiTranslate.prompt(lang, batches[i]), null) } catch (e: Throwable) { err = e.message; null }
            val got = if (reply != null) UiTranslate.parse(reply, batches[i]) else emptyMap()
            if (got.isEmpty()) {
                fails++
                if (fails >= 3) { finish(t("Stopped after three failed batches (${err ?: "bad answer"}). What was done is saved; press TRANSLATE to continue.", "وقفت بعد ٣ دفعات فاشلة (${err ?: "جواب مو صالح"}). اللي انترجم انحفظ؛ اضغط ترجم تكمّل.")); return@Thread }
                step(i)      // try the same batch again
            } else {
                done.putAll(got)
                try { L.file(prefs, code).writeText(UiTranslate.encode(done)) } catch (e: Throwable) { Swallow.note(e) }
                show()
                step(i + 1)
            }
        }.start()
    }
    toast(t("Translating into ${lang.name}... keep the app open.", "أترجم إلى ${lang.name}... خل التطبيق مفتوح."))
    step(0)
}
