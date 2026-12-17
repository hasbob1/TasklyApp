package com.noor.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

data class ChatItem(val role: String, val text: String)

@Entity(tableName = "chat_conversation")
data class ChatConversation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val updatedAt: Long,
    val itemsJson: String,
    val historyJson: String
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_conversation ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ChatConversation>>

    @Query("SELECT * FROM chat_conversation ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(): ChatConversation?

    @Query("SELECT * FROM chat_conversation WHERE id = :id")
    suspend fun get(id: Long): ChatConversation?

    @Upsert
    suspend fun upsert(conversation: ChatConversation): Long

    @Query("DELETE FROM chat_conversation WHERE id = :id")
    suspend fun delete(id: Long)
}

data class ChatSnapshot(val id: Long, val title: String, val items: List<ChatItem>, val history: List<JSONObject>)

object ChatCodec {
    const val DEFAULT_TITLE = "محادثة جديدة"

    fun titleFor(items: List<ChatItem>): String {
        val first = items.firstOrNull { it.role == "user" }?.text?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        return when {
            first.isEmpty() -> DEFAULT_TITLE
            first.length > 40 -> first.take(40) + "…"
            else -> first
        }
    }

    fun encodeItems(items: List<ChatItem>): String {
        val array = JSONArray()
        items.forEach { array.put(JSONObject().put("role", it.role).put("text", it.text)) }
        return array.toString()
    }

    fun decodeItems(json: String): List<ChatItem> {
        val array = JSONArray(json)
        return (0 until array.length()).map {
            val item = array.getJSONObject(it)
            ChatItem(item.getString("role"), item.getString("text"))
        }
    }

    fun encodeHistory(history: List<JSONObject>): String = JSONArray(history).toString()

    fun decodeHistory(json: String): List<JSONObject> {
        val array = JSONArray(json)
        return (0 until array.length()).map { array.getJSONObject(it) }
    }
}

class ChatRepository(
    private val dao: ChatDao,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    fun conversations(): Flow<List<ChatConversation>> = dao.observeAll()

    suspend fun latest(): ChatSnapshot? = dao.latest()?.toSnapshot()

    suspend fun load(id: Long): ChatSnapshot? = dao.get(id)?.toSnapshot()

    suspend fun save(id: Long?, items: List<ChatItem>, history: List<JSONObject>): Long {
        val kept = items.filter { it.role != "step" }
        val existing = id?.let { dao.get(it) }
        val entity = ChatConversation(
            id = existing?.id ?: 0,
            title = existing?.title ?: ChatCodec.titleFor(kept),
            updatedAt = clock(),
            itemsJson = ChatCodec.encodeItems(kept),
            historyJson = ChatCodec.encodeHistory(history)
        )
        val rowId = dao.upsert(entity)
        return existing?.id ?: rowId
    }

    suspend fun delete(id: Long) = dao.delete(id)

    private fun ChatConversation.toSnapshot() =
        ChatSnapshot(id, title, ChatCodec.decodeItems(itemsJson), ChatCodec.decodeHistory(historyJson))
}
