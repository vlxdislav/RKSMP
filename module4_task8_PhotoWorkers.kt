package com.example.module4_task8

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.*
import java.io.File

// Общие ключи передачи данных

object PhotoKeys {
    const val PATH = "photo_path"
    const val PROGRESS = "progress"
    const val ERROR = "error"

    const val COMPRESS = "compress"
    const val WATERMARK = "watermark"
    const val UPLOAD = "upload"

    const val WORK_NAME = "photo_processing"
}

// Имитация прогресса обработки

private suspend fun CoroutineWorker.simulateProgress() {
    for (progress in 0..100 step 10) {
        setProgress(
            workDataOf(PhotoKeys.PROGRESS to progress)
        )
        delay(250)
    }
}

// Worker 1 — сжатие фотографии

class CompressWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {

            try {

                val path = inputData.getString(PhotoKeys.PATH)
                    ?: error("Фотография не выбрана")

                simulateProgress()

                // Определение размера изображения

                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }

                BitmapFactory.decodeFile(path, bounds)

                var sampleSize = 1

                while (
                    bounds.outWidth / sampleSize > 1600 ||
                    bounds.outHeight / sampleSize > 1600
                ) {
                    sampleSize *= 2
                }

                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }

                val bitmap = BitmapFactory.decodeFile(
                    path, options
                ) ?: error("Не удалось открыть фото")

                val output = File(
                    File(path).parentFile,
                    "compressed.jpg"
                )

                try {
                    output.outputStream().use {
                        check(
                            bitmap.compress(
                                Bitmap.CompressFormat.JPEG,
                                60,
                                it
                            )
                        )
                    }
                } finally {
                    bitmap.recycle()
                }

                Result.success(
                    workDataOf(
                        PhotoKeys.PATH to output.absolutePath
                    )
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Result.failure(
                    workDataOf(
                        PhotoKeys.ERROR to e.message
                    )
                )
            }
        }
}

// Worker 2 — добавление водяного знака

class WatermarkWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {

            try {

                val path = inputData.getString(PhotoKeys.PATH)
                    ?: error("Файл не получен")

                simulateProgress()

                val options = BitmapFactory.Options().apply {
                    inMutable = true
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val bitmap = BitmapFactory.decodeFile(
                    path, options
                ) ?: error("Не удалось открыть изображение")

                val output = File(
                    File(path).parentFile,
                    "watermarked.jpg"
                )

                try {

                    val canvas = Canvas(bitmap)

                    val paint = Paint(
                        Paint.ANTI_ALIAS_FLAG
                    ).apply {
                        color = Color.WHITE
                        textSize = bitmap.width * 0.045f

                        setShadowLayer(
                            4f, 2f, 2f, Color.BLACK
                        )
                    }

                    canvas.drawText(
                        "Prilepskiy | IKBO-63-23",
                        bitmap.width * 0.05f,
                        bitmap.height * 0.93f,
                        paint
                    )

                    output.outputStream().use {
                        check(
                            bitmap.compress(
                                Bitmap.CompressFormat.JPEG,
                                90,
                                it
                            )
                        )
                    }

                } finally {
                    bitmap.recycle()
                }

                Result.success(
                    workDataOf(
                        PhotoKeys.PATH to output.absolutePath
                    )
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Result.failure(
                    workDataOf(
                        PhotoKeys.ERROR to e.message
                    )
                )
            }
        }
}

// Worker 3 — имитация загрузки в облако

class UploadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {

            try {

                val path = inputData.getString(PhotoKeys.PATH)
                    ?: error("Файл не получен")

                val source = File(path)

                check(source.exists()) {
                    "Файл не найден"
                }

                simulateProgress()

                // Локальная имитация облачного хранилища

                val cloudDirectory = File(
                    source.parentFile,
                    "cloud"
                ).apply {
                    mkdirs()
                }

                val output = File(
                    cloudDirectory,
                    "result.jpg"
                )

                source.copyTo(
                    output,
                    overwrite = true
                )

                Result.success(
                    workDataOf(
                        PhotoKeys.PATH to output.absolutePath
                    )
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Result.failure(
                    workDataOf(
                        PhotoKeys.ERROR to e.message
                    )
                )
            }
        }
}
