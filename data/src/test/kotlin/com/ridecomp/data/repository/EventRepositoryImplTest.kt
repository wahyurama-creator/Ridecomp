package com.ridecomp.data.repository

import com.ridecomp.data.db.entity.SettingEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class EventRepositoryImplTest {
    private val dao = MemorySettingsDao()
    private val repository = EventRepositoryImpl(dao)

    @Test
    fun `events are on until the rider switches them off`() = runTest {
        assertTrue(repository.observeIsOn().first())

        repository.setOn(false)
        assertFalse(repository.observeIsOn().first())
        repository.setOn(true)
        assertTrue(repository.observeIsOn().first())
    }

    @Test
    fun `the next check is kept, and a damaged one counts as none`() = runTest {
        assertNull(repository.nextCheckMs())
        repository.setNextCheckMs(1_800_000_000_000)
        assertEquals(1_800_000_000_000, repository.nextCheckMs())

        dao.upsert(SettingEntity("events.next_check_ms", "soon"))
        assertNull(repository.nextCheckMs())
    }

    @Test
    fun `the closed events are kept in order`() = runTest {
        assertEquals(emptyList(), repository.observeClosed().first())

        repository.setClosed(listOf("ramadan-2027", "lebaran-2027"))
        assertEquals(listOf("ramadan-2027", "lebaran-2027"), repository.observeClosed().first())

        repository.setClosed(emptyList())
        assertEquals(emptyList(), repository.observeClosed().first())
    }
}
