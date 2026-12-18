package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MadarChatGroupRealtimeObserver
import com.example.data.SupabaseClientProvider
import com.example.data.repository.StudentChatGroupDto
import com.example.data.repository.StudentChatGroupMessageDto
import com.example.data.repository.StudentChatGroupsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentChatGroupsScreen(
    onOpenGroup: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val repository = remember { StudentChatGroupsRepository() }
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<StudentChatGroupDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            runCatching { repository.getGroups() }
                .onSuccess { groups = it; error = null }
                .onFailure { error = it.message ?: "تعذر تحميل مجموعاتك." }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
        while (true) {
            delay(30_000)
            refresh()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("مجموعاتي الدراسية", fontWeight = FontWeight.Bold)
                        Text("محادثاتك المشتركة مع زملائك", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع") } },
                actions = { IconButton(onClick = ::refresh) { Icon(Icons.Rounded.Refresh, contentDescription = "تحديث") } },
            )
        },
        modifier = Modifier.testTag("student_chat_groups_screen"),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("رسالة واحدة تصل لكل أعضاء المجموعة", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("ستجد هنا المجموعات التي أضافك إليها مدرسوك.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }

            when {
                isLoading && groups.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                groups.isEmpty() -> Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("👥", style = MaterialTheme.typography.displayMedium)
                        Text("لسه مفيش مجموعات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "لما مدرسك يضيفك لمجموعة، هتظهر هنا تلقائيًا بكل رسائلها وملفاتها.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(groups, key = { it.groupId }) { group ->
                        Surface(
                            onClick = { onOpenGroup(group.groupId) },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(50.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(26.dp))
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(group.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        group.lastMessagePreview?.takeIf { it.isNotBlank() } ?: group.description ?: "ابدأ بمتابعة رسائل المجموعة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        group.memberCount.toString() + " عضو • " + if (group.postingPolicy == "TEACHER_ONLY") "إعلانات المدرس" else "محادثة مفتوحة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentChatGroupThreadScreen(
    groupId: String,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val repository = remember { StudentChatGroupsRepository() }
    val scope = rememberCoroutineScope()
    var group by remember(groupId) { mutableStateOf<StudentChatGroupDto?>(null) }
    var messages by remember(groupId) { mutableStateOf<List<StudentChatGroupMessageDto>>(emptyList()) }
    var draft by remember(groupId) { mutableStateOf("") }
    var isLoading by remember(groupId) { mutableStateOf(true) }
    var isSending by remember(groupId) { mutableStateOf(false) }
    var error by remember(groupId) { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            runCatching {
                val groups = repository.getGroups()
                val selected = groups.firstOrNull { it.groupId == groupId }
                    ?: error("المجموعة لم تعد متاحة لحسابك.")
                val loadedMessages = repository.getMessages(groupId)
                selected to loadedMessages
            }.onSuccess {
                group = it.first
                messages = it.second
                error = null
            }.onFailure { error = it.message ?: "تعذر تحميل المحادثة." }
            isLoading = false
        }
    }

    LaunchedEffect(groupId) {
        refresh()
        runCatching { repository.markRead(groupId) }
        val observer = MadarChatGroupRealtimeObserver.observe(
            client = SupabaseClientProvider.client,
            scope = this,
            onChanged = { refresh() },
        )
        try {
            while (true) {
                delay(25_000)
                refresh()
            }
        } finally {
            observer.cancel()
        }
    }

    val loadedGroup = group
    val canSend = loadedGroup != null && loadedGroup.postingPolicy != "TEACHER_ONLY"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(group?.name ?: "محادثة المجموعة", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            group?.let { it.memberCount.toString() + " عضو" } ?: "محادثة مشتركة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع") } },
            )
        },
        bottomBar = {
            if (canSend) {
                Surface(shadowElevation = 4.dp, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        Modifier.fillMaxWidth().imePadding().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(4000) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("اكتب رسالة للمجموعة...") },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                        )
                        IconButton(
                            onClick = {
                                if (!isSending && draft.isNotBlank()) {
                                    val body = draft.trim()
                                    isSending = true
                                    scope.launch {
                                        runCatching { repository.sendMessage(groupId, body) }
                                            .onSuccess { draft = ""; refresh() }
                                            .onFailure { error = it.message ?: "تعذر إرسال الرسالة." }
                                        isSending = false
                                    }
                                }
                            },
                            enabled = !isSending && draft.isNotBlank(),
                        ) {
                            if (isSending) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            else Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        modifier = Modifier.testTag("student_chat_group_thread_screen"),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (!canSend) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("هذه مجموعة إعلانات؛ المدرس فقط يمكنه إرسال الرسائل.", modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }
            if (isLoading && messages.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (messages.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("لا توجد رسائل حتى الآن. تابع تحديثات المدرس هنا.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages, key = { it.messageId }) { message ->
                        val mine = message.senderRole == "STUDENT"
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Column(
                                Modifier.fillMaxWidth(0.86f),
                                horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
                            ) {
                                if (!mine) Text(message.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Surface(
                                    color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(18.dp),
                                ) {
                                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(message.body, color = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            message.createdAt.replace("T", " ").take(16),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.End),
                                        )
                                        if (message.isPendingSync) {
                                            Text(
                                                "محفوظ على الجهاز • بانتظار الإرسال",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
