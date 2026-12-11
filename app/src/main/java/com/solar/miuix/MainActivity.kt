package com.solar.miuix

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solar.miuix.data.Esp32Client
import com.solar.miuix.data.SolarReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme

private val Bg = Color(0xFF070A10)
private val Glass = Color(0xFF171E2B).copy(alpha = .66f)
private val GlassStrong = Color(0xFF202A3A).copy(alpha = .82f)
private val Accent = Color(0xFF75B7FF)
private val Accent2 = Color(0xFF9B8CFF)
private val Muted = Color(0xFFA6B2C4)
private val White = Color(0xFFF4F7FC)
private val GlassBorder = Color.White.copy(alpha = .13f)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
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

    Box(Modifier.fillMaxSize().background(Bg)) {
        AmbientBackdrop()
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = { GlassNavigationBar(tab) { tab = it } },
            contentWindowInsets = WindowInsets(0)
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> HomePage(Modifier.fillMaxSize(), reading, connected, error, panelCount, history) {
                        if (panelCount < 3) panelCount++
                    }
                    1 -> AnalyticsPage(Modifier.fillMaxSize(), reading, history, panelCount)
                    else -> SettingsPage(
                        Modifier.fillMaxSize(), host, { host = it }, endpoint, { endpoint = it },
                        autoRefresh, { autoRefresh = it }, refreshSeconds, { refreshSeconds = it.coerceIn(1, 60) },
                        busy, connected, error, { scope.launch { fetch() } }
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(Brush.radialGradient(listOf(Color(0xFF245A9B).copy(alpha = .24f), Color.Transparent), center = Offset(size.width * .12f, size.height * .12f), radius = size.width * .72f), radius = size.width * .72f, center = Offset(size.width * .12f, size.height * .12f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFF6550B8).copy(alpha = .18f), Color.Transparent), center = Offset(size.width * .92f, size.height * .48f), radius = size.width * .62f), radius = size.width * .62f, center = Offset(size.width * .92f, size.height * .48f))
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Int = 26,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius.dp)
    Column(
        modifier.shadow(18.dp, shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .105f), Glass, Color(0xFF101827).copy(alpha = .76f))))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .24f), GlassBorder, Color.White.copy(alpha = .055f))), shape)
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun Eyebrow(text: String) {
    Text(text, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
}

@Composable
private fun HomePage(
    modifier: Modifier, reading: SolarReading?, connected: Boolean, error: String,
    panelCount: Int, history: List<Double>, onAddPanel: () -> Unit
) {
    LazyColumn(modifier, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (connected) Color(0xFF6FE0A5) else Color(0xFFFFB86B)))
                    Spacer(Modifier.width(8.dp))
                    Eyebrow(if (connected) "SYSTEM ONLINE" else "WAITING FOR ESP32")
                }
                Text("Solar overview", color = White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Live energy from your solar panel", color = Muted, fontSize = 14.sp)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth(), 30) {
                Eyebrow("LIVE SOLAR OUTPUT")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(reading?.power?.let { "%.2f".format(it) } ?: "--.--", color = White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(9.dp))
                    Text("W", color = Accent, fontSize = 18.sp, modifier = Modifier.padding(bottom = 9.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text("Voltage × current", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                PowerChart(history, Modifier.fillMaxWidth().height(72.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard("Voltage", reading?.let { "%.2f".format(it.voltage) } ?: "--", "VOLTS", Modifier.weight(1f), Accent)
                MetricCard("Current", reading?.let { "%.2f".format(it.current) } ?: "--", "AMPS", Modifier.weight(1f), Accent2)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricCard("Energy", reading?.let { "%.2f".format(it.energyWh) } ?: "--", "WATT-HOURS", Modifier.weight(1f), Color(0xFF7AD9B0))
                MetricCard("Panels", "$panelCount / 3", "SLOTS", Modifier.weight(1f), Color(0xFFFFC27A))
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth(), 24) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Panel configuration", color = White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Add a slot for another panel", color = Muted, fontSize = 12.sp)
                    }
                    TextButton(onClick = onAddPanel, enabled = panelCount < 3) {
                        Text("＋ Add", color = Accent)
                    }
                }
            }
        }
        if (error.isNotBlank()) item {
            GlassCard(Modifier.fillMaxWidth(), 18) { Text(error, color = Color(0xFFFFA59D), fontSize = 12.sp) }
        }
        item { Text("A drop in output can indicate dust, shade, wiring or sensor issues. Power readings alone cannot confirm dust.", color = Muted, fontSize = 11.sp) }
    }
}

