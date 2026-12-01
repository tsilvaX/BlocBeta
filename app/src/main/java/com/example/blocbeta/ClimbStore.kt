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
    val createdAt: Long = System.currentTimeMillis()
) {
    val gradeLabel: String
        get() = if (grade == -1) "VB" else "V$grade"
}

class ClimbStore private constructor(context: Context) :
    SQLiteOpenHelper(context, "blocbeta.db", null, 1) {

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
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // Add a migration when the database structure changes.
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
                    )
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

        val values = ContentValues().apply {
            put("name", climb.name.trim())
            put("grade", climb.grade)
            put("status", climb.status)
            put("notes", climb.notes.trim())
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

        return climb.id
    }

    fun delete(id: Long) {
        val deleted = writableDatabase.delete(
            "climbs",
            "id = ?",
            arrayOf(id.toString())
        )

        check(deleted == 1) {
            "This climb no longer exists."
        }
    }

    companion object {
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