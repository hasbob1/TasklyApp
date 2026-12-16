package com.noor.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.noor.app.AppContainer
import com.noor.app.agent.LlmErrors
import com.noor.app.agent.ScopeGuard
import com.noor.app.data.ChatConversation
import com.noor.app.data.ChatItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class AssistantViewModel(private val container: AppContainer) : ViewModel() {
    private val history = mutableListOf<JSONObject>()
    private var currentId: Long? = null
    private val _items = MutableStateFlow<List<ChatItem>>(emptyList())
    private val _busy = MutableStateFlow(false)
    private val _currentChatId = MutableStateFlow<Long?>(null)
    val items = _items.asStateFlow()
    val busy = _busy.asStateFlow()
    val currentChatId = _currentChatId.asStateFlow()
    val conversations = container.chats.conversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val latest = container.chats.latest() ?: return@launch
            if (currentId == null && _items.value.isEmpty()) showChat(latest.id, latest.items, latest.history)
        }
    }

    fun send(text: String) {
        val question = text.trim()
        if (question.isEmpty() || _busy.value) return
        _items.update { it + ChatItem("user", question) }
        if (ScopeGuard.isClearlyOffTopic(question)) {
            _items.update { it + ChatItem("assistant", ScopeGuard.REFUSAL) }
            viewModelScope.launch { persist() }
            return
        }
        _busy.value = true
        viewModelScope.launch {
            val userMessage = JSONObject().put("role", "user").put("content", question)
            runCatching {
                container.agent.run(history + userMessage) { step ->
                    _items.update { it + ChatItem("step", stepLabel(step)) }
                }
            }.onSuccess { reply ->
                history += userMessage
                history += reply.newMessages
                val answer = reply.text.ifBlank { "لم أتمكن من إنتاج إجابة، حاول إعادة صياغة السؤال." }
                _items.update { it + ChatItem("assistant", answer) }
            }.onFailure { error ->
                _items.update { it + ChatItem("error", LlmErrors.friendly(error)) }
            }
            persist()
            _busy.value = false
        }
    }

    fun newChat() {
        if (_busy.value) return
        showChat(null, emptyList(), emptyList())
    }

    fun open(id: Long) {
        if (_busy.value || id == currentId) return
        viewModelScope.launch {
            container.chats.load(id)?.let { showChat(it.id, it.items, it.history) }
        }
    }

    fun delete(id: Long) {
        if (_busy.value && id == currentId) return
        viewModelScope.launch {
            container.chats.delete(id)
            if (id == currentId) showChat(null, emptyList(), emptyList())
        }
    }

    private fun showChat(id: Long?, items: List<ChatItem>, messages: List<JSONObject>) {
        history.clear()
        history.addAll(messages)
        currentId = id
        _currentChatId.value = id
        _items.value = items
    }

    private suspend fun persist() {
        currentId = container.chats.save(currentId, _items.value, history)
        _currentChatId.value = currentId
    }

    private fun stepLabel(tool: String) = when (tool) {
        "search_quran", "get_ayah" -> "🔎 أبحث في القرآن الكريم…"
        "get_hadith" -> "📖 أراجع نص الحديث…"
        "get_prayer_times", "get_next_prayer" -> "🕌 أراجع مواقيت الصلاة…"
        "get_adhkar_progress", "increment_dhikr" -> "📿 أحدّث الأذكار…"
        "set_prayer_reminders" -> "🔔 أضبط التنبيهات…"
        else -> "⚙️ أنفّذ: $tool"
    }
}

private val suggestions = listOf(
    "ما معنى التوكل على الله وكيف أطبقه؟",
    "اقرأ لي آية الكرسي مع تفسيرها",
    "ما الصلاة القادمة وكم باقي عليها؟",
    "سجّل لي الذكر الأول من أذكار الصباح"
)

