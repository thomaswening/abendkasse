package io.github.thomaswening.abendkasse.profile

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A DataStore that keeps its preferences in memory. It saves any number of times, also on Windows, where DataStore's
 * file cannot be replaced (docs/development.md, "Unit tests and screenshots").
 */
private class InMemoryDataStore : DataStore<Preferences> {
    private val preferences = MutableStateFlow(emptyPreferences())

    override val data: Flow<Preferences> = preferences

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val updated = transform(preferences.value)
        preferences.value = updated
        return updated
    }
}

/** An empty profile store in memory. */
internal fun inMemoryProfileStore(): ProfileStore = ProfileStore(InMemoryDataStore())
