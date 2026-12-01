package com.kinogo.atv.data.mirror

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MirrorPreferencesCodecTest {
    @Test
    fun codecNormalizesDeduplicatesAndSkipsInvalidEntries() {
        val encoded = MirrorOriginsCodec.encode(
            listOf("kinogo.parts", "https://KINOGO.parts/", "https://kinogo.online"),
        )
        assertEquals(
            listOf("https://kinogo.online", "https://kinogo.parts"),
            MirrorOriginsCodec.decode(encoded + "\nhttp://unsafe.test\nnot a host"),
        )
    }

    @Test
    fun `removal clears manual and selected origin until explicit re-add`() = runTest {
        val store = MirrorPreferencesStore(InMemoryPreferencesDataStore())
        store.addManual("custom.kinogo.tv")
        store.setSelectedOrigin("custom.kinogo.tv")

        store.remove("custom.kinogo.tv")

        assertEquals(emptyList<String>(), store.manualOrigins())
        assertEquals(listOf("https://custom.kinogo.tv"), store.removedOrigins())
        assertNull(store.selectedOrigin())

        store.addManual("custom.kinogo.tv")
        assertEquals(listOf("https://custom.kinogo.tv"), store.manualOrigins())
        assertEquals(emptyList<String>(), store.removedOrigins())
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val mutex = Mutex()
        private val state = MutableStateFlow<Preferences>(emptyPreferences())

        override val data: Flow<Preferences> = state

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = mutex.withLock {
            transform(state.value).also { state.value = it }
        }
    }
}
