package app.dotwave.music.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dotwave.music.data.db.DotwaveDb
import app.dotwave.music.data.db.HistoryEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Recently played: remove one, clear all, and undo (put back what was removed). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class HistoryDaoTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), DotwaveDb::class.java)
        .allowMainThreadQueries().build()
    private val dao = db.history()
    private fun e(i: Int) = HistoryEntry("t$i", "Song $i", "A", null, playedAt = i * 1000L, trackJson = "{}")
    private suspend fun ids() = dao.recent().first().map { it.id }

    @After fun close() = db.close()

    @Test fun removeOneThenUndo() = runBlocking {
        listOf(1, 2, 3).forEach { dao.add(e(it)) }
        val removed = listOfNotNull(dao.get("t2")).also { dao.delete("t2") }
        assertEquals(listOf("t3", "t1"), ids())
        dao.addAll(removed)
        assertEquals(listOf("t3", "t2", "t1"), ids()) // back in its old place
    }

    @Test fun clearAllThenUndo() = runBlocking {
        listOf(1, 2, 3).forEach { dao.add(e(it)) }
        val removed = dao.all().also { dao.clear() }
        assertEquals(emptyList<String>(), ids())
        dao.addAll(removed)
        assertEquals(listOf("t3", "t2", "t1"), ids())
    }
}
