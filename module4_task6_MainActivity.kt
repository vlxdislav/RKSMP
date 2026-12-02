package com.example.module4_task6

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                TimerScreen()
            }
        }
    }
}

@Composable
fun TimerScreen() {

    val context = LocalContext.current

    val remainingSeconds by
    TimerService.remainingSeconds.collectAsState()

    val isRunning by
    TimerService.isRunning.collectAsState()

    val isCompleted by
    TimerService.isCompleted.collectAsState()

    var input by remember {
        mutableStateOf("30")
    }

    var error by remember {
        mutableStateOf<String?>(null)
    }

    fun startTimer(seconds: Int) {

        val intent = Intent(
            context,
            TimerService::class.java
        ).apply {
            putExtra(
                TimerService.EXTRA_SECONDS,
                seconds
            )
        }

        context.startService(intent)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {

                input.toIntOrNull()?.let {
                    if (it > 0) startTimer(it)
                }

            } else {

                error = "Необходимо разрешить уведомления"
            }
        }

    val formattedTime = String.format(
        Locale.US,
        "%02d:%02d",
        remainingSeconds / 60,
        remainingSeconds % 60
    )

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
                text = "Одноразовый таймер",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(32.dp))

            Text(
                text = "Осталось времени",
                fontSize = 18.sp,
                color = MaterialTheme
                    .colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = formattedTime,
                fontSize = 76.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(16.dp))

            // Индикатор состояния

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(
                            color = when {
                                isRunning ->
                                    Color(0xFF2E7D32)

                                isCompleted ->
                                    Color(0xFF1976D2)

                                else -> Color.Gray
                            },
                            shape = CircleShape
                        )
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = when {
                        isRunning -> "Таймер запущен"
                        isCompleted -> "Таймер завершён!"
                        else -> "Таймер не запущен"
                    },
                    fontSize = 16.sp
                )
            }

            Spacer(Modifier.height(32.dp))

            // Поле ввода времени

            OutlinedTextField(
                value = input,

                onValueChange = { value ->

                    input = value.filter {
                        it.isDigit()
                    }

                    error = null
                },

                label = {
                    Text("Количество секунд")
                },

                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),

                singleLine = true,

                enabled = !isRunning,

                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            // Кнопка запуска

            Button(
                onClick = {

                    val seconds = input.toIntOrNull()

                    if (seconds == null || seconds <= 0) {

                        error = "Введите положительное число"

                    } else {

                        error = null

                        if (
                            Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {

                            permissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )

                        } else {

                            startTimer(seconds)
                        }
                    }
                },

                enabled = !isRunning,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {

                Text("Запустить таймер")
            }

            Spacer(Modifier.height(12.dp))

            // Кнопка отмены

            OutlinedButton(
                onClick = {

                    context.stopService(
                        Intent(
                            context,
                            TimerService::class.java
                        )
                    )
                },

                enabled = isRunning,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {

                Text("Отменить")
            }

            error?.let {

                Spacer(Modifier.height(12.dp))

                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
