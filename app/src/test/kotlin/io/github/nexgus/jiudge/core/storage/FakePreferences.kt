package io.github.nexgus.jiudge.core.storage

import android.content.SharedPreferences

/** 記憶體中的 SharedPreferences. [disk] 只含已 commit 的內容. 型別不符時與實際的實作相同, 拋出 ClassCastException. */
class FakePreferences(
    initial: Map<String, Any> = emptyMap(),
) : SharedPreferences {
    private val memory = initial.toMutableMap()

    var disk: Map<String, Any> = initial.toMap()
        private set

    override fun getAll(): Map<String, *> = synchronized(memory) { memory.toMap() }

    private inline fun <reified T> read(key: String): T? = synchronized(memory) { memory[key] }?.let { it as T }

    override fun getString(
        key: String,
        defValue: String?,
    ): String? = read<String>(key) ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(
        key: String,
        defValues: Set<String>?,
    ): Set<String>? = read<Set<*>>(key) as Set<String>? ?: defValues

    override fun getInt(
        key: String,
        defValue: Int,
    ): Int = read<Int>(key) ?: defValue

    override fun getLong(
        key: String,
        defValue: Long,
    ): Long = read<Long>(key) ?: defValue

    override fun getFloat(
        key: String,
        defValue: Float,
    ): Float = read<Float>(key) ?: defValue

    override fun getBoolean(
        key: String,
        defValue: Boolean,
    ): Boolean = read<Boolean>(key) ?: defValue

    override fun contains(key: String): Boolean = synchronized(memory) { key in memory }

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    private inner class Editor : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()

        private fun change(
            key: String,
            value: Any?,
        ) = apply { changes[key] = value }

        override fun putString(
            key: String,
            value: String?,
        ) = change(key, value)

        override fun putStringSet(
            key: String,
            values: Set<String>?,
        ) = change(key, values)

        override fun putInt(
            key: String,
            value: Int,
        ) = change(key, value)

        override fun putLong(
            key: String,
            value: Long,
        ) = change(key, value)

        override fun putFloat(
            key: String,
            value: Float,
        ) = change(key, value)

        override fun putBoolean(
            key: String,
            value: Boolean,
        ) = change(key, value)

        override fun remove(key: String) = change(key, null)

        override fun clear() = throw UnsupportedOperationException()

        override fun commit(): Boolean {
            apply()
            disk = synchronized(memory) { memory.toMap() }
            return true
        }

        override fun apply() =
            synchronized(memory) {
                for ((key, value) in changes) if (value == null) memory.remove(key) else memory[key] = value
            }
    }
}
