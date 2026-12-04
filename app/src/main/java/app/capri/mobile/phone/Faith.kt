package app.capri.mobile

// Capri is for everyone, so the Islamic features (prayer times, qibla, Hijri date, prayer reminders) are an optional module.
// New installs have it off; someone who already set a prayer city before this existed keeps it on.
object Faith {
    fun on(p: Prefs): Boolean = if (p.raw("faith") != null) p.getB("faith", false) else p.raw("prayerCity") != null
}
