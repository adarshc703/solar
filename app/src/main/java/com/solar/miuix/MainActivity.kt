package com.solar.miuix

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solar.miuix.data.Esp32Client
import com.solar.miuix.data.SolarReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme

private val Bg = Color(0xFF101318)
private val Panel = Color(0xFF1B2028)
private val Accent = Color(0xFF9AD85A)
private val Muted = Color(0xFF9AA7B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MiuixTheme(colors = darkColorScheme()) { SolarApp() } }
    }
}

@Composable
private fun SolarApp() {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var host by remember { mutableStateOf("http://192.168.4.1") }
    var endpoint by remember { mutableStateOf("/api/readings") }
    var reading by remember { mutableStateOf<SolarReading?>(null) }
    var connected by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var autoRefresh by remember { mutableStateOf(true) }
    var refreshSeconds by remember { mutableIntStateOf(3) }
    var panelCount by remember { mutableIntStateOf(1) }
    var history by remember { mutableStateOf(listOf<Double>()) }

    suspend fun fetch() {
        busy = true
        try {
            val result = withContext(Dispatchers.IO) { Esp32Client.read(host, endpoint) }
            reading = result
            history = (history + result.power).takeLast(24)
            connected = true
            error = ""
        } catch (e: Exception) {
            connected = false
            error = e.message ?: "Unable to reach ESP32"
        } finally { busy = false }
    }

    LaunchedEffect(host, endpoint, autoRefresh, refreshSeconds) {
        if (autoRefresh) while (isActive) {
            fetch()
            delay(refreshSeconds * 1000L)
        }
    }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.Analytics, null) }, label = { Text("Analytics") })
                NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Settings") })
            }
        }
    ) { padding ->
        when (tab) {
            0 -> HomePage(Modifier.padding(padding), reading, connected, error, panelCount, history) {
                if (panelCount < 3) panelCount++
            }
            1 -> AnalyticsPage(Modifier.padding(padding), reading, history, panelCount)
            else -> SettingsPage(
                Modifier.padding(padding), host, { host = it }, endpoint, { endpoint = it },
                autoRefresh, { autoRefresh = it }, refreshSeconds, { refreshSeconds = it.coerceIn(1, 60) },
                busy, connected, error, { scope.launch { fetch() } }
            )
        }
    }
}

