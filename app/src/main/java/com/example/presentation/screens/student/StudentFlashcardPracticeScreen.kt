package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.components.MadarTopBar
import com.example.domain.model.ScreenUiState
import com.example.domain.model.StudentPersonalItemType
import com.example.presentation.state.StudentDashboardUiState

@Composable
fun StudentFlashcardPracticeScreen(
    uiState: StudentDashboardUiState,
    onBack: () -> Unit,
    onOpenPlanner: () -> Unit,
    onMarkLearned: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val cards = (uiState.personalItems as? ScreenUiState.Success)?.data
        .orEmpty().filter { it.type == StudentPersonalItemType.FLASHCARD }
    var index by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    val current = cards.getOrNull(index)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MadarTopBar(
                title = "اختبر نفسك",
                subtitle = "مراجعة شخصية ببطاقاتك التعليمية",
                showBack = true,
                onBackClick = onBack,
            )
        },
        modifier = Modifier.testTag("student_flashcard_practice_screen"),
    ) { padding ->
        if (current == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("لسه مفيش بطاقات مراجعة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "أنشئ بطاقات سؤال وإجابة من جدولك الشخصي، وهتظهر هنا للتدريب.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onOpenPlanner) { Text("إنشاء بطاقة مراجعة") }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "بطاقة " + (index + 1) + " من " + cards.size,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("student_flashcard_card"),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            if (revealed) "الإجابة" else "السؤال",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            if (revealed) current.details.orEmpty().ifBlank { "لم تضف إجابة لهذه البطاقة." } else current.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Button(
                    onClick = { revealed = !revealed },
                    modifier = Modifier.fillMaxWidth().testTag("student_flashcard_reveal"),
                ) { Text(if (revealed) "إخفاء الإجابة" else "إظهار الإجابة") }
                if (revealed) {
                    OutlinedButton(
                        onClick = { onMarkLearned(current.id) },
                        modifier = Modifier.fillMaxWidth().testTag("student_flashcard_learned"),
                    ) {
                        Text(if (current.isCompleted) "تمت مراجعتها ✓" else "علّمتها كمراجعة مكتملة")
                    }
                }
                OutlinedButton(
                    onClick = {
                        index = if (index == 0) cards.lastIndex else index - 1
                        revealed = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("البطاقة السابقة") }
                Button(
                    onClick = {
                        index = (index + 1) % cards.size
                        revealed = false
                    },
                    modifier = Modifier.fillMaxWidth().testTag("student_flashcard_next"),
                ) { Text("البطاقة التالية") }
            }
        }
    }
}
