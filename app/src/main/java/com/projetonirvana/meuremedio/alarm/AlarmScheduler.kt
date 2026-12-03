package com.projetonirvana.meuremedio.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/** Agenda os avisos de cada dose no AlarmManager. Cada dose tem até 3 etapas (0 = horário, 1 e 2 = reavisos). */
class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun schedule(doseId: Long, stage: Int, atMillis: Long) {
        val pi = pendingIntent(doseId, stage, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    fun cancel(doseId: Long) {
        for (stage in 0..2) {
            pendingIntent(doseId, stage, PendingIntent.FLAG_NO_CREATE)?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
    }

    private fun pendingIntent(doseId: Long, stage: Int, flags: Int): PendingIntent? {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            .setData(Uri.parse("meuremedio://dose/$doseId/$stage"))
            .putExtra(AlarmReceiver.EXTRA_DOSE_ID, doseId)
            .putExtra(AlarmReceiver.EXTRA_STAGE, stage)
        return PendingIntent.getBroadcast(context, (doseId * 3 + stage).toInt(), intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }
}