@Composable
private fun HomePage(
    modifier: Modifier, reading: SolarReading?, connected: Boolean, error: String,
    panelCount: Int, history: List<Double>, onAddPanel: () -> Unit
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column {
                MiuixText("SOLAR MONITOR", color = Muted, fontSize = 12.sp)
                MiuixText("Energy overview", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(if (connected) "● ESP32 connected" else "● Waiting for ESP32", color = if (connected) Accent else Color(0xFFFFB45E))
            }
        }
        item {
            MiuixCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(Modifier.fillMaxWidth().background(Panel).padding(20.dp)) {
                    Text("LIVE SOLAR OUTPUT", color = Muted, fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        MiuixText(reading?.power?.let { "%.2f".format(it) } ?: "--.--", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text("W", color = Accent, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Text("Calculated as voltage × current when power is not supplied.", color = Muted, fontSize = 11.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Voltage", reading?.let { "%.2f".format(it.voltage) } ?: "--", "V", Modifier.weight(1f))
                MetricCard("Current", reading?.let { "%.2f".format(it.current) } ?: "--", "A", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Energy", reading?.let { "%.2f".format(it.energyWh) } ?: "--", "Wh", Modifier.weight(1f))
                MetricCard("Panels", "$panelCount / 3", "configured", Modifier.weight(1f))
            }
        }
        item {
            MiuixCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(Modifier.background(Panel).padding(16.dp)) {
                    MiuixText("Recent power", color = Color.White, fontSize = 17.sp)
                    Spacer(Modifier.height(10.dp))
                    PowerChart(history, Modifier.fillMaxWidth().height(100.dp))
                }
            }
        }
        item { OutlinedButton(onClick = onAddPanel, enabled = panelCount < 3, modifier = Modifier.fillMaxWidth()) { Text("Add solar panel slot") } }
        if (error.isNotBlank()) item { Text(error, color = Color(0xFFFF9A8A), fontSize = 12.sp) }
        item { Text("Low output may indicate dust, shade, wiring or sensor issues. Power alone cannot confirm dust.", color = Muted, fontSize = 11.sp) }
    }
}

@Composable
private fun MetricCard(title: String, value: String, unit: String, modifier: Modifier) {
    MiuixCard(modifier = modifier, cornerRadius = 18.dp) {
        Column(Modifier.fillMaxWidth().background(Panel).padding(14.dp)) {
            MiuixText(title, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(9.dp))
            MiuixText(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(unit, color = Accent, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PowerChart(values: List<Double>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val max = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0).toFloat()
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = size.width * index / (values.size - 1)
            val y = size.height - (value.toFloat() / max) * size.height * .85f
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
    }
}

@Composable
private fun AnalyticsPage(modifier: Modifier, reading: SolarReading?, history: List<Double>, panelCount: Int) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { MiuixText("Analytics", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        item {
            MiuixCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(Modifier.background(Panel).padding(18.dp)) {
                    MiuixText("Power trend", color = Color.White, fontSize = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    PowerChart(history, Modifier.fillMaxWidth().height(160.dp))
                    Text("Latest: ${reading?.let { "%.2f W".format(it.power) } ?: "--"}", color = Muted)
                }
            }
        }
        item { MetricCard("Panel slots", panelCount.toString(), "configured", Modifier.fillMaxWidth()) }
        item { Text("Trend data is kept in memory for this session. Persistent history needs local storage.", color = Muted, fontSize = 12.sp) }
    }
}

@Composable
private fun SettingsPage(
    modifier: Modifier, host: String, onHost: (String) -> Unit, endpoint: String, onEndpoint: (String) -> Unit,
    autoRefresh: Boolean, onAuto: (Boolean) -> Unit, refreshSeconds: Int, onInterval: (Int) -> Unit,
    busy: Boolean, connected: Boolean, error: String, onTest: () -> Unit
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { MiuixText("Settings", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        item {
            MiuixCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(Modifier.background(Panel).padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiuixText("ESP32 connection", color = Color.White, fontSize = 18.sp)
                    Text("Base URL", color = Muted, fontSize = 12.sp)
                    TextInput(host, onHost, "http://192.168.4.1")
                    Text("JSON endpoint", color = Muted, fontSize = 12.sp)
                    TextInput(endpoint, onEndpoint, "/api/readings")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Automatic refresh", color = Color.White, modifier = Modifier.weight(1f))
                        Switch(autoRefresh, onAuto)
                    }
                    Text("Refresh interval: ${refreshSeconds}s", color = Muted)
                    Slider(refreshSeconds.toFloat(), { onInterval(it.toInt()) }, valueRange = 1f..60f)
                    Button(onClick = onTest, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (busy) "Connecting…" else "Test connection")
                    }
                    Text(if (connected) "Connected" else if (error.isNotBlank()) error else "Not connected", color = if (connected) Accent else Muted, fontSize = 12.sp)
                }
            }
        }
        item {
            MiuixCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(Modifier.background(Panel).padding(16.dp)) {
                    MiuixText("Expected JSON", color = Color.White, fontSize = 16.sp)
                    Text("{\"voltage\":12.4,\"current\":1.2,\"power\":14.88,\"energy_wh\":32.1}", color = Accent, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun TextInput(value: String, onValue: (String) -> Unit, hint: String) {
    BasicTextField(
        value = value, onValueChange = onValue, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF27303A)).padding(13.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(hint, color = Muted, fontSize = 14.sp)
            inner()
        }
    )
}
