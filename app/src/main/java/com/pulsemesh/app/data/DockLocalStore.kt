package com.pulsemesh.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.provider.Settings
import com.pulsemesh.app.model.ChatMessage
import com.pulsemesh.app.model.MockMeshData

data class UserProfile(
    val name: String = "",
    val age: String = "",
    val status: String = "Ready for Offline Mesh",
    val publicId: String = "DOCK-0000-0000",
    val avatarColorHex: Long = 0xFFFF5A36,
    val isLocked: Boolean = false,
    val photoUri: String? = null
)

/**
 * Built-in SQLite persistence for Dock (Profile, Trusted Friends, and Offline Messages).
 * Zero external annotation-processor overhead, 100% offline.
 */
class DockLocalStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "dock_mesh.db", null, 2) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("dock_prefs", Context.MODE_PRIVATE)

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
                created_at INTEGER NOT NULL,
                voice_file TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE messages ADD COLUMN voice_file TEXT") }
        }
    }

    private fun buildDefaultPublicId(): String {
        val raw = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull() ?: "dock"
        val hex = ((raw.hashCode().toLong() and 0xFFFFFFFFL)).toString(16).uppercase().padStart(8, '0')
        return "DOCK-${hex.take(4)}-${hex.drop(4).take(4)}"
    }

    fun saveProfile(profile: UserProfile) {
        val existing = loadProfile()
        val finalName = if (existing.isLocked) existing.name else profile.name.trim()
        val finalAge = if (existing.isLocked) existing.age else profile.age.trim()
        val finalPublicId = if (existing.isLocked || existing.publicId != "DOCK-0000-0000") {
            existing.publicId
        } else profile.publicId
        val cv = ContentValues().apply {
            put("id", 1)
            put("name", finalName)
            put("age", finalAge)
            put("status", profile.status)
            put("public_id", finalPublicId)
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
        return UserProfile(publicId = buildDefaultPublicId(), photoUri = savedPhoto)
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
            put("voice_file", msg.voiceFilePath)
        }
        runCatching {
            writableDatabase.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun markDelivered(messageId: String) {
        runCatching {
            val cv = ContentValues().apply { put("delivery_state", "Delivered") }
            writableDatabase.update("messages", cv, "id = ?", arrayOf(messageId))
        }
    }

    fun loadMessages(threadId: String): List<ChatMessage> {
        val out = mutableListOf<ChatMessage>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, sender_id, body, voice_sec, timestamp, delivery_state, voice_file FROM messages WHERE thread_id = ? ORDER BY created_at ASC",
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
                        deliveryState = c.getString(5),
                        voiceFilePath = if (c.isNull(6)) null else c.getString(6)
                    )
                }
            }
        }
        return out
    }

    /** Loads every saved conversation so chats survive an app restart. */
    fun loadAllThreadMessages(): Map<String, List<ChatMessage>> {
        val out = LinkedHashMap<String, MutableList<ChatMessage>>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT thread_id, id, sender_id, body, voice_sec, timestamp, delivery_state, voice_file FROM messages ORDER BY created_at ASC",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val threadId = c.getString(0)
                    val voiceSec = if (c.isNull(4)) null else c.getInt(4)
                    val msg = ChatMessage(
                        id = c.getString(1),
                        senderId = c.getString(2),
                        text = if (c.isNull(3)) null else c.getString(3),
                        voiceDurationSec = voiceSec,
                        voiceWaveform = if (voiceSec != null) MockMeshData.sampleWaveform else emptyList(),
                        timestamp = c.getString(5),
                        deliveryState = c.getString(6),
                        voiceFilePath = if (c.isNull(7)) null else c.getString(7)
                    )
                    out.getOrPut(threadId) { mutableListOf() }.add(msg)
                }
            }
        }
        return out
    }
}
