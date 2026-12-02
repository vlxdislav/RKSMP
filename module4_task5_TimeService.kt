package com.example.module4_task5

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TimerService : Service() {

    companion object {

        private const val CHANNEL_ID = "timer_channel"
        private const val NOTIFICATION_ID = 100

        const val ACTION_STOP = "STOP_TIMER"

        private val _seconds = MutableStateFlow(0L)
        val seconds = _seconds.asStateFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()
    }

    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main
    )

    private var timerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (timerJob?.isActive == true) {
            return START_NOT_STICKY
        }

        _seconds.value = 0L

        startForeground(
            NOTIFICATION_ID,
            createNotification(0L)
        )

        _isRunning.value = true

        val startTime = SystemClock.elapsedRealtime()

        timerJob = serviceScope.launch {

            while (isActive) {

                delay(1000)

                _seconds.value =
                    (SystemClock.elapsedRealtime() -
                            startTime) / 1000

                val manager = getSystemService(
                    NotificationManager::class.java
                )

                manager.notify(
                    NOTIFICATION_ID,
                    createNotification(_seconds.value)
                )
            }
        }

        return START_NOT_STICKY
    }

    // Создание канала уведомлений

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Счётчик времени",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description =
                "Уведомления о работе счётчика"

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }

    // Создание уведомления

    private fun createNotification(
        seconds: Long
    ): Notification {

        val openIntent = Intent(
            this,
            MainActivity::class.java
        )

        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(
            this,
            TimerService::class.java
        ).apply {
            action = ACTION_STOP
        }

        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(
            this,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Счётчик времени")
            .setContentText("Прошло $seconds секунд")
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(
                NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
            )
            .addAction(
                android.R.drawable.ic_media_pause,
                "Остановить",
                stopPendingIntent
            )
            .build()
    }

    override fun onDestroy() {

        timerJob?.cancel()
        serviceScope.cancel()

        _isRunning.value = false

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }
}
