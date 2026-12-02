package com.example.module4_task9

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
import androidx.work.*
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContent {

            MaterialTheme {
                WeatherScreen()
            }
        }
    }
}

// Создание Worker для отдельного города

fun createCityWork(
    city: String,
    temperature: Int,
    delayMs: Long,
    tag: String
): OneTimeWorkRequest {

    return OneTimeWorkRequestBuilder<
            CityWeatherWorker
            >()
        .setInputData(
            workDataOf(
                WeatherKeys.CITY to city,
                WeatherKeys.TEMPERATURE to temperature,
                WeatherKeys.DELAY to delayMs
            )
        )
        .addTag(tag)
        .build()
}

// Запуск параллельной цепочки

fun startWeatherReport(context: Context) {

    val workManager =
        WorkManager.getInstance(context)

    WeatherNotifications.reset(context)

    val moscowWork = createCityWork(
        city = "Москва",
        temperature = 8,
        delayMs = 3000L,
        tag = WeatherKeys.MOSCOW
    )

    val londonWork = createCityWork(
        city = "Лондон",
        temperature = 12,
        delayMs = 5000L,
        tag = WeatherKeys.LONDON
    )

    val newYorkWork = createCityWork(
        city = "Нью-Йорк",
        temperature = 16,
        delayMs = 8000L,
        tag = WeatherKeys.NEW_YORK
    )

    val reportWork =
        OneTimeWorkRequestBuilder<ReportWorker>()
            .addTag(WeatherKeys.REPORT)
            .build()

    workManager
        .beginUniqueWork(
            WeatherKeys.WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            listOf(
                moscowWork,
                londonWork,
                newYorkWork
            )
        )
        .then(reportWork)
        .enqueue()
}

// Основной экран

@Composable
fun WeatherScreen() {

    val context = LocalContext.current

    val workManager = remember {
        WorkManager.getInstance(context)
    }

    var permissionError by remember {
        mutableStateOf(false)
    }

    var starting by remember {
        mutableStateOf(false)
    }

    val workInfos by remember(workManager) {

        workManager.getWorkInfosForUniqueWorkFlow(
            WeatherKeys.WORK_NAME
        )

    }.collectAsState(initial = emptyList())

    val moscow = workInfos.firstOrNull {
        WeatherKeys.MOSCOW in it.tags
    }

    val london = workInfos.firstOrNull {
        WeatherKeys.LONDON in it.tags
    }

    val newYork = workInfos.firstOrNull {
        WeatherKeys.NEW_YORK in it.tags
    }

    val report = workInfos.firstOrNull {
        WeatherKeys.REPORT in it.tags
    }

    val cityWorks = listOf(
        moscow,
        london,
        newYork
    )

    val completed = cityWorks.count {
        it?.state == WorkInfo.State.SUCCEEDED
    }

    val hasActiveWork = workInfos.any {
        !it.state.isFinished
    }

    LaunchedEffect(workInfos) {

        if (workInfos.isNotEmpty()) {
            starting = false
        }
    }

    val isWorking = starting || hasActiveWork

    val isSuccess =
        report?.state == WorkInfo.State.SUCCEEDED

    val hasError = workInfos.any {
        it.state == WorkInfo.State.FAILED
    }

    val average = report?.outputData
        ?.getDouble(WeatherKeys.AVERAGE, 0.0)
        ?: 0.0

    val status = when {

        hasError -> "Ошибка загрузки"

        isSuccess -> "Отчёт готов!"

        completed == 3 && isWorking ->
            "Формируем итоговый отчёт..."

        isWorking ->
            "Загружаем погоду для 3 городов..."

        else ->
            "Нажмите кнопку для получения прогноза"
    }

    // Запрос разрешения на уведомления

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {

                permissionError = false
                starting = true

                startWeatherReport(context)

            } else {

                permissionError = true
            }
        }

    Scaffold { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            Text(
                text = "Прогноз погоды",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Параллельная загрузка данных",
                fontSize = 14.sp,
                color = MaterialTheme
                    .colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = status,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,

                color = when {
                    hasError ->
                        MaterialTheme.colorScheme.error

                    isSuccess ->
                        Color(0xFF2E7D32)

                    else ->
                        MaterialTheme.colorScheme.primary
                }
            )

            Spacer(Modifier.height(16.dp))

            // Общий прогресс загрузки

            if (isWorking || isSuccess) {

                LinearProgressIndicator(
                    progress = { completed / 3f },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Загружено: $completed из 3",
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(24.dp))

            // Карточки городов

            CityCard(
                city = "Москва",
                key = WeatherKeys.MOSCOW,
                info = moscow
            )

            Spacer(Modifier.height(12.dp))

            CityCard(
                city = "Лондон",
                key = WeatherKeys.LONDON,
                info = london
            )

            Spacer(Modifier.height(12.dp))

            CityCard(
                city = "Нью-Йорк",
                key = WeatherKeys.NEW_YORK,
                info = newYork
            )

            Spacer(Modifier.height(24.dp))

            // Итоговый отчёт

            if (isSuccess) {

                Card(
                    modifier = Modifier.fillMaxWidth(),

                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme
                            .colorScheme.primaryContainer
                    )
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),

                        horizontalAlignment =
                            Alignment.CenterHorizontally
                    ) {

                        Text(
                            text = "Средняя температура",
                            fontSize = 16.sp
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = String.format(
                                Locale.US,
                                "%+.0f°C",
                                average
                            ),

                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,

                            color = MaterialTheme
                                .colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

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

                        permissionError = false
                        starting = true

                        startWeatherReport(context)
                    }
                },

                enabled = !isWorking,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {

                Text("Собрать прогноз")
            }

            if (permissionError) {

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Разрешите отправку уведомлений",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

// Карточка отдельного города

@Composable
fun CityCard(
    city: String,
    key: String,
    info: WorkInfo?
) {

    val isReady =
        info?.state == WorkInfo.State.SUCCEEDED

    val isLoading =
        info?.state == WorkInfo.State.RUNNING

    val temperature = info?.outputData
        ?.getInt(key, 0) ?: 0

    val status = when (info?.state) {

        WorkInfo.State.RUNNING ->
            "Загрузка данных..."

        WorkInfo.State.SUCCEEDED ->
            "Данные получены"

        WorkInfo.State.FAILED ->
            "Ошибка"

        WorkInfo.State.CANCELLED ->
            "Отменено"

        WorkInfo.State.ENQUEUED ->
            "В очереди"

        WorkInfo.State.BLOCKED ->
            "Ожидание"

        null ->
            "Ожидание запуска"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme
                .colorScheme.surfaceVariant
        )
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = city,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = status,

                    fontSize = 13.sp,

                    color = if (isReady)
                        Color(0xFF2E7D32)
                    else
                        MaterialTheme
                            .colorScheme.onSurfaceVariant
                )
            }

            if (isLoading) {

                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 3.dp
                )

            } else if (isReady) {

                Text(
                    text = String.format(
                        Locale.US,
                        "%+d°C",
                        temperature
                    ),

                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,

                    color = MaterialTheme
                        .colorScheme.primary
                )

            } else {

                Text(
                    text = "—",
                    fontSize = 26.sp
                )
            }
        }
    }
}
