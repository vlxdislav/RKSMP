package com.example.module4_task7

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

// Модель данных генератора

data class GeneratorState(
    val number: Int? = null,
    val count: Int = 0
)

class RandomNumberService : Service() {

    private val binder = LocalBinder()

    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main
    )

    private var generatorJob: Job? = null

    private val _state = MutableStateFlow(
        GeneratorState()
    )

    val state = _state.asStateFlow()

    // Binder для подключения к сервису

    inner class LocalBinder : Binder() {

        fun getService(): RandomNumberService {
            return this@RandomNumberService
        }
    }

    override fun onCreate() {

        super.onCreate()

        startGenerator()
    }

    // Подключение клиента

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    // Генерация случайных чисел

    private fun startGenerator() {

        generatorJob?.cancel()

        generatorJob = serviceScope.launch {

            while (isActive) {

                delay(1000)

                _state.value = GeneratorState(
                    number = Random.nextInt(0, 101),
                    count = _state.value.count + 1
                )
            }
        }
    }

    // Освобождение ресурсов

    override fun onDestroy() {

        generatorJob?.cancel()
        serviceScope.cancel()

        super.onDestroy()
    }
}
