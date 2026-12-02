package com.example.module4_task10

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { LocationScreen() } }
    }
}

private fun granted(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

@Suppress("DEPRECATION")
private suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String {
    check(Geocoder.isPresent()) { "Геокодирование недоступно на устройстве" }
    val geocoder = Geocoder(context, Locale("ru", "RU"))
    val addresses = if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine { continuation ->
            geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<android.location.Address>) {
                    if (continuation.isActive) continuation.resume(addresses)
                }
                override fun onError(errorMessage: String?) {
                    if (continuation.isActive) continuation.resumeWithException(
                        IllegalStateException(errorMessage ?: "Ошибка геокодирования")
                    )
                }
            })
        }
    } else {
        withContext(Dispatchers.IO) { geocoder.getFromLocation(lat, lng, 1).orEmpty() }
    }
    val address = addresses.firstOrNull() ?: error("Адрес не найден")
    return address.getAddressLine(0) ?: error("Адрес недоступен")
}

@Composable
fun LocationScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }
    var coordinates by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    @Suppress("MissingPermission")
    fun getLocation() {
        if (loading) return
        loading = true
        message = null
        address = ""
        coordinates = ""
        scope.launch {
            val token = CancellationTokenSource()
            try {
                check(GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS) {
                    "Google Play Services недоступны"
                }
                val manager = context.getSystemService(LocationManager::class.java)
                val enabled = if (Build.VERSION.SDK_INT >= 28) manager.isLocationEnabled else
                    manager.isProviderEnabled(LocationManager.GPS_PROVIDER) || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                check(enabled) { "Включите геолокацию в настройках устройства" }
                val priority = if (granted(context, Manifest.permission.ACCESS_FINE_LOCATION))
                    Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
                val client = LocationServices.getFusedLocationProviderClient(context)
                val location = withTimeout(20_000) {
                    client.getCurrentLocation(priority, token.token).await()
                } ?: error("Координаты не получены. Проверьте GPS")
                coordinates = String.format(Locale.US, "Lat: %.5f\nLng: %.5f", location.latitude, location.longitude)
                address = withTimeout(20_000) { reverseGeocode(context, location.latitude, location.longitude) }
            } catch (e: TimeoutCancellationException) {
                message = "Время ожидания истекло. Проверьте геолокацию и интернет."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Ошибка: ${e.message ?: "проверьте GPS и интернет"}"
            } finally {
                token.cancel()
                loading = false
            }
        }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) getLocation()
        else message = "Разрешение отклонено. Разрешите геолокацию в настройках приложения."
    }
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("Моё местоположение", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            if (loading) CircularProgressIndicator()
            if (address.isNotEmpty()) Text(address, fontSize = 25.sp, textAlign = TextAlign.Center)
            if (coordinates.isNotEmpty()) Text(coordinates, modifier = Modifier.padding(vertical = 16.dp), textAlign = TextAlign.Center)
            message?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(24.dp))
            Button(enabled = !loading, onClick = {
                if (granted(context, Manifest.permission.ACCESS_FINE_LOCATION) || granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)) getLocation()
                else permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }, modifier = Modifier.fillMaxWidth()) { Text("Получить мой адрес") }
        }
    }
}