@Composable
private fun MetricCard(title: String, value: String, unit: String, modifier: Modifier, tint: Color) {
    GlassCard(modifier, 23) {
        Text(title, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Text(value, color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(unit, color = tint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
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
        drawPath(path, Accent.copy(alpha = .18f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 9.dp.toPx()))
        drawPath(path, Brush.horizontalGradient(listOf(Accent, Accent2)), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.8.dp.toPx()))
    }
}

@Composable
private fun AnalyticsPage(modifier: Modifier, reading: SolarReading?, history: List<Double>, panelCount: Int) {
    LazyColumn(modifier, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Eyebrow("PERFORMANCE")
            Spacer(Modifier.height(8.dp))
            Text("Analytics", color = White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Understand your solar generation", color = Muted, fontSize = 14.sp)
        }
        item {
            GlassCard(Modifier.fillMaxWidth(), 28) {
                Text("Power trend", color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text("Recent live samples", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                PowerChart(history, Modifier.fillMaxWidth().height(170.dp))
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Latest output", color = Muted, modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Text(reading?.let { "%.2f W".format(it.power) } ?: "--", color = Accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { MetricCard("Panel slots", panelCount.toString(), "CONFIGURED", Modifier.fillMaxWidth(), Accent) }
        item { Text("Trend data is kept in memory for this session. Persistent history needs local storage.", color = Muted, fontSize = 12.sp) }
    }
}

@Composable
private fun SettingsPage(
    modifier: Modifier, host: String, onHost: (String) -> Unit, endpoint: String, onEndpoint: (String) -> Unit,
    autoRefresh: Boolean, onAuto: (Boolean) -> Unit, refreshSeconds: Int, onInterval: (Int) -> Unit,
    busy: Boolean, connected: Boolean, error: String, onTest: () -> Unit
) {
    LazyColumn(modifier, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Eyebrow("PREFERENCES")
            Spacer(Modifier.height(8.dp))
            Text("Settings", color = White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Configure your ESP32 connection", color = Muted, fontSize = 14.sp)
        }
        item {
            GlassCard(Modifier.fillMaxWidth(), 27) {
                Text("ESP32 connection", color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                Text("BASE URL", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(7.dp))
                TextInput(host, onHost, "http://192.168.4.1")
                Spacer(Modifier.height(14.dp))
                Text("JSON ENDPOINT", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(7.dp))
                TextInput(endpoint, onEndpoint, "/api/readings")
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Automatic refresh", color = White, fontSize = 14.sp)
                        Text("Fetch readings in the background", color = Muted, fontSize = 11.sp)
                    }
                    Switch(checked = autoRefresh, onCheckedChange = onAuto, colors = SwitchDefaults.colors(checkedThumbColor = White, checkedTrackColor = Accent))
                }
                Spacer(Modifier.height(12.dp))
                Text("Refresh interval · ${refreshSeconds}s", color = Muted, fontSize = 12.sp)
                Slider(value = refreshSeconds.toFloat(), onValueChange = { onInterval(it.toInt()) }, valueRange = 1f..60f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                Spacer(Modifier.height(10.dp))
                Button(onClick = onTest, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF07111F))) {
                    Text(if (busy) "Connecting…" else "Test connection", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Text(if (connected) "● Connected to ESP32" else if (error.isNotBlank()) error else "○ Not connected", color = if (connected) Color(0xFF7AD9B0) else Muted, fontSize = 12.sp)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth(), 22) {
                Text("Expected JSON format", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Text("{\"voltage\":12.4,\"current\":1.2,\"power\":14.88,\"energy_wh\":32.1}", color = Accent, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun TextInput(value: String, onValue: (String) -> Unit, hint: String) {
    BasicTextField(
        value = value, onValueChange = onValue, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha = .055f))
            .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(15.dp))
            .padding(14.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = White, fontSize = 14.sp),
        cursorBrush = Brush.verticalGradient(listOf(Accent, Accent2)),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(hint, color = Muted, fontSize = 14.sp)
            inner()
        }
    )
}

@Composable
private fun GlassNavigationBar(selected: Int, onSelect: (Int) -> Unit) {
    val outerShape = RoundedCornerShape(34.dp)
    Box(
        Modifier.fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, bottom = 12.dp, top = 8.dp)
            .shadow(24.dp, outerShape)
            .clip(outerShape)
            .background(Brush.linearGradient(listOf(Color(0xFF29364B).copy(alpha = .84f), Color(0xFF101722).copy(alpha = .94f))))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .28f), Color.White.copy(alpha = .07f))), outerShape)
            .padding(6.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(62.dp)) {
            val tabWidth = maxWidth / 3
            val density = LocalDensity.current
            val indicatorX = remember { Animatable(0f) }
            val indicatorStretch = remember { Animatable(1f) }
            LaunchedEffect(selected, tabWidth) {
                val target = with(density) { (tabWidth * selected).toPx() }
                coroutineScope {
                    launch {
                        indicatorStretch.animateTo(1.18f, animationSpec = tween(95))
                        indicatorStretch.animateTo(1f, animationSpec = spring(dampingRatio = .42f, stiffness = 420f))
                    }
                    indicatorX.animateTo(target, animationSpec = spring(dampingRatio = .72f, stiffness = 360f))
                }
            }
            // The glass capsule glides between tabs with a soft spring and slight overshoot.
            Box(
                Modifier.offset { IntOffset(indicatorX.value.roundToInt(), with(density) { 3.dp.roundToPx() }) }
                    .width(tabWidth).height(56.dp)
                    .graphicsLayer {
                        scaleX = indicatorStretch.value
                        scaleY = 2f - indicatorStretch.value
                    }
                    .clip(RoundedCornerShape(29.dp))
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = .22f), Color(0xFF5E8FCB).copy(alpha = .20f), Color.White.copy(alpha = .08f))))
                    .border(1.dp, Color.White.copy(alpha = .22f), RoundedCornerShape(29.dp))
            )
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                GlassNavItem("Home", Icons.Default.Home, selected == 0, Modifier.weight(1f)) { onSelect(0) }
                GlassNavItem("Analytics", Icons.Default.Analytics, selected == 1, Modifier.weight(1f)) { onSelect(1) }
                GlassNavItem("Settings", Icons.Default.Settings, selected == 2, Modifier.weight(1f)) { onSelect(2) }
            }
        }
    }
}

@Composable
private fun GlassNavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.16f else 1f,
        animationSpec = spring(dampingRatio = .48f, stiffness = 520f),
        label = "navIconScale"
    )
    val iconLift by animateFloatAsState(
        targetValue = if (selected) -2f else 0f,
        animationSpec = spring(dampingRatio = .55f, stiffness = 460f),
        label = "navIconLift"
    )
    Column(
        modifier.fillMaxHeight()
            .clip(RoundedCornerShape(27.dp))
            .clickableNoRipple(onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) Accent else Muted,
            modifier = Modifier.size(22.dp).graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
                translationY = iconLift
            }
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            color = if (selected) White else Muted,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = null, indication = null, onClick = onClick)

