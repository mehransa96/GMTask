package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity

object AlarmNotificationHelper {

    const val CHANNEL_SMART_REMINDER = "taskyar_smart_reminders_channel"
    private const val NOTIFICATION_ID_SMART = 99901

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val smartChannel = NotificationChannel(
                CHANNEL_SMART_REMINDER,
                "یادآورهای هوشمند و روزانه",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "خلاصه وظایف مهم و یادآورهای هوشمند پیش‌زمینه و پس‌زمینه"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(smartChannel)

            val alarmChannel = NotificationChannel(
                AlarmReceiver.CHANNEL_ID,
                "یادآورهای فوری تسک‌یار",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان‌ها و آلارم‌های زمان‌بندی شده برای وظایف"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
            }
            notificationManager.createNotificationChannel(alarmChannel)
        }
    }

    fun showSmartDigestNotification(
        context: Context,
        title: String,
        message: String,
        pendingCount: Int
    ) {
        createChannels(context)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_SMART,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(context, CHANNEL_SMART_REMINDER)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("💡 $title")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setContentIntent(pendingIntent)
            .setNumber(pendingCount)
            .build()

        notificationManager.notify(NOTIFICATION_ID_SMART, notification)
    }
}
