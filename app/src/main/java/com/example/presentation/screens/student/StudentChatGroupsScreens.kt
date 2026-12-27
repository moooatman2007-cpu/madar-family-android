package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicDimensions
import com.example.presentation.screens.student.cosmic.CosmicEmptyPlanet
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier
                .fillMaxSize()
                .testTag("student_chat_groups_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "مجموعاتي الدراسية",
                    subtitle = "محادثاتك مع زملائك",
                    showBack = true,
                    onBackClick = onBack,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    CosmicPillButton(
                        text = "تحديث",
                        onClick = ::refresh,
                        isPrimary = false,
                        containerColor = CosmicPalette.Surface,
                        contentColor = CosmicPalette.TextPrimary,
                        borderColor = CosmicPalette.Border,
                    )
                }

                Spacer(Modifier.height(10.dp))

                CosmicCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    borderColor = CosmicPalette.Border,
                    cornerRadius = 999.dp,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = "رسالة واحدة تصل لكل أعضاء المجموعة",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = CosmicPalette.Lime,
                    )
                }

                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicPalette.Pink,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                when {
                    isLoading && groups.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = CosmicPalette.Lime, trackColor = CosmicPalette.BorderSubtle)
                    }
                    groups.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CosmicEmptyPlanet(
                            title = "لسه مفيش مجموعات",
                            subtitle = "لما مدرسك يضيفك لمجموعة هتظهر هنا برسائلها وملفاتها",
                        )
                    }
                    else -> LazyColumn(
                        contentPadding = PaddingValues(
                            start = CosmicDimensions.ScreenHorizontalPadding,
                            end = CosmicDimensions.ScreenHorizontalPadding,
                            top = 8.dp,
                            bottom = CosmicDimensions.BottomBarClearance,
                        ),
                        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGap),
                    ) {
                        items(groups, key = { it.groupId }) { group ->
                            CosmicCard(
                                onClick = { onOpenGroup(group.groupId) },
                                borderColor = CosmicPalette.Border,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = CosmicPalette.LimeContainer,
                                        border = BorderStroke(1.dp, CosmicPalette.Lime.copy(alpha = 0.4f)),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Groups,
                                                contentDescription = null,
                                                tint = CosmicPalette.Lime,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = CosmicPalette.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = group.lastMessagePreview?.takeIf { it.isNotBlank() }
                                                ?: group.description
                                                ?: "ابدأ بمتابعة رسائل المجموعة",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicPalette.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        CosmicBadge(
                                            text = "${group.memberCount} عضو • " +
                                                if (group.postingPolicy == "TEACHER_ONLY") "إعلانات المدرس" else "محادثة مفتوحة",
                                            accentColor = if (group.postingPolicy == "TEACHER_ONLY") CosmicPalette.Gold else CosmicPalette.Cyan,
                                        )
                                    }
                                    Text("‹", style = MaterialTheme.typography.headlineMedium, color = CosmicPalette.TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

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

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier
                .fillMaxSize()
                .testTag("student_chat_group_thread_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding(),
            ) {
                CosmicTopBar(
                    title = group?.name ?: "محادثة المجموعة",
                    subtitle = group?.let { "${it.memberCount} عضو" } ?: "محادثة مشتركة",
                    showBack = true,
                    onBackClick = onBack,
                )

                if (!canSend) {
                    Surface(
                        color = CosmicPalette.GoldContainer,
                        border = BorderStroke(1.dp, CosmicPalette.Gold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = "هذه مجموعة إعلانات؛ المدرس فقط يمكنه إرسال الرسائل.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicPalette.Gold,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                error?.let {
                    Text(
                        text = it,
                        color = CosmicPalette.Pink,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        isLoading && messages.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = CosmicPalette.Lime, trackColor = CosmicPalette.BorderSubtle)
                        }
                        messages.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CosmicEmptyPlanet(
                                title = "لا توجد رسائل حتى الآن",
                                subtitle = "تابع تحديثات المدرس وزملائك هنا.",
                            )
                        }
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(CosmicDimensions.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGapTight),
                        ) {
                            items(messages, key = { it.messageId }) { message ->
                                val mine = message.senderRole == "STUDENT"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(0.84f),
                                        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
                                    ) {
                                        if (!mine) {
                                            Text(
                                                text = message.senderName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CosmicPalette.Cyan,
                                                modifier = Modifier.padding(bottom = 3.dp, start = 4.dp),
                                            )
                                        }
                                        Surface(
                                            color = if (mine) CosmicPalette.Lime else CosmicPalette.SurfaceElevated,
                                            border = if (mine) null else BorderStroke(1.dp, CosmicPalette.BorderSubtle),
                                            shape = RoundedCornerShape(18.dp),
                                        ) {
                                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                                Text(
                                                    text = message.body,
                                                    color = if (mine) CosmicPalette.TextOnBright else CosmicPalette.TextPrimary,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                                Text(
                                                    text = message.createdAt.replace("T", " ").take(16),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (mine) CosmicPalette.TextOnBright.copy(alpha = 0.72f) else CosmicPalette.TextSecondary,
                                                    modifier = Modifier.align(Alignment.End),
                                                )
                                                if (message.isPendingSync) {
                                                    Text(
                                                        text = "محفوظ على الجهاز • بانتظار الإرسال",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (mine) CosmicPalette.TextOnBright else CosmicPalette.Gold,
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

                if (canSend) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(4000) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("اكتب رسالة للمجموعة...", color = CosmicPalette.TextSecondary) },
                            maxLines = 4,
                            shape = RoundedCornerShape(999.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CosmicPalette.Surface,
                                unfocusedContainerColor = CosmicPalette.Surface,
                                focusedBorderColor = CosmicPalette.Lime,
                                unfocusedBorderColor = CosmicPalette.Border,
                                focusedTextColor = CosmicPalette.TextPrimary,
                                unfocusedTextColor = CosmicPalette.TextPrimary,
                                cursorColor = CosmicPalette.Lime,
                            ),
                        )
                        CosmicPillButton(
                            text = "إرسال",
                            enabled = !isSending && draft.isNotBlank(),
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
                        )
                    }
                }
            }
        }
    }
}
