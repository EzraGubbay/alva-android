package com.ezragubbay.alva.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

enum class ThemeChoice { System, Light, Dark }

data class Recent(val uri: String, val name: String)

data class Settings(
    val theme: ThemeChoice = ThemeChoice.System,
    val scale: Float = 1f,
    val recents: List<Recent> = emptyList(),
    /** The file that was open when Alva was last left, reopened on the next start. */
    val lastOpen: String? = null,
)

const val MIN_SCALE = 0.8f
const val MAX_SCALE = 1.6f
private const val MAX_RECENTS = 30

class SettingsStore(private val context: Context) {
    private val theme = stringPreferencesKey("theme")
    private val scale = floatPreferencesKey("scale")
    private val recents = stringPreferencesKey("recents")
    private val lastOpen = stringPreferencesKey("lastOpen")

    val settings: Flow<Settings> =
        context.store.data.map { prefs ->
            Settings(
                theme = ThemeChoice.entries.firstOrNull { it.name == prefs[theme] } ?: ThemeChoice.System,
                scale = (prefs[scale] ?: 1f).coerceIn(MIN_SCALE, MAX_SCALE),
                recents = decode(prefs[recents].orEmpty()),
                lastOpen = prefs[lastOpen],
            )
        }

    suspend fun setTheme(choice: ThemeChoice) = context.store.edit { it[theme] = choice.name }

    suspend fun setScale(value: Float) = context.store.edit { it[scale] = value.coerceIn(MIN_SCALE, MAX_SCALE) }

    suspend fun setLastOpen(uri: String?) =
        context.store.edit { if (uri == null) it.remove(lastOpen) else it[lastOpen] = uri }

    suspend fun addRecent(recent: Recent) =
        context.store.edit { prefs ->
            val list = listOf(recent) + decode(prefs[recents].orEmpty()).filter { it.uri != recent.uri }
            prefs[recents] = encode(list.take(MAX_RECENTS))
        }

    suspend fun removeRecent(uri: String) =
        context.store.edit { prefs ->
            prefs[recents] = encode(decode(prefs[recents].orEmpty()).filter { it.uri != uri })
        }

    // One recent per line: the address, a tab, the name. Neither can hold a tab or a line break once cleaned.
    private fun encode(list: List<Recent>): String =
        list.joinToString("\n") { it.uri + "\t" + it.name.replace(Regex("[\t\n]"), " ") }

    private fun decode(text: String): List<Recent> =
        text.lines().mapNotNull { line ->
            val tab = line.indexOf('\t')
            if (tab <= 0) null else Recent(line.substring(0, tab), line.substring(tab + 1))
        }
}
