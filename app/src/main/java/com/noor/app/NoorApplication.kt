package com.noor.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import com.noor.app.agent.Agent
import com.noor.app.agent.GeminiClient
import com.noor.app.agent.NoorTools
import com.noor.app.data.AdhkarRepository
import com.noor.app.data.AlQuranCloud
import com.noor.app.data.AladhanSource
import com.noor.app.data.AndroidLocationSource
import com.noor.app.data.FawazHadithSource
import com.noor.app.data.ChatRepository
import com.noor.app.data.HttpUrlClient
import com.noor.app.data.MIGRATION_1_2
import com.noor.app.data.NoorDatabase
import com.noor.app.data.PrayerRepository
import com.noor.app.data.SettingsStore
import com.noor.app.notify.ReminderManager
import com.noor.app.notify.ReminderScheduler
import kotlinx.coroutines.flow.MutableSharedFlow

class AppContainer(context: Context) {
    private val app = context.applicationContext
    private val http = HttpUrlClient()
    private val database = Room.databaseBuilder(app, NoorDatabase::class.java, "noor.db")
        .addMigrations(MIGRATION_1_2)
        .build()

    val uiActions = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val settings = SettingsStore(app)
    val adhkar = AdhkarRepository(database.adhkarDao())
    val chats = ChatRepository(database.chatDao())
    val prayers = PrayerRepository(AladhanSource(http), AndroidLocationSource(app))
    val reminderManager = ReminderManager(settings, prayers, ReminderScheduler(app))
    val llm = GeminiClient(http)
    val agent = Agent(
        llm = llm,
        tools = NoorTools(
            prayers = prayers,
            adhkar = adhkar,
            quran = AlQuranCloud(http),
            hadith = FawazHadithSource(http),
            reminders = reminderManager,
            navigate = { uiActions.tryEmit(it) }
        )
    )
}

class NoorApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        val channel = NotificationChannel(CHANNEL_ID, "مواقيت الصلاة", NotificationManager.IMPORTANCE_HIGH)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "prayer_reminders"
    }
}
