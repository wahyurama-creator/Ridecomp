package com.ridecomp.core.testing

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.PlacePack
import com.ridecomp.core.repository.PlacePackRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

public class FakePlacePackRepository : PlacePackRepository {
    public val packs: MutableStateFlow<List<PlacePack>> = MutableStateFlow(emptyList())

    override fun observeAll(): Flow<List<PlacePack>> = packs

    override suspend fun cleanTemporary(keepDownloads: Set<String>): Unit = Unit

    public fun add(name: String, sizeBytes: Long) {
        val pack = PlacePack(name, sizeBytes, MapBounds(0.0, 0.0, 1.0, 1.0), "/places/$name")
        packs.value = packs.value.filterNot { it.name == name } + pack
    }

    override suspend fun delete(name: String) {
        packs.value = packs.value.filterNot { it.name == name }
    }
}
