package com.eyeson.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.eyeson.android.MainActivity
import com.eyeson.android.R
import timber.log.Timber

class MeetingActiveService : Service() {

    override fun onBind(intent: Intent?): IBinder? {
        // Not a bound service
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_START -> {
                createNotificationChannel()
                val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                } else {
                    0
                }
                ServiceCompat.startForeground(
                    this,
                    1,
                    generateInCallNotification(this),
                    foregroundServiceType
                )

                START_STICKY
            }

            ACTION_STOP -> {
                shutdown()
                START_STICKY
            }

            else -> {
                START_NOT_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        shutdown()
    }


    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                IN_CALL_CHANNEL_ID,
                IN_CALL_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun generateInCallNotification(context: Context): Notification {
        // The launcher's intent, so that a tap brings the app back as it was, like its icon does.
        // Any other intent starts a second MainActivity whenever something else is on top of the
        // meeting, e.g. the file picker for an image source.
        val resumeIntent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pendingIntent =
            PendingIntent.getActivity(
                context, 0,
                resumeIntent,
                // Not one-shot: the notification stays for the whole meeting.
                PendingIntent.FLAG_IMMUTABLE
            )

        return NotificationCompat.Builder(context, IN_CALL_CHANNEL_ID)
            .setOngoing(true)
            .setSilent(true)
            .setContentText(context.getText(R.string.click_to_resume))
            .setContentTitle(context.getText(R.string.active_call))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setSmallIcon(R.drawable.video_call_24)
            .setContentIntent(pendingIntent)
            .setAutoCancel(false)
            .build()
    }

    private fun shutdown() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    companion object {
        const val IN_CALL_CHANNEL_ID = "17"
        const val IN_CALL_CHANNEL_NAME = "In call"

        private const val ACTION_START = "start"
        private const val ACTION_STOP = "stop"


        fun start(context: Context) {
            context.startService(
                Intent(context, MeetingActiveService::class.java).setAction(ACTION_START)
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, MeetingActiveService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}