import kotlinx.coroutines.*
import kotlin.random.Random
import kotlin.system.measureTimeMillis

private fun checkFailure() {
    if (Random.nextInt(5) == 0) {
        throw IllegalStateException("Ошибка загрузки данных")
    }
}

// Загрузка списка пользователей
suspend fun loadUsers(): List<String> {
    delay(1800)
    checkFailure()
    return listOf("Alice", "Bob", "Ivan", "Olga")
}

// Загрузка статистики продаж
suspend fun loadSales(): Map<String, Int> {
    delay(1200)
    checkFailure()
    return mapOf("Coffee" to 42, "Tea" to 19)
}

// Загрузка информации о погоде
suspend fun loadWeather(): List<String> {
    delay(2500)
    checkFailure()
    return listOf(
        "Москва: -18°C",
        "Нью-Йорк: -5°C",
        "Токио: 11°C"
    )
}

// Безопасное выполнение операции
private suspend fun <T> safeLoad(
    action: suspend () -> T
): Result<T> {
    return try {
        Result.success(action())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

// Вывод результата операции
private fun <T> printResult(
    title: String,
    result: Result<T>
) {
    val message = result.fold(
        onSuccess = { it.toString() },
        onFailure = {
            "Не удалось загрузить (${it.message})"
        }
    )
    println("$title: $message")
}

// Основная функция программы
fun main() = runBlocking {
    println("Начало загрузки данных...\n")

    val time = measureTimeMillis {
        val usersTask = async {
            safeLoad { loadUsers() }
        }

        val salesTask = async {
            safeLoad { loadSales() }
        }

        val weatherTask = async {
            safeLoad { loadWeather() }
        }

        val users = usersTask.await()
        val sales = salesTask.await()
        val weather = weatherTask.await()

        printResult("Пользователи", users)
        printResult("Продажи", sales)
        printResult("Погода", weather)
    }

    println("\nОбщее время выполнения: ${time / 1000.0} сек.")
}
