package com.example.module4_task12

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.random.Random

class FactViewModel : ViewModel() {
    private val facts = listOf(
        "У осьминога три сердца.",
        "Дельфины используют индивидуальные свисты для общения.",
        "Жирафы имеют семь шейных позвонков, как и люди.",
        "Морские выдры используют камни для вскрытия раковин.",
        "Колибри способны летать назад.",
        "Пингвины не летают, но отлично плавают.",
        "Слоны могут общаться с помощью инфразвука.",
        "Белые медведи имеют чёрную кожу под шерстью.",
        "Аксолотли способны восстанавливать утраченные конечности.",
        "Летучие мыши являются единственными млекопитающими, способными к активному полёту.",
        "Вомбаты производят помёт кубической формы.",
        "Морские коньки-самцы вынашивают потомство.",
        "Вороны способны использовать инструменты.",
        "Кошки используют усы для оценки пространства.",
        "Медоносные пчёлы сообщают о расположении пищи с помощью танца."
    )
    private val _fact = MutableStateFlow<String?>(null)
    val fact = _fact.asStateFlow()
    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()
    fun getRandomFact(): Flow<String> = flow {
        delay(Random.nextLong(1500, 3001))
        emit(facts.filter { it != _fact.value }.random())
    }
    fun requestFact() {
        if (_loading.value) return
        _loading.value = true
        viewModelScope.launch {
            try {
                getRandomFact().collect { _fact.value = it }
            } finally { _loading.value = false }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { FactScreen() } }
    }
}

@Composable
fun FactScreen(vm: FactViewModel = viewModel()) {
    val fact by vm.fact.collectAsState()
    val loading by vm.loading.collectAsState()
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("Факты о животных", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Card(Modifier.fillMaxWidth()) {
                AnimatedContent(targetState = fact, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "fact") { current ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 150.dp).padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(current ?: "Нажмите кнопку, чтобы узнать интересный факт", fontSize = 22.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            if (loading) { CircularProgressIndicator(); Text("Загрузка...", Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(16.dp))
            Button(onClick = vm::requestFact, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text("Новый факт!") }
        }
    }
}
