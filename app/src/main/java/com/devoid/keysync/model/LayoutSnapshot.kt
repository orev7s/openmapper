package com.devoid.keysync.model

import kotlinx.serialization.Serializable

@Serializable
data class LayoutSnapshot(val id: Long, val label: String, val items: List<DraggableItem>)

@Serializable
data class LayoutExport(
    val format: String,
    val version: Int,
    val packageName: String,
    val items: List<DraggableItem>
) {
    companion object {
        const val FORMAT = "openmapper-layout"
    }
}
