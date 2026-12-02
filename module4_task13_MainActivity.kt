package com.example.module4_task13

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

class CurrencyViewModel : ViewModel() {
    private val _rate = MutableStateFlow(90.5)
    val rate = _rate.asStateFlow()
    private val _change = MutableStateFlow(0.0)
    val change = _change.asStateFlow()
    init {
        viewModelScope.launch {
            while (isActive) {
                delay(5000)
                refresh()
            }
        }
    }
    fun refresh() {
        val next = ((90.5 + Random.nextDouble(-2.0, 2.0)) * 100).roundToInt() / 100.0
        _change.value = next - _rate.value
        _rate.value = next
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { CurrencyScreen() } }
    }
}

@Composable
fun CurrencyScreen(vm: CurrencyViewModel = viewModel()) {
    val rate by vm.rate.collectAsState()
    val change by vm.change.collectAsState()
    val color = when {
        change > 0 -> Color(0xFF2E7D32)
        change < 0 -> Color(0xFFB3261E)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val arrow = when { change > 0 -> "↑"; change < 0 -> "↓"; else -> "—" }
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("Живой курс валют", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Text("USD / RUB · демонстрационные данные")
            Spacer(Modifier.height(32.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("1 доллар США")
                    Text(String.format(Locale.US, "%.2f ₽", rate), fontSize = 44.sp, fontWeight = FontWeight.Bold)
                    Text("$arrow ${String.format(Locale.US, "%+.2f ₽", change)}", color = color, fontSize = 24.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Автообновление каждые 5 секунд")
            Spacer(Modifier.height(24.dp))
            Button(onClick = vm::refresh, modifier = Modifier.fillMaxWidth()) { Text("Обновить сейчас") }
        }
    }
}
