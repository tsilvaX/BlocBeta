package com.example.blocbeta

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ClimbPhotoMigrationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun v1ClimbIsKeptAndPhotoCanBeAddedReplacedAndRemoved() {
        val databaseName = "climb-photo-test-${UUID.randomUUID()}.db"
        val databaseFile = context.getDatabasePath(databaseName)
        databaseFile.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(databaseFile, null).use { old ->
            old.execSQL(
                """
                CREATE TABLE climbs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL, grade INTEGER NOT NULL, status TEXT NOT NULL,
                    notes TEXT NOT NULL, created_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
            old.execSQL("INSERT INTO climbs VALUES (3, 'Blue Wall', 4, 'In progress', 'Heel hook', 123)")
            old.version = 1
        }

        val photos = mutableListOf<String>()
        val store = ClimbStore.openForTest(context, databaseName)
        try {
            val original = store.all().single()
            assertEquals(3L, original.id)
            assertEquals("Blue Wall", original.name)
            assertEquals("Heel hook", original.notes)
            assertNull(original.photoName)

            val first = samplePhoto().also(photos::add)
            store.save(original.copy(photoName = first))
            assertEquals(first, store.all().single().photoName)
            assertTrue(ClimbPhotos.exists(context, first))

            val second = samplePhoto().also(photos::add)
            store.save(original.copy(photoName = second))
            assertEquals(second, store.all().single().photoName)
            assertFalse(ClimbPhotos.exists(context, first))

            store.save(original.copy(photoName = null))
            assertNull(store.all().single().photoName)
            assertFalse(ClimbPhotos.exists(context, second))

            val third = samplePhoto().also(photos::add)
            store.save(original.copy(photoName = third))
            store.delete(original.id)
            assertTrue(store.all().isEmpty())
            assertFalse(ClimbPhotos.exists(context, third))
        } finally {
            store.close()
            context.deleteDatabase(databaseName)
            photos.forEach { ClimbPhotos.delete(context, it) }
        }
    }

    @Test
    fun cameraUriUsesIsolatedProviderAndImportedPhotoIsBounded() {
        val name = ClimbPhotos.newCapture(context)
        var saved: String? = null
        try {
            val uri = ClimbPhotos.captureUri(context, name)
            assertEquals("content", uri.scheme)
            assertEquals("${context.packageName}.climb-camera", uri.authority)
            assertEquals("camera_drafts", uri.pathSegments.first())
            val image = Bitmap.createBitmap(2400, 400, Bitmap.Config.ARGB_8888)
            image.eraseColor(Color.CYAN)
            context.contentResolver.openOutputStream(uri)!!.use {
                assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 92, it))
            }
            image.recycle()
            val savedName = ClimbPhotos.importPhoto(context, uri)
            saved = savedName
            assertTrue(ClimbPhotos.exists(context, savedName))
            val file = context.filesDir.resolve("climb-photos").resolve(savedName)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            assertEquals(1440, bounds.outWidth)
            assertEquals(240, bounds.outHeight)
            assertFalse(ClimbPhotos.isPhotoName("../test.jpg"))
        } finally {
            ClimbPhotos.discardCapture(context, name)
            ClimbPhotos.delete(context, saved)
        }
    }

    private fun samplePhoto(): String {
        val capture = ClimbPhotos.newCapture(context)
        try {
            val uri = ClimbPhotos.captureUri(context, capture)
            val image = Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888)
            context.contentResolver.openOutputStream(uri)!!.use {
                image.compress(Bitmap.CompressFormat.JPEG, 80, it)
            }
            image.recycle()
            return ClimbPhotos.importPhoto(context, uri)
        } finally {
            ClimbPhotos.discardCapture(context, capture)
        }
    }
}
