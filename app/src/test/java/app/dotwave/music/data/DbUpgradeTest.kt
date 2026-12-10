package app.dotwave.music.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dotwave.music.data.db.DotwaveDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Updating the app keeps liked songs and history: the version 1 database opens as version 2. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DbUpgradeTest {
    @Test fun version1DatabaseUpgrades() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val file = ctx.getDatabasePath("upgrade-test.db").apply { parentFile?.mkdirs(); delete() }
        // Build the exact version 1 database from its exported schema.
        val schema = Json.parseToJsonElement(File("schemas/app.dotwave.music.data.db.DotwaveDb/1.json").readText()).jsonObject["database"]!!.jsonObject
        val hash = schema["identityHash"]!!.jsonPrimitive.content
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val o = e.jsonObject
                db.execSQL(o["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", o["tableName"]!!.jsonPrimitive.content))
            }
            schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content.replace("\${IDENTITY_HASH}", hash)) }
            db.execSQL("INSERT INTO history (id, title, artist, artworkUrl, playedAt, trackJson) VALUES ('t1', 'Song', 'A', NULL, 1, '{}')")
            db.version = 1
        }
        val room = Room.databaseBuilder(ctx, DotwaveDb::class.java, file.absolutePath).allowMainThreadQueries().build()
        assertEquals(listOf("t1"), room.history().recent().first().map { it.id })
        assertEquals(0, room.playlists().all().first().size)
        room.close()
    }
}
