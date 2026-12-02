package com.example.module4_task11

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private var enabled by mutableStateOf(false)
    private var exactAllowed by mutableStateOf(false)
    override fun onResume() {
        super.onResume()
        enabled = Reminder.enabled(this)
        exactAllowed = Reminder.canSchedule(this)
        if (enabled && exactAllowed) Reminder.schedule(this)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var message by remember { mutableStateOf("") }
                fun enableReminder() {
                    if (!Reminder.canSchedule(this)) {
                        message = "Разрешите точные будильники и снова нажмите «Включить»."
                        if (Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
                    } else {
                        enabled = Reminder.enable(this)
                        message = if (enabled) "" else "Не удалось установить напоминание"
                    }
                }
                val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
                    if (allowed) enableReminder() else message = "Разрешите уведомления в настройках приложения"
                }
                val next = Reminder.nextTime()
                val day = if (next.get(Calendar.DAY_OF_YEAR) == Calendar.getInstance().get(Calendar.DAY_OF_YEAR)) "сегодня" else "завтра"
                Scaffold { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text("Напоминание о таблетке", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(24.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp).background(if (enabled && exactAllowed) Color(0xFF2E7D32) else Color.Gray, CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(if (enabled && exactAllowed) "Включено" else "Выключено")
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(if (enabled && exactAllowed) "Следующее напоминание: $day в 20:00" else "Напоминание не установлено", textAlign = TextAlign.Center)
                        Spacer(Modifier.height(24.dp))
                        Button(modifier = Modifier.fillMaxWidth().height(56.dp), onClick = {
                            if (enabled && exactAllowed) {
                                Reminder.disable(this@MainActivity); enabled = false; message = ""
                            } else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else enableReminder()
                        }) { Text(if (enabled && exactAllowed) "Выключить напоминание" else "Включить напоминание") }
                        if (message.isNotEmpty()) Text(message, modifier = Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
