package com.mycycle.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * 복약 알림(로컬 알림) — 외부 서버 없이 기기 안에서만 예약·표시한다.
 * - AlarmManager.setAndAllowWhileIdle 로 다음 알림 시각을 예약(정확한 알람 권한 불필요)
 * - 알림이 울리면 PillReminderReceiver 가 알림을 표시하고 다음 날 시각을 다시 예약
 * - 재부팅·앱 업데이트·시간대 변경 시 PillBootReceiver 가 다시 예약
 */
object PillReminderScheduler {
    const val CHANNEL_ID = "pill_reminder"
    const val CHANNEL_NAME = "복약 알림"
    const val CHANNEL_DESCRIPTION = "매일 약 먹을 시간에 보내는 복약 알림"
    const val NOTIFICATION_ID = 4101
    const val REQUEST_CODE = 4101
    const val CONTENT_REQUEST_CODE = 4102
    const val ACTION_PILL_REMINDER = "com.mycycle.app.action.PILL_REMINDER"
    const val EXTRA_OPEN_PILL = "com.mycycle.app.extra.OPEN_PILL"

    /** NotificationChannel(pill_reminder)를 만든다(이미 있으면 그대로). */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = CHANNEL_DESCRIPTION
            enableVibration(true)
            setShowBadge(true)
        }
        nm.createNotificationChannel(channel)
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PillReminderReceiver::class.java).setAction(ACTION_PILL_REMINDER)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** 설정이 켜져 있으면 다음 알림 시각을 예약하고, 꺼져 있으면 기존 예약을 취소한다. */
    fun schedule(context: Context, settings: PillSettings) {
        try {
            ensureChannel(context)
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = alarmPendingIntent(context)
            if (!settings.enabled) {
                am.cancel(pi)
                return
            }
            val triggerAt = PillCalculator.nextTriggerMillis(settings, System.currentTimeMillis())
            // 정확한 알람 권한(SCHEDULE_EXACT_ALARM) 없이도 도즈 상태에서 허용되는 알람
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: Throwable) {
            // 알람 예약 실패가 앱 화면을 막지 않게 한다.
        }
    }

    fun cancel(context: Context) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(alarmPendingIntent(context))
        } catch (_: Throwable) {
            // 무시
        }
    }

    /** 알림을 실제로 표시한다. Android 13+에서는 POST_NOTIFICATIONS 권한이 있어야 보인다. */
    fun showNotification(context: Context, settings: PillSettings) {
        try {
            ensureChannel(context)
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val title = PillCalculator.effectiveTitle(settings)
            val body = PillCalculator.effectiveBody(settings)
            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_PILL, true)
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                CONTENT_REQUEST_CODE,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_pill)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: Throwable) {
            // 권한 거부·SDK 오류가 앱을 멈추지 않게 한다.
        }
    }
}

/** 매일 알림 시각에 깨어나 알림을 표시하고 다음 날을 다시 예약한다. */
class PillReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val data = CycleStore(context).load()
        if (!data.pill.enabled) return
        PillReminderScheduler.showNotification(context, data.pill)
        PillReminderScheduler.schedule(context, data.pill)
    }
}

/** 재부팅·앱 업데이트·시간대 변경 뒤 복약 알림 예약을 복원한다. */
class PillBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val data = CycleStore(context).load()
            if (data.pill.enabled) PillReminderScheduler.schedule(context, data.pill)
        }
    }
}
