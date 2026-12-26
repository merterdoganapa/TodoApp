package com.mea.todoapp.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.db.SectionEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** People update the app without losing anything. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Builds the database as [version] of the app did, from the schema that was saved back then. */
    private fun create(name: String, version: Int): SQLiteDatabase {
        val schema = Json.parseToJsonElement(File("schemas/${AppDatabase::class.qualifiedName}/$version.json").readText())
            .jsonObject.getValue("database").jsonObject
        fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
        val file = context.getDatabasePath(name).also { it.parentFile!!.mkdirs() }
        return SQLiteDatabase.openOrCreateDatabase(file, null).apply {
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity.text("tableName")
                execSQL(entity.text("createSql").replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { execSQL(it.jsonObject.text("createSql").replace("\${TABLE_NAME}", table)) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { execSQL(it.jsonPrimitive.content) }
            this.version = version
        }
    }

    @Test
    fun `tasks of the first version survive`() = runBlocking {
        create("old.db", 1).use {
            it.execSQL(
                "INSERT INTO tasks (id, title, notes, priority, dueDay, dueMinute, isPinned, isCompleted, createdAt, sortOrder) " +
                    "VALUES (7, 'Kirayı öde', 'IBAN', 3, 20000, 600, 1, 0, 5, 2)",
            )
            it.execSQL("INSERT INTO reminders (taskId, minutesBefore) VALUES (7, 10)")
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, "old.db").allowMainThreadQueries().build()
        val row = db.taskDao().details(7)!!
        assertEquals("Kirayı öde", row.task.title)
        assertEquals(600, row.task.dueMinute)
        assertEquals(listOf(10), row.reminders.map { it.minutesBefore })
        assertNull(row.task.durationMinutes)
        db.close()
    }

    @Test
    fun `lists of the second version can get sections`() = runBlocking {
        create("second.db", 2).use {
            it.execSQL("INSERT INTO lists (id, name, color, emoji, sortOrder, isArchived) VALUES (3, 'İş', 1, '💼', 0, 0)")
            it.execSQL(
                "INSERT INTO tasks (id, title, notes, listId, priority, isPinned, isCompleted, createdAt, sortOrder, durationMinutes) " +
                    "VALUES (7, 'Rapor', '', 3, 0, 0, 0, 5, 2, 45)",
            )
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, "second.db").allowMainThreadQueries().build()
        val row = db.taskDao().details(7)!!
        assertEquals("İş", row.list!!.name)
        assertEquals(45, row.task.durationMinutes)
        assertNull(row.task.sectionId)
        val section = db.organizeDao().upsertSection(SectionEntity(listId = 3, name = "Yapılacak"))
        db.taskDao().update(row.task.copy(sectionId = section))
        assertEquals(section, db.taskDao().get(7)!!.sectionId)
        db.close()
    }
}
