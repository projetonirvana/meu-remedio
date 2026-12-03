package com.projetonirvana.meuremedio.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.projetonirvana.meuremedio.MeuRemedioApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

/** Disparado pelo AlarmManager em cada etapa de aviso de uma dose. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val doseId = intent.getLongExtra(EXTRA_DOSE_ID, -1)
        val stage = intent.getIntExtra(EXTRA_STAGE, 0)
        val container = (context.applicationContext as MeuRemedioApp).container
        runAsync {
            val repo = container.repository
            val dose = repo.getDose(doseId)
            if (dose != null && dose.takenAt == null && System.currentTimeMillis() < dose.deadlineAt) {
                val med = repo.getMedication(dose.medicationId)
                val person = med?.let { repo.getPerson(it.personId) }
                if (med != null && person != null) container.notifications.showDose(dose, med, person, stage)
            }
            repo.rescheduleAll()
        }
    }

    companion object {
        const val ACTION_FIRE = "com.projetonirvana.meuremedio.FIRE_DOSE"
        const val EXTRA_DOSE_ID = "dose_id"
        const val EXTRA_STAGE = "stage"
    }
}

/** Ação "Dei a dose" direto na notificação. */
class DoseActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TAKE) return
        val doseId = intent.getLongExtra(EXTRA_DOSE_ID, -1)
        val repo = (context.applicationContext as MeuRemedioApp).container.repository
        runAsync { repo.markTaken(doseId) }
    }

    companion object {
        const val ACTION_TAKE = "com.projetonirvana.meuremedio.TAKE_DOSE"
        const val EXTRA_DOSE_ID = "dose_id"
    }
}

/** Reagenda os avisos quando o celular reinicia, o app é atualizado ou o relógio muda. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val repo = (context.applicationContext as MeuRemedioApp).container.repository
        runAsync { repo.rescheduleAll() }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
