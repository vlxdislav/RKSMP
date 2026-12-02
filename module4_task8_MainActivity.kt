package com.example.module4_task8

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.*
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                PhotoProcessingScreen()
            }
        }
    }
}

// Копирование выбранной фотографии

suspend fun savePhoto(
    context: Context,
    uri: Uri
): String = withContext(Dispatchers.IO) {

    val directory = File(
        context.filesDir,
        "photos/${UUID.randomUUID()}"
    ).apply {
        mkdirs()
    }

    val file = File(directory, "original.jpg")

    val input = context.contentResolver
        .openInputStream(uri)
        ?: error("Не удалось открыть фото")

    input.use { stream ->

        file.outputStream().use { output ->
            stream.copyTo(output)
        }
    }

    file.absolutePath
}

// Загрузка уменьшенного изображения для UI

suspend fun loadPreview(path: String): Bitmap? =
    withContext(Dispatchers.IO) {

        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        BitmapFactory.decodeFile(path, bounds)

        var sampleSize = 1

        while (
            bounds.outWidth / sampleSize > 1000 ||
            bounds.outHeight / sampleSize > 1000
        ) {
            sampleSize *= 2
        }

        BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
        )
    }

// Создание последовательной цепочки

fun startProcessing(
    workManager: WorkManager,
    path: String
) {

    val compress = OneTimeWorkRequestBuilder<
            CompressWorker
            >()
        .setInputData(
            workDataOf(PhotoKeys.PATH to path)
        )
        .addTag(PhotoKeys.COMPRESS)
        .build()

    val watermark = OneTimeWorkRequestBuilder<
            WatermarkWorker
            >()
        .addTag(PhotoKeys.WATERMARK)
        .build()

    val upload = OneTimeWorkRequestBuilder<
            UploadWorker
            >()
        .addTag(PhotoKeys.UPLOAD)
        .build()

    workManager
        .beginUniqueWork(
            PhotoKeys.WORK_NAME,
            ExistingWorkPolicy.KEEP,
            compress
        )
        .then(watermark)
        .then(upload)
        .enqueue()
}

// Основной экран приложения

@Composable
fun PhotoProcessingScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val workManager = remember {
        WorkManager.getInstance(context)
    }

    var selectedPath by remember {
        mutableStateOf<String?>(null)
    }

    var preview by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var preparing by remember {
        mutableStateOf(false)
    }

    var starting by remember {
        mutableStateOf(false)
    }

    var localError by remember {
        mutableStateOf<String?>(null)
    }

    val workInfos by remember(workManager) {

        workManager.getWorkInfosForUniqueWorkFlow(
            PhotoKeys.WORK_NAME
        )

    }.collectAsState(initial = emptyList())

    val compress = workInfos.firstOrNull {
        PhotoKeys.COMPRESS in it.tags
    }

    val watermark = workInfos.firstOrNull {
        PhotoKeys.WATERMARK in it.tags
    }

    val upload = workInfos.firstOrNull {
        PhotoKeys.UPLOAD in it.tags
    }

    val failed = workInfos.firstOrNull {
        it.state == WorkInfo.State.FAILED
    }

    val hasActiveWork = workInfos.any {
        !it.state.isFinished
    }

    LaunchedEffect(workInfos) {
        if (hasActiveWork || workInfos.isNotEmpty()) {
            starting = false
        }
    }

    val isWorking = hasActiveWork || starting

    val isSuccess =
        upload?.state == WorkInfo.State.SUCCEEDED

    val activeWorker = workInfos.firstOrNull {
        it.state == WorkInfo.State.RUNNING
    }

    val progress = activeWorker?.progress
        ?.getInt(PhotoKeys.PROGRESS, 0)
        ?: if (isSuccess) 100 else 0

    val resultPath = if (isSuccess) {

        upload?.outputData
            ?.getString(PhotoKeys.PATH)

    } else null

    val status = when {

        preparing ->
            "Подготовка фотографии..."

        localError != null ->
            "Ошибка"

        failed != null ->
            "Ошибка обработки фотографии"

        isSuccess ->
            "Готово! Фото загружено"

        activeWorker?.id == compress?.id &&
                activeWorker != null ->
            "Сжимаем фото..."

        activeWorker?.id == watermark?.id &&
                activeWorker != null ->
            "Добавляем водяной знак..."

        activeWorker?.id == upload?.id &&
                activeWorker != null ->
            "Загружаем..."

        isWorking ->
            "Ожидание запуска..."

        selectedPath != null ->
            "Фото выбрано"

        else ->
            "Выберите фотографию"
    }

    // Отображение итогового изображения

    LaunchedEffect(resultPath) {

        resultPath?.let {
            preview = loadPreview(it)
        }
    }

    // Выбор фотографии

    val photoPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->

            if (uri != null) {

                scope.launch {

                    preparing = true
                    localError = null

                    try {

                        selectedPath = savePhoto(
                            context, uri
                        )

                        preview = loadPreview(
                            selectedPath!!
                        )

                    } catch (e: CancellationException) {

                        throw e

                    } catch (e: Exception) {

                        localError = e.message

                    } finally {

                        preparing = false
                    }
                }
            }
        }

    Scaffold { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            Text(
                text = "Обработка фото",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(24.dp))

            // Предпросмотр фотографии

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {

                    val image = preview

                    if (image != null) {

                        Image(
                            bitmap = image.asImageBitmap(),
                            contentDescription = "Фото",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )

                    } else {

                        Text("Фотография не выбрана")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedButton(
                onClick = {
                    photoPicker.launch("image/*")
                },
                enabled = !isWorking && !preparing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Выбрать фото")
            }

            Spacer(Modifier.height(24.dp))

            // Текущий статус

            Text(
                text = status,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = if (failed != null ||
                    localError != null
                ) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )

            Spacer(Modifier.height(16.dp))

            // Прогресс обработки

            if (isWorking || isSuccess) {

                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "$progress%",
                    fontSize = 18.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            // Состояния отдельных этапов

            StageRow("1. Сжатие фото", compress)
            StageRow("2. Водяной знак", watermark)
            StageRow("3. Загрузка в облако", upload)

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {

                    selectedPath?.let { path ->

                        localError = null
                        starting = true

                        startProcessing(
                            workManager,
                            path
                        )
                    }
                },

                enabled = selectedPath != null &&
                        !isWorking && !preparing,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {

                Text("Начать обработку и загрузку")
            }

            // Вывод результата

            resultPath?.let { path ->

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Файл: ${File(path).name}",
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Путь: $path",
                    fontSize = 12.sp
                )
            }

            // Вывод ошибок

            val error = localError ?:
            failed?.outputData
                ?.getString(PhotoKeys.ERROR)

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

// Состояние отдельного этапа обработки

@Composable
fun StageRow(
    title: String,
    info: WorkInfo?
) {

    val status = when (info?.state) {

        WorkInfo.State.SUCCEEDED -> "Готово"

        WorkInfo.State.RUNNING -> "В процессе"

        WorkInfo.State.FAILED -> "Ошибка"

        WorkInfo.State.CANCELLED -> "Отменено"

        WorkInfo.State.BLOCKED -> "Ожидание"

        WorkInfo.State.ENQUEUED -> "В очереди"

        null -> "—"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),

        horizontalArrangement =
            Arrangement.SpaceBetween
    ) {

        Text(title, fontSize = 14.sp)

        Text(
            text = status,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
