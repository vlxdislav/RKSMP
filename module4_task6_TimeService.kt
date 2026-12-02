package com.example.module4_task6

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TimerService : Service() {

    companion object {

        private const val CHANNEL_ID = "timer_channel"
        private const val NOTIFICATION_ID = 101

        const val EXTRA_SECONDS = "seconds"

        private val _remainingSeconds = MutableStateFlow(0)
        val remainingSeconds = _remainingSeconds.asStateFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()

        private val _isCompleted = MutableStateFlow(false)
        val isCompleted = _isCompleted.asStateFlow()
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

        val seconds = intent?.getIntExtra(
            EXTRA_SECONDS, 0
        ) ?: 0

        if (seconds <= 0) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        // Отмена предыдущего таймера
        timerJob?.cancel()

        _remainingSeconds.value = seconds
        _isRunning.value = true
        _isCompleted.value = false

        val endTime = SystemClock.elapsedRealtime() +
                seconds * 1000L

        timerJob = serviceScope.launch {

            while (isActive) {

                val remaining = (
                        endTime - SystemClock.elapsedRealtime()
                        ).coerceAtLeast(0L)

                _remainingSeconds.value =
                    ((remaining + 999) / 1000).toInt()

                if (remaining == 0L) {
                    break
                }

                delay(minOf(1000L, remaining))
            }

            ensureActive()

            _isRunning.value = false
            _isCompleted.value = true

            // Отправка уведомления
            showNotification()

            // Автоматическая остановка сервиса
            stopSelf(startId)
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Завершение таймера",
                NotificationManager.IMPORTANCE_HIGH
            )

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }

    private fun showNotification() {

        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(
            this,
            MainActivity::class.java
        )

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            this,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Таймер завершён!")
            .setContentText("Время вышло")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(
            NotificationManager::class.java
        )

        manager.notify(
            NOTIFICATION_ID,
            notification
        )
    }

    override fun onDestroy() {

        timerJob?.cancel()
        serviceScope.cancel()

        _isRunning.value = false
        _remainingSeconds.value = 0

        super.onDestroy()
    }
}
