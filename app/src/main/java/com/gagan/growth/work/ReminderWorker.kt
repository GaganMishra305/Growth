package com.gagan.growth.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gagan.growth.MainActivity
import com.gagan.growth.R
import com.gagan.growth.data.db.GrowthDatabase
import com.gagan.growth.domain.stats.StreakCalculator
import java.time.LocalDate

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val db = Room.databaseBuilder(
            context,
            GrowthDatabase::class.java,
            GrowthDatabase.DATABASE_NAME
        ).build()

        val (todayCount, currentStreak) = try {
            val today = LocalDate.now().toEpochDay()
            val todayActions = db.actionEntryDao().getForDateSync(today).size
            val activeDays = db.actionEntryDao().getDistinctActiveDates().toSet()
            val streak = StreakCalculator.calculateFromEpochDays(activeDays, today).currentStreak
            todayActions to streak
        } finally {
            db.close()
        }

        if (todayCount > 0) {
            return Result.success()
        }

        val title = if (currentStreak > 0) {
            "Keep your $currentStreak-day streak going"
        } else {
            "Log something for today"
        }
        val body = "Nothing logged yet today. Even one small action counts."

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_quick_log", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_growth)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "growth_daily_reminder"
        const val NOTIFICATION_ID = 4101
        const val WORK_NAME = "growth_daily_reminder_work"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Daily reminder",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Optional nudge when nothing is logged yet today"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
