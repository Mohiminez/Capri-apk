package app.capri.mobile

import android.content.SharedPreferences

/** An extension's settings while the sandbox lives: they start at the extension's defaults every time. */
class MemoryPrefs : SharedPreferences {
    private val map = HashMap<String, Any?>()

    override fun getAll(): MutableMap<String, *> = synchronized(map) { HashMap(map) }
    override fun contains(key: String?) = synchronized(map) { map.containsKey(key) }
    override fun getString(key: String?, d: String?): String? = synchronized(map) { map[key] as? String ?: d }
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, d: MutableSet<String>?): MutableSet<String>? = synchronized(map) { map[key] as? MutableSet<String> ?: d }
    override fun getInt(key: String?, d: Int) = synchronized(map) { map[key] as? Int ?: d }
    override fun getLong(key: String?, d: Long) = synchronized(map) { map[key] as? Long ?: d }
    override fun getFloat(key: String?, d: Float) = synchronized(map) { map[key] as? Float ?: d }
    override fun getBoolean(key: String?, d: Boolean) = synchronized(map) { map[key] as? Boolean ?: d }
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val changes = ArrayList<() -> Unit>()
        private fun put(key: String?, value: Any?) = apply { changes.add { if (value == null) map.remove(key) else map[key.orEmpty()] = value } }
        override fun putString(key: String?, value: String?) = put(key, value)
        override fun putStringSet(key: String?, values: MutableSet<String>?) = put(key, values?.toMutableSet())
        override fun putInt(key: String?, value: Int) = put(key, value)
        override fun putLong(key: String?, value: Long) = put(key, value)
        override fun putFloat(key: String?, value: Float) = put(key, value)
        override fun putBoolean(key: String?, value: Boolean) = put(key, value)
        override fun remove(key: String?) = put(key, null)
        override fun clear() = apply { changes.add(0) { map.clear() } }
        override fun commit(): Boolean { synchronized(map) { changes.forEach { it() } }; changes.clear(); return true }
        override fun apply() { commit() }
    }
}
