package com.ridecomp.core.testing

import com.ridecomp.core.engine.elevation.StoredElevationPack
import com.ridecomp.core.repository.ElevationPackRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

public class FakeElevationPackRepository : ElevationPackRepository {
    public val packs: MutableStateFlow<List<StoredElevationPack>> = MutableStateFlow(emptyList())

    override fun observeAll(): Flow<List<StoredElevationPack>> = packs

    override suspend fun cleanTemporary(keepDownloads: Set<String>): Unit = Unit

    public fun add(name: String, sizeBytes: Long) {
        packs.value = packs.value.filterNot { it.name == name } + StoredElevationPack(name, sizeBytes)
    }

    override suspend fun delete(name: String) {
        packs.value = packs.value.filterNot { it.name == name }
    }
}
