package com.example.presentation.screens.teachers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarAvatar
import com.example.core.components.MadarCard
import com.example.core.components.MadarEmptyState
import com.example.core.components.MadarScreenStateView
import com.example.core.components.madarBringIntoViewOnFocus
import com.example.core.components.rememberIsImeVisible
import com.example.core.designsystem.MadarSizes
import com.example.domain.model.ScreenUiState
import com.example.domain.model.TeacherLink
import com.example.presentation.state.ParentDashboardUiState

/**
 * Family-wide teacher directory. A row represents a teacher-to-child relationship, not
 * just a teacher account, so the same teacher can correctly appear under more than one child.
 */
@Composable
fun FamilyTeachersScreen(
    uiState: ParentDashboardUiState,
    onBack: () -> Unit,
    onOpenTeacherDetails: (studentId: String, teacherId: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedChildId by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val isImeVisible by rememberIsImeVisible()

    val children = (uiState.children as? ScreenUiState.Success)?.data.orEmpty()
    val childrenById = children.associateBy { it.id }
    val teacherRows = (uiState.allTeachersState as? ScreenUiState.Success)?.data.orEmpty()
    val uniqueTeacherCount = teacherRows.map { it.id }.distinct().size

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .testTag("family_teachers_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "مدرسو الأسرة",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$uniqueTeacherCount مدرسين • ${teacherRows.size} ارتباط تعليمي",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val headerMaxHeight = if (isImeVisible) {
                (maxHeight * 0.72f).coerceIn(minOf(120.dp, maxHeight), maxHeight)
            } else {
                maxHeight
            }
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = headerMaxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "كل المدرسين المرتبطين بأبنائك في مكان واحد",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .madarBringIntoViewOnFocus()
                            .testTag("family_teachers_search"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        placeholder = {
                            Text(
                                text = "ابحث باسم المدرس أو المادة أو الابن",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                                }
                            }
                        },
                    )
            if (children.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    item(key = "all_children") {
                        FilterChip(
                            selected = selectedChildId == null,
                            onClick = { selectedChildId = null },
                            label = {
                                Text(
                                    text = "كل الأبناء",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = MadarSizes.chipMinHeight)
                                .testTag("family_teacher_filter_all"),
                        )
                    }
                    items(children, key = { it.id }) { child ->
                        FilterChip(
                            selected = selectedChildId == child.id,
                            onClick = { selectedChildId = child.id },
                            label = {
                                Text(
                                    text = child.fullName,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = MadarSizes.chipMinHeight)
                                .testTag("family_teacher_filter_${child.id}"),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            MadarScreenStateView(
                state = uiState.allTeachersState,
                onRetry = onRetry,
            ) { teachers ->
                val normalizedQuery = searchQuery.trim()
                val visibleTeachers = teachers
                    .filter { teacher -> selectedChildId == null || teacher.studentId == selectedChildId }
                    .filter { teacher ->
                        if (normalizedQuery.isBlank()) return@filter true
                        val childName = childrenById[teacher.studentId]?.fullName.orEmpty()
                        listOf(
                            teacher.teacherName,
                            teacher.subjectName,
                            teacher.groupName,
                            childName,
                        ).any { value -> value.contains(normalizedQuery, ignoreCase = true) }
                    }
                    .sortedWith(
                        compareBy<TeacherLink> { childrenById[it.studentId]?.fullName.orEmpty() }
                            .thenBy { it.teacherName }
                            .thenBy { it.subjectName },
                    )

                if (visibleTeachers.isEmpty()) {
                    MadarEmptyState(
                        title = "لا توجد نتائج مطابقة",
                        description = "جرّب تغيير كلمة البحث أو اختيار عرض كل الأبناء.",
                        showIllustration = false,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("family_teachers_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = visibleTeachers,
                            key = { teacher -> "${teacher.studentId}:${teacher.id}" },
                        ) { teacher ->
                            val childName = childrenById[teacher.studentId]?.fullName ?: "ابن مرتبط بالحساب"
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MadarCard(
                                    modifier = Modifier.testTag("family_teacher_relationship_${teacher.studentId}_${teacher.id}"),
                                    onClick = {
                                        onOpenTeacherDetails(teacher.studentId, teacher.id)
                                    },
                                    accentStripColor = MaterialTheme.colorScheme.primary,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        MadarAvatar(
                                            name = teacher.teacherName,
                                            accentIndex = teacher.accentIndex,
                                            size = 48.dp,
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = teacher.teacherName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${teacher.subjectName} • ${teacher.groupName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "فتح ملف المدرس",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = "الابن: $childName",
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "الحصة القادمة: ${com.example.core.util.MadarDateTimeFormatter.formatScheduleLabel(teacher.nextSessionLabel)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (teacher.newHomeworkCount > 0) {
                                        Text(
                                            text = "${teacher.newHomeworkCount} واجب جديد",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.error,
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
}
