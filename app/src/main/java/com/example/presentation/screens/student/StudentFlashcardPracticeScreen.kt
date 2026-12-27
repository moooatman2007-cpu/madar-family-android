package com.example.presentation.screens.student

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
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
import com.example.domain.model.ScreenUiState
import com.example.domain.model.StudentPersonalItemType
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicBadge
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicDimensions
import com.example.presentation.screens.student.cosmic.CosmicEmptyPlanet
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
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

    StudentCosmicTheme {
        CosmicBackground(
            modifier = Modifier.testTag("student_flashcard_practice_screen"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CosmicTopBar(
                    title = "اختبر نفسك",
                    subtitle = "مراجعة شخصية ببطاقاتك التعليمية",
                    showBack = true,
                    onBackClick = onBack,
                )

                if (current == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CosmicEmptyPlanet(
                            title = "لسه مفيش بطاقات مراجعة",
                            subtitle = "أنشئ بطاقات سؤال وإجابة من جدولك الشخصي، وهتظهر هنا للتدريب.",
                            accentGlow = CosmicPalette.Gold,
                            actionLabel = "إنشاء بطاقة مراجعة",
                            onAction = onOpenPlanner,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = CosmicDimensions.ScreenHorizontalPadding, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(CosmicDimensions.CardGap),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CosmicBadge(
                            text = "بطاقة ${index + 1} من ${cards.size}",
                            accentColor = CosmicPalette.Gold,
                        )

                        val cardAccent = if (revealed) CosmicPalette.Lime else CosmicPalette.Cyan
                        CosmicCard(
                            onClick = { revealed = !revealed },
                            borderColor = cardAccent.copy(alpha = 0.6f),
                            containerColor = CosmicPalette.SurfaceElevated,
                            contentPadding = PaddingValues(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("student_flashcard_card"),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CosmicBadge(
                                    text = if (revealed) "الإجابة" else "السؤال",
                                    accentColor = cardAccent,
                                )
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    text = if (revealed) {
                                        current.details.orEmpty().ifBlank { "لم تضف إجابة لهذه البطاقة." }
                                    } else {
                                        current.title
                                    },
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CosmicPalette.TextPrimary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        CosmicPillButton(
                            text = if (revealed) "إخفاء الإجابة" else "إظهار الإجابة",
                            onClick = { revealed = !revealed },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "student_flashcard_reveal",
                        )

                        if (revealed) {
                            CosmicPillButton(
                                text = if (current.isCompleted) "تمت مراجعتها ✓" else "علّمتها كمراجعة مكتملة",
                                onClick = { onMarkLearned(current.id) },
                                isPrimary = false,
                                contentColor = CosmicPalette.Lime,
                                borderColor = CosmicPalette.Lime.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "student_flashcard_learned",
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CosmicPillButton(
                                text = "السابقة",
                                onClick = {
                                    index = if (index == 0) cards.lastIndex else index - 1
                                    revealed = false
                                },
                                isPrimary = false,
                                modifier = Modifier.weight(1f),
                            )
                            CosmicPillButton(
                                text = "البطاقة التالية",
                                onClick = {
                                    index = (index + 1) % cards.size
                                    revealed = false
                                },
                                isPrimary = false,
                                contentColor = CosmicPalette.Cyan,
                                borderColor = CosmicPalette.Cyan.copy(alpha = 0.5f),
                                modifier = Modifier.weight(1f),
                                testTag = "student_flashcard_next",
                            )
                        }
                    }
                }
            }
        }
    }
}
