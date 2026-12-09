package com.example.blocbeta

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

data class Climb(
    val id: Long = 0,
    val name: String,
    val grade: Int,
    val status: String,
    val notes: String,
    val createdAt: Long = System.currentTimeMillis(),
    val photoName: String? = null
) {
    val gradeLabel: String
        get() = if (grade == -1) "VB" else "V$grade"
}

class ClimbStore private constructor(private val context: Context, name: String = "blocbeta.db") :
    SQLiteOpenHelper(context, name, null, 2) {

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE climbs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                grade INTEGER NOT NULL,
                status TEXT NOT NULL,
                notes TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                photo_name TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE climbs ADD COLUMN photo_name TEXT")
    }

    fun <T> runAsync(
        work: () -> T,
        finished: (Result<T>) -> Unit
    ) {
        executor.execute {
            val result = runCatching(work)
            main.post { finished(result) }
        }
    }

    fun all(): List<Climb> {
        val climbs = mutableListOf<Climb>()

        readableDatabase.query(
            "climbs",
            null,
            null,
            null,
            null,
            null,
            "created_at DESC, id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val climb = Climb(
                    id = cursor.getLong(
                        cursor.getColumnIndexOrThrow("id")
                    ),
                    name = cursor.getString(
                        cursor.getColumnIndexOrThrow("name")
                    ),
                    grade = cursor.getInt(
                        cursor.getColumnIndexOrThrow("grade")
                    ),
                    status = cursor.getString(
                        cursor.getColumnIndexOrThrow("status")
                    ),
                    notes = cursor.getString(
                        cursor.getColumnIndexOrThrow("notes")
                    ),
                    createdAt = cursor.getLong(
                        cursor.getColumnIndexOrThrow("created_at")
                    ),
                    photoName = cursor.getString(cursor.getColumnIndexOrThrow("photo_name"))
                )

                climbs.add(climb)
            }
        }

        return climbs
    }

    fun save(climb: Climb): Long {
        require(climb.name.isNotBlank())
        require(climb.grade in -1..17)
        require(climb.status in STATUSES)
        val previousPhoto = if (climb.id == 0L) null else existingPhoto(climb.id)
        require(climb.photoName == null || climb.photoName == previousPhoto ||
            ClimbPhotos.exists(context, climb.photoName))

        val values = ContentValues().apply {
            put("name", climb.name.trim())
            put("grade", climb.grade)
            put("status", climb.status)
            put("notes", climb.notes.trim())
            put("photo_name", climb.photoName)
        }

        if (climb.id == 0L) {
            values.put("created_at", climb.createdAt)
            return writableDatabase.insertOrThrow(
                "climbs",
                null,
                values
            )
        }

        val updated = writableDatabase.update(
            "climbs",
            values,
            "id = ?",
            arrayOf(climb.id.toString())
        )

        check(updated == 1) {
            "This climb no longer exists."
        }

        if (previousPhoto != climb.photoName) ClimbPhotos.delete(context, previousPhoto)
        return climb.id
    }

    fun deleteDraftPhoto(name: String?) { ClimbPhotos.delete(context, name) }

    private fun existingPhoto(id: Long): String? =
        readableDatabase.query(
            "climbs", arrayOf("photo_name"), "id = ?", arrayOf(id.toString()), null, null, null
        ).use { if (it.moveToFirst()) it.getString(0) else null }

    fun delete(id: Long) {
        val previousPhoto = existingPhoto(id)
        val deleted = writableDatabase.delete(
            "climbs",
            "id = ?",
            arrayOf(id.toString())
        )

        check(deleted == 1) {
            "This climb no longer exists."
        }
        ClimbPhotos.delete(context, previousPhoto)
    }

    companion object {
        internal fun openForTest(context: Context, name: String) = ClimbStore(context, name)

        val STATUSES = listOf(
            "In progress",
            "Completed",
            "Gave up"
        )

        @Volatile
        private var instance: ClimbStore? = null

        fun get(context: Context): ClimbStore {
            return instance ?: synchronized(this) {
                instance ?: ClimbStore(
                    context.applicationContext
                ).also {
                    instance = it
                }
            }
        }
    }
}