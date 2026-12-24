package com.pulsemesh.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.pulsemesh.app.model.ChatMessage
import com.pulsemesh.app.model.MockMeshData

data class UserProfile(
    val name: String = "Manik Shil",
    val age: String = "22",
    val status: String = "Ready for Offline Mesh",
    val publicId: String = "DOCK-9F4A-C812",
    val avatarColorHex: Long = 0xFFFF5A36,
    val isLocked: Boolean = false,
    val photoUri: String? = null
)

/**
 * Built-in SQLite persistence for Dock (Profile, Trusted Friends, and Offline Messages).
 * Zero external annotation-processor overhead, 100% offline.
 */
class DockLocalStore(context: Context) :
    SQLiteOpenHelper(context, "dock_mesh.db", null, 1) {

    private val prefs = context.applicationContext.getSharedPreferences("dock_prefs", Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS profile (
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                age TEXT NOT NULL,
                status TEXT NOT NULL,
                public_id TEXT NOT NULL,
                avatar_color INTEGER NOT NULL DEFAULT -42442,
                is_locked INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS messages (
                id TEXT PRIMARY KEY,
                thread_id TEXT NOT NULL,
                sender_id TEXT NOT NULL,
                body TEXT,
                voice_sec INTEGER,
                timestamp TEXT NOT NULL,
                delivery_state TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun saveProfile(profile: UserProfile) {
        val existing = loadProfile()
        val finalName = if (existing.isLocked) existing.name else profile.name
        val finalAge = if (existing.isLocked) existing.age else profile.age
        val cv = ContentValues().apply {
            put("id", 1)
            put("name", finalName)
            put("age", finalAge)
            put("status", profile.status)
            put("public_id", profile.publicId)
            put("avatar_color", profile.avatarColorHex)
            put("is_locked", if (profile.isLocked || existing.isLocked) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("profile", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        profile.photoUri?.let { prefs.edit().putString("photo_uri", it).apply() }
    }

    fun loadProfile(): UserProfile {
        val savedPhoto = prefs.getString("photo_uri", null)
        try {
            readableDatabase.rawQuery(
                "SELECT name, age, status, public_id, avatar_color, is_locked FROM profile WHERE id = 1",
                null
            ).use { c ->
                if (c.moveToFirst()) {
                    return UserProfile(
                        name = c.getString(0),
                        age = c.getString(1),
                        status = c.getString(2),
                        publicId = c.getString(3),
                        avatarColorHex = c.getLong(4),
                        isLocked = c.getInt(5) == 1,
                        photoUri = savedPhoto
                    )
                }
            }
        } catch (_: Exception) {
        }
        return UserProfile(photoUri = savedPhoto)
    }

    fun saveMessage(threadId: String, msg: ChatMessage) {
        val cv = ContentValues().apply {
            put("id", msg.id)
            put("thread_id", threadId)
            put("sender_id", msg.senderId)
            put("body", msg.text)
            put("voice_sec", msg.voiceDurationSec)
            put("timestamp", msg.timestamp)
            put("delivery_state", msg.deliveryState)
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadMessages(threadId: String): List<ChatMessage> {
        val out = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT id, sender_id, body, voice_sec, timestamp, delivery_state FROM messages WHERE thread_id = ? ORDER BY created_at ASC",
            arrayOf(threadId)
        ).use { c ->
            while (c.moveToNext()) {
                val voiceSec = if (c.isNull(3)) null else c.getInt(3)
                out += ChatMessage(
                    id = c.getString(0),
                    senderId = c.getString(1),
                    text = if (c.isNull(2)) null else c.getString(2),
                    voiceDurationSec = voiceSec,
                    voiceWaveform = if (voiceSec != null) MockMeshData.sampleWaveform else emptyList(),
                    timestamp = c.getString(4),
                    deliveryState = c.getString(5)
                )
            }
        }
        return out
    }
}
