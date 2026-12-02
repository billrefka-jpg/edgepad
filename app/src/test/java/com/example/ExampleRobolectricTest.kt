package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EdgePadDatabase
import com.example.data.model.InstalledAppInfo
import com.example.data.model.ScreenEdge
import com.example.data.model.SlotActionType
import com.example.data.repository.EdgePadRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("EdgePad", appName)
    }

    @Test
    fun `seed defaults populates pads, slots, and edge zones`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EdgePadDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = EdgePadRepository(db, db.edgePadDao())
            val fakeApps = listOf(
                InstalledAppInfo("com.example.browser", "Main", "Browser", null),
                InstalledAppInfo("com.example.notes", "Main", "Notes", null)
            )
            repo.seedDefaultsIfEmpty(fakeApps)

            val pads = repo.getPadsWithSlotsOnce()
            val zones = repo.getEdgeZonesOnce()

            assertEquals(2, pads.size)
            assertEquals("Quick Pad", pads.first().pad.name)
            assertTrue(pads.first().slots.any { it.actionType == SlotActionType.APP })
            assertTrue(zones.any { it.edge == ScreenEdge.RIGHT && it.enabled })
            assertTrue(zones.any { it.edge == ScreenEdge.LEFT && it.enabled })
        } finally {
            db.close()
        }
    }
}
