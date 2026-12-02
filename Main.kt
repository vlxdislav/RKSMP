import kotlinx.coroutines.*
import java.io.File
import java.security.MessageDigest
import kotlin.system.measureTimeMillis

// Вычисление SHA-256 содержимого файла
suspend fun calculateHash(file: File): String =
    withContext(Dispatchers.IO) {
        delay(6000)
        val digest = MessageDigest.getInstance("SHA-256")

        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)

            while (true) {
                ensureActive()

                val bytesRead = input.read(buffer)

                if (bytesRead == -1) {
                    break
                }

                digest.update(buffer, 0, bytesRead)
            }
        }

        digest.digest().joinToString("") {
            "%02x".format(it)
        }
    }

// Поиск файлов-дубликатов
suspend fun findDuplicates(
    directory: File,
    timeoutMs: Long
): Map<String, List<File>>? =
    withTimeoutOrNull(timeoutMs) {

        val files = withContext(Dispatchers.IO) {
            directory.walkTopDown()
                .onEnter {
                    ensureActive()
                    true
                }
                .filter {
                    ensureActive()
                    it.isFile &&
                            it.extension.equals("json", true)
                }
                .toList()
        }

        println("Найдено JSON-файлов: ${files.size}")

        val hashes = coroutineScope {
            files.map { file ->
                async {
                    calculateHash(file) to file
                }
            }.awaitAll()
        }

        hashes.groupBy(
            keySelector = { it.first },
            valueTransform = { it.second }
        ).filterValues {
            it.size > 1
        }
    }

// Основная функция
fun main() = runBlocking {
    val directory = File("sample")
    val timeoutMs = 5000L

    if (!directory.exists() || !directory.isDirectory) {
        println("Ошибка: директория не найдена")
        return@runBlocking
    }

    println("=== Поиск дубликатов файлов ===")
    println("Директория: ${directory.path}")
    println("Таймаут: ${timeoutMs / 1000.0} сек.")
    println()

    val time = measureTimeMillis {
        val duplicates = findDuplicates(
            directory,
            timeoutMs
        )

        when {
            duplicates == null -> {
                println("Поиск прерван по таймауту")
            }

            duplicates.isEmpty() -> {
                println("Дубликаты не найдены")
            }

            else -> {
                println("\n=== Найденные дубликаты ===")

                duplicates.forEach { (hash, files) ->
                    println("\nSHA-256: $hash")

                    files.forEach { file ->
                        println("  - ${file.path}")
                    }
                }

                println(
                    "\nКоличество групп: ${duplicates.size}"
                )
            }
        }
    }

    println("\nВремя выполнения: ${time / 1000.0} сек.")
}