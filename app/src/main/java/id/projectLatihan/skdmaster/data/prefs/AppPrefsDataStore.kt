package id.projectLatihan.skdmaster.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

val Context.skdPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(name = "skd_master_prefs")
