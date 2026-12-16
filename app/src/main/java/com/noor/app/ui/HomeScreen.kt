package com.noor.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.noor.app.AppContainer
import com.noor.app.data.AdhkarCategory
import com.noor.app.data.AdhkarData
import com.noor.app.data.NextPrayer
import com.noor.app.data.Prayer
import com.noor.app.data.PrayerTimes
import com.noor.app.data.display
import com.noor.app.data.next
import com.noor.app.data.secondsLeft
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HomeState(
    val loading: Boolean = true,
    val times: PrayerTimes? = null,
    val error: String? = null,
    val defaultLocation: Boolean = false
)

data class AdhkarSummary(val category: AdhkarCategory, val done: Int, val total: Int)

private fun categoryFor(time: LocalTime) = when {
    time.hour < 12 -> AdhkarCategory.MORNING
    time.hour < 21 -> AdhkarCategory.EVENING
    else -> AdhkarCategory.SLEEP
}

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state = _state.asStateFlow()

    val adhkarSummary = container.adhkar.progress(LocalDate.now())
        .map { progress ->
            val category = categoryFor(LocalTime.now())
            val items = AdhkarData.byCategory.getValue(category)
            AdhkarSummary(category, items.count { (progress[it.id] ?: 0) >= it.target }, items.size)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            AdhkarSummary(AdhkarCategory.MORNING, 0, AdhkarData.byCategory.getValue(AdhkarCategory.MORNING).size)
        )

    init {
        load()
    }

    fun load(force: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                if (force) container.prayers.refresh() else container.prayers.today()
            }.onSuccess { times ->
                _state.value = HomeState(false, times, null, container.prayers.isDefaultLocation)
                runCatching { container.reminderManager.apply() }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = "تعذر تحميل المواقيت. تأكد من الإنترنت ثم أعد المحاولة. (${error.message})") }
            }
        }
    }

    fun openAdhkar() {
        container.uiActions.tryEmit("adhkar")
    }
}

object FlutterLauncher {
    const val PACKAGE = "com.noor.noor_flutter"

    fun open(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE) ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}

@Composable
fun HomeScreen(container: AppContainer) {
    val viewModel: HomeViewModel = viewModel(factory = viewModelFactory { initializer { HomeViewModel(container) } })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val summary by viewModel.adhkarSummary.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.load(force = true)
    }
    val now by produceState(LocalTime.now()) {
        while (true) {
            delay(1_000)
            value = LocalTime.now()
        }
    }
    val times = state.times
    val error = state.error

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Header(onRefresh = { viewModel.load(force = true) }) }
        when {
            times != null -> {
                val next = times.next(now)
                item { NextPrayerCard(next, next.secondsLeft(now)) }
                item {
                    LocationRow(state.defaultLocation) { launcher.launch(permissions) }
                }
                item { PrayerListCard(times, next, now) }
                item { AdhkarSummaryCard(summary, onClick = viewModel::openAdhkar) }
            }
            state.loading -> item {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            else -> item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer)
                        Button(onClick = { viewModel.load(force = true) }) { Text("إعادة المحاولة") }
                    }
                }
            }
        }
        item {
            FlutterCard {
                if (!FlutterLauncher.open(context)) {
                    Toast.makeText(context, "ثبّت نسخة Flutter أولاً (com.noor.noor_flutter)", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}

@Composable
private fun Header(onRefresh: () -> Unit) {
    val hijri = remember {
        runCatching { HijrahDate.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ar"))) }.getOrDefault("")
    }
    val gregorian = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale("ar"))) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("السلام عليكم", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                listOf(hijri, gregorian).filter { it.isNotBlank() }.joinToString("  •  "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "تحديث") }
    }
}

@Composable
private fun NextPrayerCard(next: NextPrayer, secondsLeft: Long) {
    val countdown = String.format(
        Locale.US, "%02d:%02d:%02d", secondsLeft / 3600, (secondsLeft % 3600) / 60, secondsLeft % 60
    )
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(HeroGradientColors))
    ) {
        Text(
            "☪",
            fontSize = 160.sp,
            color = Color.White.copy(alpha = 0.10f),
            modifier = Modifier.align(Alignment.BottomStart).offset(y = 40.dp)
        )
        Column(Modifier.padding(24.dp)) {
            Text("الصلاة القادمة", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge)
            Text("${next.prayer.emoji} ${next.prayer.arabic}", color = Color.White, style = MaterialTheme.typography.headlineLarge)
            Text("عند ${next.time.display()}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(20.dp))
            Text("المتبقي", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
            Text(
                countdown,
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Light,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun LocationRow(isDefault: Boolean, onUseMyLocation: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (isDefault) "القاهرة (الموقع الافتراضي)" else "حسب موقعك الحالي",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        if (isDefault) TextButton(onClick = onUseMyLocation) { Text("استخدم موقعي") }
    }
}

@Composable
private fun PrayerListCard(times: PrayerTimes, next: NextPrayer, now: LocalTime) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Prayer.entries.forEach { prayer ->
                val time = times.times.getValue(prayer)
                PrayerRow(prayer, time, isNext = prayer == next.prayer, passed = time.isBefore(now))
            }
        }
    }
}

@Composable
private fun PrayerRow(prayer: Prayer, time: LocalTime, isNext: Boolean, passed: Boolean) {
    val colors = MaterialTheme.colorScheme
    val textColor = when {
        isNext -> colors.onPrimaryContainer
        passed -> colors.onSurfaceVariant.copy(alpha = 0.6f)
        else -> colors.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isNext) colors.primaryContainer else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(prayer.emoji, fontSize = 22.sp)
        Spacer(Modifier.width(12.dp))
        Text(
            prayer.arabic,
            modifier = Modifier.weight(1f),
            color = textColor,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
        )
        Text(time.display(), color = textColor, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun AdhkarSummaryCard(summary: AdhkarSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(summary.category.arabic, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text("أنجزت ${summary.done} من ${summary.total}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                LinearProgressIndicator(
                    progress = { summary.done / summary.total.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.15f)
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun FlutterCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("نسخة Flutter", style = MaterialTheme.typography.titleMedium)
                Text(
                    "افتح نفس التطبيق بنسخة Flutter",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
