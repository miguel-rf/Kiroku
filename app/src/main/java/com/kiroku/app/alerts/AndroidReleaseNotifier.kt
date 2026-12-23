package com.kiroku.app.alerts

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kiroku.app.MainActivity
import com.kiroku.app.R
import com.kiroku.app.core.common.label
import com.kiroku.app.core.model.FollowedSeries

class AndroidReleaseNotifier(
    context: Context,
) : ReleaseNotifier {
    private val context = context.applicationContext
    private val manager = NotificationManagerCompat.from(this.context)

    override fun show(series: List<FollowedSeries>) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        createChannel()
        val only = series.singleOrNull()
        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentIntent(openApp(only?.id))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
        if (only != null) {
            builder.setContentTitle(only.title).setContentText(only.newReleasesText())
        } else {
            val lines = NotificationCompat.InboxStyle()
            series.forEach { lines.addLine(context.getString(R.string.alert_line, it.title, it.newReleasesText())) }
            builder
                .setContentTitle(context.resources.getQuantityString(R.plurals.alert_title, series.size, series.size))
                .setContentText(series.joinToString(context.getString(R.string.list_separator)) { it.title })
                .setStyle(lines)
        }
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    override fun clear() {
        manager.cancel(NOTIFICATION_ID)
    }

    private fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannelCompat
                .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.alert_channel_name))
                .setDescription(context.getString(R.string.alert_channel_description))
                .build(),
        )
    }

    private fun FollowedSeries.newReleasesText(): String {
        val count = newReleases.size
        val newest = newReleases.first().label.resolve(context)
        return if (count == 1) newest else context.resources.getQuantityString(R.plurals.alert_releases, count, count, newest)
    }

    private fun openApp(seriesId: Long?): PendingIntent {
        val intent =
            MainActivity
                .openFollowing(context, seriesId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val CHANNEL_ID = "new-chapters"
        const val NOTIFICATION_ID = 1
    }
}
