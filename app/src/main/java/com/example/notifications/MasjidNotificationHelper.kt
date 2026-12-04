package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AdminNotificationAlert
import com.example.model.AlertCategory
import com.example.model.AlertSeverity

object MasjidNotificationHelper {

    const val CHANNEL_BUDGET_THRESHOLDS = "masjid_budget_alerts"
    const val CHANNEL_PAYMENT_DUE = "masjid_payment_due"
    const val CHANNEL_ADMIN_NOTICES = "masjid_admin_notices"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannelsCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val budgetChannel = NotificationChannel(
            CHANNEL_BUDGET_THRESHOLDS,
            "Expense Threshold Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts Masjid administrators when monthly expenses approach or exceed configured thresholds."
            enableLights(true)
            lightColor = Color.rgb(179, 38, 30)
            enableVibration(true)
        }

        val paymentChannel = NotificationChannel(
            CHANNEL_PAYMENT_DUE,
            "Critical Payment Due Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Reminders when utility bills, staff salaries, or contractor payments are approaching due dates or overdue."
            enableLights(true)
            lightColor = Color.rgb(200, 162, 60)
            enableVibration(true)
        }

        val adminChannel = NotificationChannel(
            CHANNEL_ADMIN_NOTICES,
            "Governance, Inspection & Custom Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Committee approval queues, photo inspection deadlines, HQ circulars, and custom operational notices."
        }

        manager.createNotificationChannels(listOf(budgetChannel, paymentChannel, adminChannel))
    }

    @SuppressLint("MissingPermission")
    fun dispatchAlertNotification(context: Context, alert: AdminNotificationAlert): Boolean {
        if (!hasNotificationPermission(context)) return false
        return runCatching {
            ensureChannelsCreated(context)

            val channelId = when (alert.category) {
                AlertCategory.EXPENSE_THRESHOLD -> CHANNEL_BUDGET_THRESHOLDS
                AlertCategory.PAYMENT_DUE -> CHANNEL_PAYMENT_DUE
                AlertCategory.APPROVAL_REQUIRED,
                AlertCategory.INSPECTION_OVERDUE,
                AlertCategory.GOVERNANCE_NOTICE -> CHANNEL_ADMIN_NOTICES
            }

            val priority = when (alert.severity) {
                AlertSeverity.CRITICAL -> NotificationCompat.PRIORITY_HIGH
                AlertSeverity.WARNING -> NotificationCompat.PRIORITY_HIGH
                AlertSeverity.INFO -> NotificationCompat.PRIORITY_DEFAULT
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("target_route", alert.targetRoute.route)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                alert.ruleKey.hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notification_masjid)
                .setContentTitle("${alert.severity.label.uppercase()}: ${alert.title}")
                .setContentText(alert.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
                .setColor(0xFF0C3F2E.toInt())
                .setPriority(priority)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(
                (alert.ruleKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1001),
                notification
            )
            true
        }.getOrDefault(false)
    }

    fun dispatchAlertBatch(
        context: Context,
        alerts: List<AdminNotificationAlert>,
        maxCount: Int = 3
    ): Int {
        if (!hasNotificationPermission(context)) return 0
        var posted = 0
        alerts.filter { !it.isDismissed && !it.isRead }
            .sortedBy { it.severity.priorityOrder }
            .take(maxCount)
            .forEach { alert ->
                if (dispatchAlertNotification(context, alert)) {
                    posted++
                }
            }
        return posted
    }
}
