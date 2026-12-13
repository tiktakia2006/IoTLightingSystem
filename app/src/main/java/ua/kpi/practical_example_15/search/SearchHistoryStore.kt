package ua.kpi.practical_example_15.search

import android.content.Context

interface SearchHistoryStore {
    fun load(): List<String>
    fun save(items: List<String>)
}

class InMemorySearchHistoryStore(initial: List<String> = emptyList()) : SearchHistoryStore {
    private var items: List<String> = initial

    override fun load(): List<String> = items

    override fun save(items: List<String>) {
        this.items = items
    }
}

class PreferencesSearchHistoryStore(context: Context) : SearchHistoryStore {
    private val prefs = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun load(): List<String> =
        prefs.getString(KEY, "").orEmpty().split('\n').filter { it.isNotBlank() }

    override fun save(items: List<String>) {
        prefs.edit().putString(KEY, items.joinToString("\n")).apply()
    }

    private companion object {
        const val FILE_NAME = "iot_search_history"
        const val KEY = "recent"
    }
}