@Composable
fun AssistantScreen(container: AppContainer) {
    val viewModel: AssistantViewModel = viewModel(factory = viewModelFactory { initializer { AssistantViewModel(container) } })
    val items by viewModel.items.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val currentId by viewModel.currentChatId.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var showChats by remember { mutableStateOf(false) }

    LaunchedEffect(items.size, currentId) {
        if (items.isNotEmpty()) listState.animateScrollToItem(items.lastIndex)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        AssistantHeader(busy = busy, onHistory = { showChats = true }, onNewChat = viewModel::newChat)
        if (items.isEmpty()) {
            EmptyState(Modifier.weight(1f), onPick = viewModel::send)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items) { Bubble(it) }
            }
        }
        if (busy) {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text("نور يفكّر…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(28.dp),
                maxLines = 4,
                placeholder = { Text("اسأل عن آية أو حديث أو موقف…") }
            )
            Spacer(Modifier.size(8.dp))
            FilledIconButton(
                onClick = {
                    viewModel.send(input)
                    input = ""
                },
                enabled = !busy && input.isNotBlank(),
                modifier = Modifier.size(52.dp)
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال") }
        }
    }

    if (showChats) {
        ChatsSheet(
            conversations = conversations,
            currentId = currentId,
            onOpen = {
                viewModel.open(it)
                showChats = false
            },
            onNew = {
                viewModel.newChat()
                showChats = false
            },
            onDelete = viewModel::delete,
            onDismiss = { showChats = false }
        )
    }
}

@Composable
private fun AssistantHeader(busy: Boolean, onHistory: () -> Unit, onNewChat: () -> Unit) {
    Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Brush.linearGradient(HeroGradientColors)),
            contentAlignment = Alignment.Center
        ) { Text("☪", color = Color.White, fontSize = 22.sp) }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text("مساعد نور", style = MaterialTheme.typography.titleLarge)
            Text(
                "متخصص في الدين الإسلامي فقط",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onHistory) { Icon(Icons.Filled.History, contentDescription = "المحادثات") }
        IconButton(onClick = onNewChat, enabled = !busy) { Icon(Icons.Filled.Add, contentDescription = "محادثة جديدة") }
    }
}

@Composable
private fun EmptyState(modifier: Modifier, onPick: (String) -> Unit) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("☪", fontSize = 56.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("كيف أساعدك اليوم؟", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        suggestions.forEach {
            AssistChip(
                onClick = { onPick(it) },
                label = { Text(it) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatsSheet(
    conversations: List<ChatConversation>,
    currentId: Long?,
    onOpen: (Long) -> Unit,
    onNew: () -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingDelete by remember { mutableStateOf<ChatConversation?>(null) }
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("المحادثات", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Button(onClick = onNew) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("محادثة جديدة")
                }
            }
            Spacer(Modifier.height(12.dp))
            if (conversations.isEmpty()) {
                Text("لا توجد محادثات محفوظة بعد", color = colors.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(conversations, key = { it.id }) { conversation ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (conversation.id == currentId) colors.primaryContainer else Color.Transparent)
                                .clickable { onOpen(conversation.id) }
                                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(conversation.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                Text(formatTime(conversation.updatedAt), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            }
                            IconButton(onClick = { pendingDelete = conversation }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف المحادثة")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { conversation ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف المحادثة؟") },
            text = { Text("سيتم حذف «${conversation.title}» نهائياً.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(conversation.id)
                    pendingDelete = null
                }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("إلغاء") } }
        )
    }
}

private fun formatTime(epochMillis: Long): String =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM • h:mm a", Locale("ar")))

@Composable
private fun Bubble(item: ChatItem) {
    val colors = MaterialTheme.colorScheme
    if (item.role == "step") {
        Text(
            item.text,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant
        )
        return
    }
    val isUser = item.role == "user"
    val (background, content) = when (item.role) {
        "user" -> colors.primary to colors.onPrimary
        "error" -> colors.errorContainer to colors.onErrorContainer
        else -> colors.surface to colors.onSurface
    }
    val shape = if (isUser) RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (isUser) Alignment.CenterStart else Alignment.CenterEnd) {
        Surface(
            color = background,
            shape = shape,
            shadowElevation = if (isUser) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Text(
                if (item.role == "assistant") renderMarkdown(item.text) else AnnotatedString(item.text),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                color = content,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

fun renderMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    text.lines().forEachIndexed { index, raw ->
        if (index > 0) append("\n")
        val heading = raw.trimStart().startsWith("#")
        val line = when {
            heading -> raw.trimStart().trimStart('#').trim()
            raw.trimStart().startsWith("- ") || raw.trimStart().startsWith("* ") -> "• " + raw.trimStart().drop(2)
            else -> raw
        }
        line.split("**").forEachIndexed { part, value ->
            if (heading || part % 2 == 1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(value) }
            } else {
                append(value)
            }
        }
    }
}
