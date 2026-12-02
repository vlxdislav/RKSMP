package com.example.module4_task9

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

// Общие параметры

object WeatherKeys {

    const val WORK_NAME = "weather_report"

    const val CITY = "city"
    const val TEMPERATURE = "temperature"
    const val DELAY = "delay"
    const val AVERAGE = "average"

    const val MOSCOW = "moscow"
    const val LONDON = "london"
    const val NEW_YORK = "new_york"
    const val REPORT = "report"
}

// Управление уведомлениями

object WeatherNotifications {

    private const val CHANNEL_ID = "weather_channel"

    const val PROGRESS_ID = 100
    const val RESULT_ID = 101

    private val mutex = Mutex()

    private val completedCities =
        linkedSetOf<String>()

    private val cities = listOf(
        "Москва",
        "Лондон",
        "Нью-Йорк"
    )

    fun createChannel(context: Context) {

        if (Build.VERSION.SDK_INT >= 26) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Прогноз погоды",
                NotificationManager.IMPORTANCE_LOW
            )

            context.getSystemService(
                NotificationManager::class.java
            ).createNotificationChannel(channel)
        }
    }

    private fun createNotification(
        context: Context,
        title: String,
        message: String,
        progress: Int,
        ongoing: Boolean
    ): Notification {

        val intent = Intent(
            context,
            MainActivity::class.java
        )

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(
            context,
            CHANNEL_ID
        )
            .setSmallIcon(
                android.R.drawable.ic_menu_compass
            )
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(message)
            )
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setProgress(
                if (ongoing) 3 else 0,
                if (ongoing) progress else 0,
                false
            )
            .setForegroundServiceBehavior(
                NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
            )
            .build()
    }

    private fun notify(
        context: Context,
        id: Int,
        notification: Notification
    ) {

        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        context.getSystemService(
            NotificationManager::class.java
        ).notify(id, notification)
    }

    fun reset(context: Context) {

        completedCities.clear()

        createChannel(context)

        context.getSystemService(
            NotificationManager::class.java
        ).cancel(RESULT_ID)

        notify(
            context,
            PROGRESS_ID,
            createNotification(
                context,
                "Прогноз погоды",
                "Загружаем погоду для 3 городов...",
                0,
                true
            )
        )
    }

    fun foregroundInfo(
        context: Context,
        id: Int,
        message: String
    ): ForegroundInfo {

        createChannel(context)

        val notification = createNotification(
            context,
            "Прогноз погоды",
            message,
            0,
            true
        )

        return if (Build.VERSION.SDK_INT >= 29) {

            ForegroundInfo(
                id,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )

        } else {

            ForegroundInfo(id, notification)
        }
    }

    suspend fun cityCompleted(
        context: Context,
        city: String
    ) = mutex.withLock {

        completedCities.add(city)

        val remaining = cities.filter {
            it !in completedCities
        }

        val message = if (remaining.isEmpty()) {

            "Все данные получены, формируем отчёт..."

        } else {

            "Готово: ${completedCities.joinToString(", ")}. " +
                    "В процессе: ${remaining.joinToString(", ")}"
        }

        notify(
            context,
            PROGRESS_ID,
            createNotification(
                context,
                "Прогноз погоды",
                message,
                completedCities.size,
                true
            )
        )
    }

    fun showResult(
        context: Context,
        average: Double
    ) {

        val formatted = String.format(
            Locale.US,
            "%+.0f°C",
            average
        )

        context.getSystemService(
            NotificationManager::class.java
        ).cancel(PROGRESS_ID)

        notify(
            context,
            RESULT_ID,
            createNotification(
                context,
                "Отчёт готов!",
                "Средняя температура $formatted",
                3,
                false
            )
        )
    }

    fun showError(context: Context) {

        context.getSystemService(
            NotificationManager::class.java
        ).cancel(PROGRESS_ID)

        notify(
            context,
            RESULT_ID,
            createNotification(
                context,
                "Ошибка",
                "Не удалось сформировать прогноз",
                0,
                false
            )
        )
    }
}

// Worker загрузки погоды для одного города

class CityWeatherWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {

        return try {

            val city = inputData.getString(
                WeatherKeys.CITY
            ) ?: error("Город не указан")

            val temperature = inputData.getInt(
                WeatherKeys.TEMPERATURE,
                0
            )

            val delayMs = inputData.getLong(
                WeatherKeys.DELAY,
                3000L
            )

            val outputKey = when (city) {

                "Москва" -> WeatherKeys.MOSCOW
                "Лондон" -> WeatherKeys.LONDON
                "Нью-Йорк" -> WeatherKeys.NEW_YORK

                else -> error("Неизвестный город")
            }

            val notificationId = when (city) {

                "Москва" -> 201
                "Лондон" -> 202
                else -> 203
            }

            // Выполнение Worker в foreground-режиме

            setForeground(
                WeatherNotifications.foregroundInfo(
                    applicationContext,
                    notificationId,
                    "Загружаем погоду: $city"
                )
            )

            // Имитация сетевого запроса

            delay(delayMs)

            WeatherNotifications.cityCompleted(
                applicationContext,
                city
            )

            Result.success(
                workDataOf(
                    outputKey to temperature
                )
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            WeatherNotifications.showError(
                applicationContext
            )

            Result.failure()
        }
    }
}

// Worker формирования итогового отчёта

class ReportWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {

        return try {

            setForeground(
                WeatherNotifications.foregroundInfo(
                    applicationContext,
                    204,
                    "Формируем итоговый отчёт..."
                )
            )

            delay(2000)

            val moscow = inputData.getInt(
                WeatherKeys.MOSCOW,
                0
            )

            val london = inputData.getInt(
                WeatherKeys.LONDON,
                0
            )

            val newYork = inputData.getInt(
                WeatherKeys.NEW_YORK,
                0
            )

            val average = listOf(
                moscow,
                london,
                newYork
            ).average()

            WeatherNotifications.showResult(
                applicationContext,
                average
            )

            Result.success(
                workDataOf(
                    WeatherKeys.MOSCOW to moscow,
                    WeatherKeys.LONDON to london,
                    WeatherKeys.NEW_YORK to newYork,
                    WeatherKeys.AVERAGE to average
                )
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            WeatherNotifications.showError(
                applicationContext
            )

            Result.failure()
        }
    }
}
