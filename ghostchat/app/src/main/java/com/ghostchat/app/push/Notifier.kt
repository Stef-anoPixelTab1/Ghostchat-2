package com.ghostchat.app.push

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ghostchat.app.MainActivity
import com.ghostchat.app.R

object Notifier {
    const val CH_MSG = "messages"
    const val CH_CALL = "calls"
    const val CH_ONGOING = "ongoing"

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_MSG, ctx.getString(R.string.ch_messages), NotificationManager.IMPORTANCE_HIGH))
        val ring = NotificationChannel(CH_CALL, ctx.getString(R.string.ch_calls), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600)
        }
        nm.createNotificationChannel(ring)
        nm.createNotificationChannel(NotificationChannel(CH_ONGOING, ctx.getString(R.string.ch_ongoing), NotificationManager.IMPORTANCE_LOW))
    }

    /** true se l'app è aperta davanti: in quel caso ci pensa già la schermata, niente notifica. */
    fun inForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun canNotify(ctx: Context) =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(ctx: Context, code: Int, extra: Intent.() -> Unit): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            extra()
        }
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    @SuppressLint("MissingPermission")
    fun showMessage(ctx: Context, convId: String, title: String, text: String) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CH_MSG)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(openApp(ctx, convId.hashCode()) { putExtra("conv", convId) })
            .build()
        NotificationManagerCompat.from(ctx).notify(convId.hashCode(), n)
    }

    @SuppressLint("MissingPermission")
    fun showCall(ctx: Context, caller: String, video: Boolean) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CH_CALL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(caller)
            .setContentText(ctx.getString(if (video) R.string.incoming_video else R.string.incoming_call))
            .setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setTimeoutAfter(45_000)
            .setContentIntent(openApp(ctx, 4242) { putExtra("call", true) })
            .build()
        NotificationManagerCompat.from(ctx).notify(4242, n)
    }

    fun cancelCall(ctx: Context) { NotificationManagerCompat.from(ctx).cancel(4242) }
}
