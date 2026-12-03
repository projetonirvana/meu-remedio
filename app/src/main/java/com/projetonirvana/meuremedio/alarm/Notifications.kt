package com.projetonirvana.meuremedio.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.projetonirvana.meuremedio.R
import com.projetonirvana.meuremedio.data.db.DoseEntity
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import com.projetonirvana.meuremedio.data.db.PersonEntity
import com.projetonirvana.meuremedio.domain.doseText
import com.projetonirvana.meuremedio.ui.alarm.AlarmActivity
import com.projetonirvana.meuremedio.util.Fmt

class Notifications(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannels() {
        val nm = context.getSystemService(NotificationManager::class.java)
        val alarm = NotificationChannel(CHANNEL_ALARM, "Alarme das doses", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Toca o alarme no horário de cada dose"
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val reminder = NotificationChannel(CHANNEL_REMINDER, "Lembretes e reavisos", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisos de doses que ainda não foram confirmadas"
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(listOf(alarm, reminder))
    }

    fun canPostNotifications(): Boolean = manager.areNotificationsEnabled()

    fun canUseFullScreen(): Boolean =
        Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    /**
     * Etapa 0: aviso no horário (com alarme em tela cheia, se ativado no remédio).
     * Etapas 1 e 2: reavisos quando a dose ainda não foi confirmada.
     */
    fun showDose(dose: DoseEntity, med: MedicationEntity, person: PersonEntity, stage: Int) {
        if (!canPostNotifications()) return
        val time = Fmt.time(dose.scheduledAt)
        val (title, text) = when (stage) {
            0 -> "Hora do remédio de ${person.name}" to "${med.name} · ${med.doseText()}"
            1 -> "Lembrete: ${med.name} de ${person.name}" to "${med.doseText()} — previsto para $time"
            else -> "Dose de ${person.name} ainda não confirmada" to "${med.name} · ${med.doseText()} — previsto para $time"
        }
        val ringing = stage == 0 && med.alarmEnabled
        val openAlarm = PendingIntent.getActivity(
            context, dose.id.toInt(), AlarmActivity.intent(context, dose.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val take = PendingIntent.getBroadcast(
            context, dose.id.toInt(),
            Intent(context, DoseActionReceiver::class.java)
                .setAction(DoseActionReceiver.ACTION_TAKE)
                .putExtra(DoseActionReceiver.EXTRA_DOSE_ID, dose.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, if (ringing) CHANNEL_ALARM else CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(stageLabel(stage))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (ringing) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAlarm)
            .setAutoCancel(false)
            .setOngoing(ringing)
            .addAction(0, "Dei a dose", take)
            .addAction(0, "Abrir", openAlarm)
        if (ringing) builder.setFullScreenIntent(openAlarm, true)
        val notification = builder.build()
        if (ringing) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        try {
            manager.notify(dose.id.toInt(), notification)
        } catch (_: SecurityException) {
            // Permissão de notificação revogada: nada a fazer até o usuário liberar de novo.
        }
    }

    fun cancel(doseId: Long) = manager.cancel(doseId.toInt())

    private fun stageLabel(stage: Int) = when (stage) {
        0 -> "1º aviso"
        1 -> "2º aviso"
        else -> "Último aviso"
    }

    companion object {
        const val CHANNEL_ALARM = "dose_alarm"
        const val CHANNEL_REMINDER = "dose_reminder"
    }
}
