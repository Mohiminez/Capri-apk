package eu.kanade.tachiyomi

/** What extensions may ask about the app that runs them. */
object AppInfo {
    // Mihon's numbers, not Capri's: some sources compare them to decide what the app can do
    fun getVersionCode(): Int = 20
    fun getVersionName(): String = "0.19.0"
    fun getSupportedImageMimeTypes(): List<String> = listOf("image/jpeg", "image/png", "image/gif", "image/webp")
}
