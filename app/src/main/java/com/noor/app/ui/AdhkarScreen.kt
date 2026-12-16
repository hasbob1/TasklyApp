package com.noor.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.noor.app.AppContainer
import com.noor.app.data.AdhkarCategory
import com.noor.app.data.AdhkarData
import com.noor.app.data.Dhikr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class AdhkarViewModel(private val container: AppContainer) : ViewModel() {
    private val _category = MutableStateFlow(AdhkarCategory.MORNING)
    val category = _category.asStateFlow()

    val progress = container.adhkar.progress(LocalDate.now())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun select(category: AdhkarCategory) {
        _category.value = category
    }

    fun tap(dhikr: Dhikr) {
        viewModelScope.launch { container.adhkar.increment(LocalDate.now(), dhikr) }
    }

    fun reset() {
        viewModelScope.launch { container.adhkar.reset(LocalDate.now(), _category.value) }
    }
}

private val AdhkarCategory.short: String get() = arabic.removePrefix("أذكار ")

@Composable
fun AdhkarScreen(container: AppContainer) {
    val viewModel: AdhkarViewModel = viewModel(factory = viewModelFactory { initializer { AdhkarViewModel(container) } })
    val category by viewModel.category.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val items = AdhkarData.byCategory.getValue(category)
    val doneCount = items.count { (progress[it.id] ?: 0) >= it.target }
    val allDone = doneCount == items.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("الأذكار", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                "اضغط على الذكر لتسجيل كل مرة",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdhkarCategory.entries.forEach {
                    FilterChip(selected = it == category, onClick = { viewModel.select(it) }, label = { Text(it.short) })
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "أنجزت $doneCount من ${items.size}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = viewModel::reset) { Icon(Icons.Filled.Refresh, contentDescription = "إعادة العد") }
                }
                LinearProgressIndicator(
                    progress = { doneCount / items.size.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
        if (allDone) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(
                        "ما شاء الله، أتممت ${category.arabic} 🤲",
                        modifier = Modifier.padding(18.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        items(items, key = { it.id }) { dhikr ->
            val count = progress[dhikr.id] ?: 0
            val done = count >= dhikr.target
            DhikrCard(dhikr, count, done) {
                haptics.performHapticFeedback(if (count + 1 >= dhikr.target) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                viewModel.tap(dhikr)
            }
        }
    }
}

@Composable
private fun DhikrCard(dhikr: Dhikr, count: Int, done: Boolean, onTap: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onTap,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = if (done) colors.primaryContainer else colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(dhikr.text, style = ScriptureStyle, color = if (done) colors.onPrimaryContainer else colors.onSurface)
                Text(dhikr.note, style = MaterialTheme.typography.labelMedium, color = colors.secondary)
            }
            Box(Modifier.padding(start = 14.dp)) { CounterRing(count, dhikr.target, done) }
        }
    }
}

@Composable
private fun CounterRing(count: Int, target: Int, done: Boolean) {
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(count / target.toFloat(), label = "ring")
    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxSize(),
            strokeWidth = 6.dp,
            color = if (done) colors.primary else colors.secondary,
            trackColor = colors.outlineVariant
        )
        if (done) {
            Icon(Icons.Filled.Check, contentDescription = "تم", tint = colors.primary)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$count", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("/$target", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
