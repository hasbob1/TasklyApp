package com.noor.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

@Entity(tableName = "adhkar_progress", primaryKeys = ["date", "dhikrId"])
data class AdhkarProgress(val date: String, val dhikrId: String, val count: Int)

@Dao
interface AdhkarDao {
    @Query("SELECT * FROM adhkar_progress WHERE date = :date")
    fun observe(date: String): Flow<List<AdhkarProgress>>

    @Query("SELECT * FROM adhkar_progress WHERE date = :date AND dhikrId = :dhikrId")
    suspend fun get(date: String, dhikrId: String): AdhkarProgress?

    @Upsert
    suspend fun upsert(progress: AdhkarProgress)

    @Query("DELETE FROM adhkar_progress WHERE date = :date AND dhikrId LIKE :prefix || '%'")
    suspend fun reset(date: String, prefix: String)
}

@Database(entities = [AdhkarProgress::class, ChatConversation::class], version = 2, exportSchema = false)
abstract class NoorDatabase : RoomDatabase() {
    abstract fun adhkarDao(): AdhkarDao
    abstract fun chatDao(): ChatDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `chat_conversation` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `itemsJson` TEXT NOT NULL, `historyJson` TEXT NOT NULL)"
        )
    }
}

class AdhkarRepository(private val dao: AdhkarDao) {

    fun progress(date: LocalDate): Flow<Map<String, Int>> =
        dao.observe(date.toString()).map { rows -> rows.associate { it.dhikrId to it.count } }

    suspend fun snapshot(date: LocalDate): Map<String, Int> = progress(date).first()

    suspend fun increment(date: LocalDate, dhikr: Dhikr, by: Int = 1): Int {
        val current = dao.get(date.toString(), dhikr.id)?.count ?: 0
        val next = (current + by).coerceIn(0, dhikr.target)
        dao.upsert(AdhkarProgress(date.toString(), dhikr.id, next))
        return next
    }

    suspend fun reset(date: LocalDate, category: AdhkarCategory) =
        dao.reset(date.toString(), category.key + "_")
}

data class AppSettings(
    val reminders: Boolean = false,
    val leadMinutes: Int = 10
)

private val Context.dataStore by preferencesDataStore(name = "noor_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val reminders = booleanPreferencesKey("reminders")
        val leadMinutes = intPreferencesKey("lead_minutes")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = flow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(current())
        context.dataStore.edit {
            it[Keys.reminders] = updated.reminders
            it[Keys.leadMinutes] = updated.leadMinutes
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            reminders = this[Keys.reminders] ?: defaults.reminders,
            leadMinutes = this[Keys.leadMinutes] ?: defaults.leadMinutes
        )
    }
}
