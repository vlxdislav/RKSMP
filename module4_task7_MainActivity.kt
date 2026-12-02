package com.example.module4_task7

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {

    private var numberService by mutableStateOf<
            RandomNumberService?
            >(null)

    private var isBound by mutableStateOf(false)

    // Соединение с сервисом

    private val connection = object : ServiceConnection {

        override fun onServiceConnected(
            name: ComponentName?,
            service: IBinder?
        ) {

            val binder =
                service as RandomNumberService.LocalBinder

            numberService = binder.getService()
        }

        override fun onServiceDisconnected(
            name: ComponentName?
        ) {

            numberService = null
        }
    }

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(savedInstanceState)

        setContent {

            MaterialTheme {

                GeneratorScreen(
                    service = numberService,
                    isBound = isBound,
                    onConnect = { connectService() },
                    onDisconnect = { disconnectService() }
                )
            }
        }
    }

    // Подключение к сервису

    private fun connectService() {

        if (isBound) return

        val intent = Intent(
            this,
            RandomNumberService::class.java
        )

        isBound = bindService(
            intent,
            connection,
            Context.BIND_AUTO_CREATE
        )
    }

    // Отключение от сервиса

    private fun disconnectService() {

        if (isBound) {

            unbindService(connection)

            isBound = false
            numberService = null
        }
    }

    override fun onDestroy() {

        disconnectService()

        super.onDestroy()
    }
}

// Экран генератора случайных чисел

@Composable
fun GeneratorScreen(
    service: RandomNumberService?,
    isBound: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {

    var generatorState by remember {
        mutableStateOf(GeneratorState())
    }

    val isConnected = service != null

    // Получение данных из сервиса

    LaunchedEffect(service) {

        if (service != null) {

            service.state.collect { state ->
                generatorState = state
            }

        } else {

            generatorState = GeneratorState()
        }
    }

    Scaffold { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally,

            verticalArrangement =
                Arrangement.Center
        ) {

            Text(
                text = "Генератор чисел",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(32.dp))

            Text(
                text = "Случайное число",
                fontSize = 18.sp,
                color = MaterialTheme
                    .colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

            // Текущее случайное число

            Text(
                text = if (isConnected)
                    generatorState.number?.toString() ?: "—"
                else
                    "—",

                fontSize = 96.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Диапазон: от 0 до 100",
                fontSize = 14.sp,
                color = MaterialTheme
                    .colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))

            // Индикатор подключения

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(
                            color = when {
                                isConnected ->
                                    Color(0xFF2E7D32)

                                isBound ->
                                    Color(0xFFD19A28)

                                else -> Color.Gray
                            },
                            shape = CircleShape
                        )
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = when {
                        isConnected -> "Подключено"
                        isBound -> "Подключение..."
                        else -> "Не подключено"
                    },

                    fontSize = 16.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Сгенерировано чисел: ${
                    if (isConnected)
                        generatorState.count
                    else
                        0
                }",

                fontSize = 16.sp
            )

            Spacer(Modifier.height(32.dp))

            // Кнопка подключения

            Button(
                onClick = onConnect,
                enabled = !isBound,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {

                Text("Подключиться")
            }

            Spacer(Modifier.height(12.dp))

            // Кнопка отключения

            OutlinedButton(
                onClick = onDisconnect,
                enabled = isBound,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {

                Text("Отключиться")
            }
        }
    }
}
