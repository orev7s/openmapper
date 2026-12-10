package com.devoid.keysync.model

import androidx.compose.ui.geometry.Offset
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutExportTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun exportRoundTrips() {
        val items = listOf<DraggableItem>(
            DraggableItem.VariableKey(1, Offset(10f, 20f), 29, 100),
            DraggableItem.WASDGroup(2, Offset(5f, 6f))
        )
        val text = json.encodeToString(LayoutExport(LayoutExport.FORMAT, 1, "com.example.game", items))
        val back = json.decodeFromString<LayoutExport>(text)
        assertEquals(items, back.items)
        assertEquals("com.example.game", back.packageName)
    }
}
