package com.example.module4_task5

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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

    val seconds by TimerService.seconds.collectAsState()

    val isRunning by TimerService.isRunning.collectAsState()

    var permissionDenied by remember {
        mutableStateOf(false)
    }

    val serviceIntent = Intent(
        context,
        TimerService::class.java
    )

    fun startTimer() {
        ContextCompat.startForegroundService(
            context,
            serviceIntent
        )
    }

    // Запрос разрешения на уведомления

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            permissionDenied = !granted
            startTimer()
        }

    val formattedTime = String.format(
        Locale.US,
        "%02d:%02d",
        seconds / 60,
        seconds % 60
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
                text = "Счётчик времени",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(32.dp))

            Text(
                text = "Прошло секунд",
                fontSize = 18.sp,
                color = MaterialTheme
                    .colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = formattedTime,
                fontSize = 76.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "$seconds сек.",
                fontSize = 20.sp
            )

            Spacer(Modifier.height(24.dp))

            // Индикатор состояния сервиса

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(
                            color = if (isRunning)
                                Color(0xFF2E7D32)
                            else
                                Color.Gray,

                            shape = CircleShape
                        )
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = if (isRunning)
                        "Сервис работает"
                    else
                        "Сервис остановлен",

                    fontSize = 16.sp
                )
            }

            Spacer(Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(16.dp)
            ) {

                Button(
                    onClick = {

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

                            permissionDenied = false
                            startTimer()
                        }
                    },

                    enabled = !isRunning,

                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text("Старт")
                }

                Button(
                    onClick = {
                        context.stopService(serviceIntent)
                    },

                    enabled = isRunning,

                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text("Стоп")
                }
            }

            if (permissionDenied) {

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Разрешите уведомления в настройках приложения",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 14.sp
                )
            }
        }
    }
}
