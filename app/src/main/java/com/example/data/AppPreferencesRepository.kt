package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auto_paste_prefs")

data class TargetConfig(
    val fieldX: Int = -1,
    val fieldY: Int = -1,
    val sendX: Int = -1,
    val sendY: Int = -1,
    val hasSendTarget: Boolean = false,
    val pasteDelayMs: Int = 40,
    val panelOffsetX: Int = 32,
    val panelOffsetY: Int = 240
) {
    val isFieldConfigured: Boolean
        get() = fieldX >= 0 && fieldY >= 0

    val isSendConfigured: Boolean
        get() = hasSendTarget && sendX >= 0 && sendY >= 0
}

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val FIELD_X = intPreferencesKey("field_x")
        val FIELD_Y = intPreferencesKey("field_y")
        val SEND_X = intPreferencesKey("send_x")
        val SEND_Y = intPreferencesKey("send_y")
        val HAS_SEND_TARGET = booleanPreferencesKey("has_send_target")
        val PASTE_DELAY_MS = intPreferencesKey("paste_delay_ms")
        val PANEL_OFFSET_X = intPreferencesKey("panel_offset_x")
        val PANEL_OFFSET_Y = intPreferencesKey("panel_offset_y")
    }

    val configFlow: Flow<TargetConfig> = context.dataStore.data.map { prefs ->
        TargetConfig(
            fieldX = prefs[Keys.FIELD_X] ?: -1,
            fieldY = prefs[Keys.FIELD_Y] ?: -1,
            sendX = prefs[Keys.SEND_X] ?: -1,
            sendY = prefs[Keys.SEND_Y] ?: -1,
            hasSendTarget = prefs[Keys.HAS_SEND_TARGET] ?: false,
            pasteDelayMs = (prefs[Keys.PASTE_DELAY_MS] ?: 40).coerceIn(0, 800),
            panelOffsetX = prefs[Keys.PANEL_OFFSET_X] ?: 32,
            panelOffsetY = prefs[Keys.PANEL_OFFSET_Y] ?: 240
        )
    }

    suspend fun saveFieldPosition(x: Int, y: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIELD_X] = x.coerceAtLeast(0)
            prefs[Keys.FIELD_Y] = y.coerceAtLeast(0)
        }
    }

    suspend fun saveSendPosition(x: Int, y: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEND_X] = x.coerceAtLeast(0)
            prefs[Keys.SEND_Y] = y.coerceAtLeast(0)
            prefs[Keys.HAS_SEND_TARGET] = true
        }
    }

    suspend fun clearSendPosition() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_SEND_TARGET] = false
            prefs[Keys.SEND_X] = -1
            prefs[Keys.SEND_Y] = -1
        }
    }

    suspend fun setPasteDelayMs(delayMs: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PASTE_DELAY_MS] = delayMs.coerceIn(0, 800)
        }
    }

    suspend fun savePanelOffset(x: Int, y: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PANEL_OFFSET_X] = x
            prefs[Keys.PANEL_OFFSET_Y] = y
        }
    }
}
