package com.projetonirvana.meuremedio

import android.app.Application
import android.content.Context
import com.projetonirvana.meuremedio.alarm.AlarmScheduler
import com.projetonirvana.meuremedio.alarm.Notifications
import com.projetonirvana.meuremedio.data.MedRepository
import com.projetonirvana.meuremedio.data.SettingsRepository
import com.projetonirvana.meuremedio.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Dependências do app, criadas uma vez (injeção manual, sem framework). */
class AppContainer(context: Context) {
    val database = AppDatabase.build(context)
    val settings = SettingsRepository(context)
    val scheduler = AlarmScheduler(context)
    val notifications = Notifications(context)
    val repository = MedRepository(database, scheduler, notifications, settings)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

class MeuRemedioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifications.createChannels()
        container.appScope.launch { container.repository.rescheduleAll() }
    }
}
