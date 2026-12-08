package com.ldlywt.note.utils

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ldlywt.note.App
import com.ldlywt.note.ui.page.SortTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val SHARED_PREFERENCES_STORE_NAME = "SHARED_PREFERENCES"
private val Context.sharedDataStore by preferencesDataStore(name = SHARED_PREFERENCES_STORE_NAME)

/** 搜索历史按换行符分隔保存，搜索关键词里几乎不会出现换行。 */
private const val SEARCH_HISTORY_DELIMITER = "\n"

/** 最多保留多少条搜索历史。 */
private const val SEARCH_HISTORY_MAX = 20

object SharedPreferencesUtils {
    private object PreferencesKeys {
        val SORT_TIME = stringPreferencesKey("sort_time")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
    }

    private val sharedPreferences = App.instance.sharedDataStore


    val sortTime: Flow<SortTime> = sharedPreferences.getEnum(PreferencesKeys.SORT_TIME, SortTime.UPDATE_TIME_DESC)

    /** Saved search keywords, newest first. */
    val searchHistory: Flow<List<String>> =
        sharedPreferences.getString(PreferencesKeys.SEARCH_HISTORY, null).map { saved ->
            saved?.split(SEARCH_HISTORY_DELIMITER)
                ?.filter { it.isNotBlank() }
                ?.take(SEARCH_HISTORY_MAX)
                ?: emptyList()
        }



    private suspend fun <T> updatePreference(key: Preferences.Key<T>, value: T?) {
        sharedPreferences.edit { preferences ->
            if(value!=null) {
                preferences[key] = value
            }else{
                preferences.remove(key)
            }
        }
    }

    suspend fun updateSortTime(sortTime: SortTime) {
        updatePreference(PreferencesKeys.SORT_TIME, sortTime.name)
    }

    suspend fun updateSearchHistory(history: List<String>) {
        val saved = history
            .filter { it.isNotBlank() }
            .take(SEARCH_HISTORY_MAX)
            .joinToString(SEARCH_HISTORY_DELIMITER)
        updatePreference(PreferencesKeys.SEARCH_HISTORY, saved.ifBlank { null })
    }



}