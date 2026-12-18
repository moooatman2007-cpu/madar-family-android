package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarBadge
import com.example.core.components.MadarBadgeTone
import com.example.core.components.MadarScreenStateView
import com.example.core.components.MadarTopBar
import com.example.domain.model.StudentLearningMaterial
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentLearningMaterialsScreen(
    uiState: StudentDashboardUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "مكتبة المواد",
                subtitle = "محتوى تعليمي منشور من معلميك",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_learning_materials_screen"),
    ) { padding ->
        MadarScreenStateView(
            state = uiState.learningMaterials,
            onRetry = onRetry,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { materials ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        "المواد المرتبطة بحسابك",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(materials, key = { it.id }) { material ->
                    LearningMaterialCard(material)
                }
            }
        }
    }
}

@Composable
private fun LearningMaterialCard(material: StudentLearningMaterial) {
    val uriHandler = LocalUriHandler.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("student_material_" + material.id),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MadarBadge(
                text = when (material.type.uppercase()) {
                    "RECITATION" -> "تسميع"
                    "HOMEWORK" -> "واجب"
                    else -> "محتوى تعليمي"
                },
                tone = MadarBadgeTone.INFO,
            )
            Text(material.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                material.subjectName + " • " + material.teacherName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (material.content.isNotBlank()) {
                Text(material.content, style = MaterialTheme.typography.bodyMedium)
            }
            material.resourceUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }?.let { url ->
                androidx.compose.material3.OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(url) } },
                    modifier = Modifier.fillMaxWidth().testTag("student_material_open_" + material.id),
                ) {
                    Text("فتح الملف أو الرابط")
                }
            }
            Text(
                material.materialDate.ifBlank { material.createdAt.take(10) },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
