package com.example.module4_task14

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Surface
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var manager: SensorManager
    private var sensor: Sensor? = null
    private var available by mutableStateOf(true)
    private var azimuth by mutableStateOf<Float?>(null)
    private var needle by mutableStateOf(0f)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manager = getSystemService(SensorManager::class.java)
        sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        available = sensor != null
        if (savedInstanceState?.containsKey("azimuth") == true) {
            azimuth = savedInstanceState.getFloat("azimuth")
            needle = savedInstanceState.getFloat("needle")
        }
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { CompassScreen(available, azimuth, needle) } }
    }
    override fun onResume() {
        super.onResume()
        available = sensor?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) } ?: false
    }
    override fun onPause() {
        manager.unregisterListener(this)
        super.onPause()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        azimuth?.let { outState.putFloat("azimuth", it) }
        outState.putFloat("needle", needle)
        super.onSaveInstanceState(outState)
    }
    @Suppress("DEPRECATION")
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
        val matrix = FloatArray(9)
        val adjusted = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(matrix, event.values)
        val axes = when (windowManager.defaultDisplay.rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        if (!SensorManager.remapCoordinateSystem(matrix, axes.first, axes.second, adjusted)) return
        val orientation = SensorManager.getOrientation(adjusted, FloatArray(3))
        val heading = ((Math.toDegrees(orientation[0].toDouble()).toFloat() % 360f) + 360f) % 360f
        val target = -heading
        val delta = ((target - needle + 180f) % 360f + 360f) % 360f - 180f
        needle += delta
        azimuth = heading
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

@Composable
fun CompassScreen(available: Boolean, azimuth: Float?, needle: Float) {
    val angle by animateFloatAsState(targetValue = needle, animationSpec = tween(180), label = "compass")
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("Компас", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(20.dp))
            if (!available) {
                Text("Устройство не поддерживает датчик ориентации", color = Color(0xFFFF7777), fontSize = 24.sp, textAlign = TextAlign.Center)
            } else {
                Text("N", color = Color(0xFFFF6666), fontSize = 32.sp)
                Canvas(Modifier.fillMaxWidth(0.78f).widthIn(max = 320.dp).aspectRatio(1f)) {
                    val r = size.minDimension / 2f
                    drawCircle(Color(0xFF20252D), r)
                    drawCircle(Color(0xFF87919F), r - 2.dp.toPx(), style = Stroke(2.dp.toPx()))
                    for (i in 0 until 36) {
                        val a = i * PI / 18
                        val outer = r * 0.94f
                        val inner = r * if (i % 9 == 0) 0.79f else 0.88f
                        drawLine(Color.LightGray,
                            center + Offset((cos(a) * inner).toFloat(), (sin(a) * inner).toFloat()),
                            center + Offset((cos(a) * outer).toFloat(), (sin(a) * outer).toFloat()),
                            strokeWidth = if (i % 9 == 0) 3.dp.toPx() else 1.dp.toPx())
                    }
                    rotate(angle, pivot = center) {
                        val north = Path().apply { moveTo(center.x, center.y - r * 0.8f); lineTo(center.x - r * 0.17f, center.y); lineTo(center.x + r * 0.17f, center.y); close() }
                        val south = Path().apply { moveTo(center.x, center.y + r * 0.8f); lineTo(center.x - r * 0.17f, center.y); lineTo(center.x + r * 0.17f, center.y); close() }
                        drawPath(north, Color(0xFFE64B4B))
                        drawPath(south, Color(0xFF9CA3AF))
                        drawCircle(Color.White, r * 0.045f)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(azimuth?.let { "Азимут: ${it.roundToInt() % 360}°" } ?: "Ожидание данных сенсора...", fontSize = 28.sp, textAlign = TextAlign.Center)
                Text("Магнитный север", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
