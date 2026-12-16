package com.noor.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.noor.app.AppContainer
import com.noor.app.agent.LlmErrors
import com.noor.app.data.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class TestState(val running: Boolean = false, val ok: Boolean? = null, val message: String = "")

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings = container.settings.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _test = MutableStateFlow(TestState())
    val test = _test.asStateFlow()

    fun save(updated: AppSettings) {
        viewModelScope.launch {
            container.settings.update { updated }
            runCatching { container.reminderManager.apply() }
        }
    }

    fun testAssistant() {
        viewModelScope.launch {
            _test.value = TestState(running = true)
            val ping = listOf(JSONObject().put("role", "user").put("content", "قل: تم"))
            runCatching { container.llm.complete("", ping, JSONArray()) }
                .onSuccess { _test.value = TestState(ok = true, message = "المساعد يعمل (${container.llm.lastModel})") }
                .onFailure { _test.value = TestState(ok = false, message = LlmErrors.friendly(it)) }
        }
    }
}

@Composable
fun SettingsScreen(container: AppContainer) {
    val viewModel: SettingsViewModel = viewModel(factory = viewModelFactory { initializer { SettingsViewModel(container) } })
    val saved by viewModel.settings.collectAsStateWithLifecycle()
    val test by viewModel.test.collectAsStateWithLifecycle()
    val initial = saved ?: return
    SettingsForm(initial, test, onSave = viewModel::save, onTest = viewModel::testAssistant)
}

@Composable
private fun SettingsForm(
    initial: AppSettings,
    test: TestState,
    onSave: (AppSettings) -> Unit,
    onTest: () -> Unit
) {
    val context = LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var reminders by remember(initial) { mutableStateOf(initial.reminders) }
    var lead by remember(initial) { mutableStateOf(initial.leadMinutes) }
    fun current() = AppSettings(reminders, lead)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)

        SectionCard("المساعد الذكي") {
            Button(onClick = onTest, enabled = !test.running, modifier = Modifier.fillMaxWidth()) {
                if (test.running) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.size(8.dp))
                }
                Text("اختبار المساعد")
            }
            if (test.ok != null) {
                Text(test.message, color = if (test.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }

        SectionCard("تنبيهات الصلاة") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("تفعيل التنبيهات", modifier = Modifier.weight(1f))
                Switch(checked = reminders, onCheckedChange = { on ->
                    reminders = on
                    onSave(current())
                    val needsPermission = Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    if (on && needsPermission) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (lead == 0) "التنبيه عند دخول الوقت" else "التنبيه قبل الصلاة بـ $lead دقيقة",
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = {
                    lead = (lead - 5).coerceAtLeast(0)
                    onSave(current())
                }) { Text("−") }
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = {
                    lead = (lead + 5).coerceAtMost(60)
                    onSave(current())
                }) { Text("+") }
            }
        }

        Text(
            "نور • الإصدار 1.0",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
