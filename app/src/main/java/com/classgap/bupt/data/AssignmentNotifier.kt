package com.classgap.bupt.data

import android.Manifest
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
import com.classgap.bupt.MainActivity
import com.classgap.bupt.R

/** 「作业未完成提醒」系统通知：只在有未完成作业且设置开关打开时触发。 */
object AssignmentNotifier {
    const val CHANNEL_ID = "assignment_reminders"
    private const val NOTIFICATION_ID = 4201

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "作业未完成提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "北邮教学云存在未提交或被驳回的作业时提醒"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyPending(context: Context, todos: List<CloudAssignment>) {
        if (todos.isEmpty() || !hasPermission(context)) return
        ensureChannel(context)
        val nearest = todos.first()
        val title = "还有 ${todos.size} 项作业未完成"
        val summary = "${nearest.courseName} · ${nearest.title}（${nearest.deadlineLabel} 截止）"
        val lines = todos.take(4).joinToString("\n") {
            "· ${it.courseName}｜${it.title}｜${it.deadlineLabel} 截止"
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CLOUD, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            4201,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_assignment)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.ifBlank { summary }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    const val EXTRA_OPEN_CLOUD = "open_cloud_assignments"
}