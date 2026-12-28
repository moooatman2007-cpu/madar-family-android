package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarSizes
import com.example.domain.model.StudentLearningMaterial
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicEmptyPlanet
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicScreenStateView
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentLearningMaterialsScreen(
    uiState: StudentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier.testTag("student_learning_materials_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "مكتبة المواد",
                    subtitle = "محتوى تعليمي منشور من معلميك",
                    showBack = true,
                    onBackClick = onBack,
                )

                CosmicScreenStateView(
                    state = uiState.learningMaterials,
                    onRetry = onRetry,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) { materials ->
                    if (materials.isEmpty()) {
                        CosmicEmptyPlanet(
                            title = "لا توجد مواد منشورة",
                            subtitle = "ستظهر هنا الملفات والمذكرات المنشورة من معلميك.",
                            accentGlow = CosmicPalette.Cyan,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                top = 8.dp,
                                bottom = MadarSizes.bottomBarClearance + 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                Text(
                                    "المواد المرتبطة بحسابك",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = CosmicPalette.Lime,
                                )
                            }
                            items(materials, key = { it.id }) { material ->
                                LearningMaterialCard(material)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LearningMaterialCard(material: StudentLearningMaterial) {
    val uriHandler = LocalUriHandler.current
    val (badgeLabel, badgeAccent) = when (material.type.uppercase()) {
        "RECITATION" -> "تسميع" to CosmicPalette.Pink
        "HOMEWORK" -> "واجب" to CosmicPalette.Gold
        else -> "محتوى تعليمي" to CosmicPalette.Cyan
    }
    CosmicCard(
        modifier = Modifier.testTag("student_material_" + material.id),
        borderColor = badgeAccent.copy(alpha = 0.42f),
        contentPadding = PaddingValues(16.dp),
    ) {
        CosmicBadge(text = badgeLabel, accentColor = badgeAccent)
        Spacer(Modifier.height(10.dp))
        Text(
            material.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = CosmicPalette.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            material.subjectName + " • " + material.teacherName,
            style = MaterialTheme.typography.labelMedium,
            color = CosmicPalette.Cyan,
        )
        if (material.content.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                material.content,
                style = MaterialTheme.typography.bodyMedium,
                color = CosmicPalette.TextSecondary,
            )
        }
        material.resourceUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }?.let { url ->
            Spacer(Modifier.height(12.dp))
            CosmicPillButton(
                text = "فتح الملف أو الرابط",
                onClick = { runCatching { uriHandler.openUri(url) } },
                isPrimary = false,
                borderColor = CosmicPalette.Lime.copy(alpha = 0.55f),
                contentColor = CosmicPalette.Lime,
                modifier = Modifier.fillMaxWidth(),
                testTag = "student_material_open_" + material.id,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            com.example.core.util.MadarDateTimeFormatter.formatDate(
                material.materialDate.ifBlank { material.createdAt },
            ),
            style = MaterialTheme.typography.labelSmall,
            color = CosmicPalette.TextSecondary.copy(alpha = 0.85f),
        )
    }
}
