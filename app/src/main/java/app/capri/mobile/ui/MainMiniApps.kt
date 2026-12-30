package app.capri.mobile

import android.app.AlertDialog
import android.content.Intent

// MINI APPS: add a .capri-app file, read what it can do, turn it on, open it.

internal fun MainActivity.miniApps() {
    val box = section(t("MINI APPS", "التطبيقات المصغّرة"))
    note(box, t("Small web apps in one .capri-app file, the same ones as on the PC. Each runs in its own box and can't see your files or chats. Off until you turn it on. Only add ones from people you trust.",
        "تطبيقات صغيرة بملف واحد ‎.capri-app‎ نفس مال البيسي. كل واحد يشتغل بصندوقه وما يشوف ملفاتك ولا محادثاتك. مطفي لين تشغّله. ضيف بس التطبيقات اللي تثق بمصدرها."))
    for (e in MiniAppStore.all(this)) {
        val a = e.app
        body(box, a.name + (if (a.version.isEmpty()) "" else " v" + a.version) + if (e.on) "" else t("  \u00B7  OFF", "  \u00B7  مطفي"), 15f, Night.white, true)
        note(box, a.about)
        if (e.on) {
            btn(box, t("OPEN ", "افتح ") + a.name, true) { MiniAppStore.open(this, a.tool, "") }
            btn(box, t("TURN OFF ", "طفّي ") + a.name) { MiniAppStore.turn(this, a.id, null); showTab(tab) }
        } else btn(box, t("TURN ON ", "شغّل ") + a.name) {
            val reach = (if (a.hosts.isEmpty()) t("It asks for no websites, and normal web loading is blocked.", "ما يطلب أي موقع، والتحميل العادي من النت مقفول.")
                else t("Normal web loading is limited to these sites:", "التحميل العادي من النت محصور بهالمواقع:") + a.hosts.joinToString("") { "\n- $it" }) +
                "\n" + t("This is not a hard guarantee on Android: a hostile app could still send data out another way. Turn on only ones you trust.", "هذا مو ضمان مطلق بأندرويد: تطبيق خبيث يكدر يطلّع بيانات بطريقة ثانية. شغّل بس اللي تثق بيه.") +
                (if (a.takes.isEmpty()) "" else "\n\n" + t("She is told it takes: ", "ينقال لها إنه يستقبل: ") + a.takes)
            darkDialog(AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(a.name + (if (a.author.isEmpty()) "" else t(", by ", "، من ") + a.author))
                .setMessage(reach + "\n\n" + t("It can show you a line, keep its own notes and read text she hands it. It can't see your files, chats or memory.", "يقدر يعرض لك سطر، يحفظ ملاحظاته ويقرأ النص اللي تعطيه إياه. ما يشوف ملفاتك ولا محادثاتك ولا ذاكرتها.") +
                    "\n\nSHA-256: " + e.hash)
                .setPositiveButton(t("TURN IT ON", "شغّله")) { _, _ -> MiniAppStore.turn(this, a.id, e.hash); showTab(tab) }
                .setNegativeButton(t("CANCEL", "إلغاء"), null).create())
        }
        btn(box, t("REMOVE ", "احذف ") + a.name) { MiniAppStore.remove(this, a.id); showTab(tab) }
    }
    btn(box, t("ADD A .capri-app FILE", "أضف ملف ‎.capri-app‎"), true) {
        try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 41) }
        catch (e: Exception) { toast(t("No file picker on this phone.", "ما في منتقي ملفات بهالجوال.")) }
    }
}

internal fun MainActivity.miniAppPicked(uri: android.net.Uri) {
    try {
        val bytes = contentResolver.openInputStream(uri)?.use { Zips.readCapped(it, MiniApps.LARGEST) } ?: return
        val found = MiniApps.parse(bytes.toString(Charsets.UTF_8))
        fun add() {
            val app = MiniAppStore.install(this, bytes)
            toast(app.name + t(" added. Turn it on to use it.", " انضاف. شغّله حتى تستعمله."))
            showTab(tab)
        }
        if (!MiniAppStore.replaces(this, found.id, bytes)) add()
        else darkDialog(AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(found.name)
            .setMessage(t("A different mini-app with this id is already here. Replace it? Its saved notes are cleared.", "في تطبيق مصغّر ثاني بنفس المعرّف. أبدله؟ ملاحظاته المحفوظة تنمسح."))
            .setPositiveButton(t("REPLACE", "بدّل")) { _, _ -> try { add() } catch (e: Exception) { Swallow.note(e) } }
            .setNegativeButton(t("CANCEL", "إلغاء"), null).create())
    } catch (e: MiniApps.Bad) { toast(e.message ?: "") }
    catch (e: Exception) { Swallow.note(e); toast(t("Couldn't read that file (up to 512 KB).", "ما انقرأ الملف (لغاية ٥١٢ كيلو).")) }
}
