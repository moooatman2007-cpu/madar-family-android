package com.example.presentation.screens.student

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.presentation.screens.student.cosmic.CosmicBackground
import com.example.presentation.screens.student.cosmic.CosmicCard
import com.example.presentation.screens.student.cosmic.CosmicPalette
import com.example.presentation.screens.student.cosmic.CosmicPillButton
import com.example.presentation.screens.student.cosmic.CosmicPlanetNode
import com.example.presentation.screens.student.cosmic.CosmicTopBar
import com.example.presentation.screens.student.cosmic.StudentCosmicTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class StudyPlanet(
    val title: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
fun StudentStudyHubScreen(
    onOpenHomework: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenTeachers: () -> Unit,
    onOpenJoinTeacher: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenMaterials: () -> Unit,
    onOpenWeeklyGoals: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenSchedule: () -> Unit = {},
    onOpenOnlineExams: () -> Unit = {},
    onOpenQuestionRecitations: () -> Unit = {},
    onOpenAudioRecitations: () -> Unit = {},
) {
    val planets = listOf(
        StudyPlanet("الواجبات", Icons.Rounded.Assignment, CosmicPalette.Lime, "student_study_homework", onOpenHomework),
        StudyPlanet("الاختبارات", Icons.Rounded.Quiz, CosmicPalette.Gold, "student_study_exams", onOpenExams),
        StudyPlanet("امتحانات أونلاين", Icons.Rounded.Quiz, CosmicPalette.Lime, "student_study_online_exams", onOpenOnlineExams),
        StudyPlanet("تسميع بالأسئلة", Icons.Rounded.Quiz, CosmicPalette.Cyan, "student_study_question_recitations", onOpenQuestionRecitations),
        StudyPlanet("تسميع صوتي", Icons.Rounded.MenuBook, CosmicPalette.Gold, "student_study_audio_recitations", onOpenAudioRecitations),
        StudyPlanet("الحضور", Icons.Rounded.CheckCircle, CosmicPalette.Pink, "student_study_attendance", onOpenAttendance),
        StudyPlanet("التقارير", Icons.Rounded.School, CosmicPalette.Cyan, "student_study_reports", onOpenReports),
        StudyPlanet("مدرسوني", Icons.Rounded.School, CosmicPalette.TextPrimary, "student_study_teachers", onOpenTeachers),
        StudyPlanet("مكتبة المواد", Icons.Rounded.MenuBook, CosmicPalette.Cyan, "student_study_materials", onOpenMaterials),
        StudyPlanet("أهدافي", Icons.Rounded.Flag, CosmicPalette.Lime, "student_study_weekly_goals", onOpenWeeklyGoals),
        StudyPlanet("اختبر نفسك", Icons.Rounded.Style, CosmicPalette.Gold, "student_study_flashcards", onOpenFlashcards),
    )

    StudentCosmicTheme {
        CosmicBackground {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .testTag("student_study_hub"),
                contentPadding = PaddingValues(bottom = 112.dp, top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "study_hub_header") {
                    CosmicTopBar(
                        title = "دراستي",
                        subtitle = "كل دراستك في مدار واحد",
                    )
                }

                item(key = "study_hub_orbit") {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .testTag("student_study_hero"),
                        contentAlignment = Alignment.Center,
                    ) {
                        val fontScale = LocalDensity.current.fontScale
                        if (maxWidth < 330.dp || fontScale > 1.35f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("student_study_hub_list"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CosmicPlanetNode(
                                    title = "مدرس جديد",
                                    icon = Icons.Rounded.Add,
                                    accentColor = CosmicPalette.Lime,
                                    size = 104.dp,
                                    onClick = onOpenJoinTeacher,
                                    testTag = "student_study_join_teacher",
                                )
                                planets.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        pair.forEach { planet ->
                                            CosmicCard(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag(planet.tag),
                                                onClick = planet.onClick,
                                                borderColor = planet.accent.copy(alpha = 0.5f),
                                                contentPadding = PaddingValues(14.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Icon(
                                                        planet.icon,
                                                        contentDescription = planet.title,
                                                        tint = planet.accent,
                                                        modifier = Modifier.size(22.dp),
                                                    )
                                                    Text(
                                                        planet.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = CosmicPalette.TextPrimary,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val density = LocalDensity.current
                            val stageSize = minOf(maxWidth, 384.dp)
                            val centerSize = stageSize * 0.27f
                            val planetSize = (stageSize * 0.195f).coerceIn(66.dp, 76.dp)
                            val orbitRadius = (stageSize - planetSize) / 2f - 4.dp
                            val orbitRadiusPx = with(density) { orbitRadius.toPx() }

                            Box(
                                modifier = Modifier
                                    .size(stageSize)
                                    .testTag("student_study_hub_list"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    drawCircle(
                                        color = CosmicPalette.Border.copy(alpha = 0.55f),
                                        radius = orbitRadiusPx,
                                        center = c,
                                        style = Stroke(
                                            width = 1.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                                        ),
                                    )
                                    drawCircle(
                                        color = CosmicPalette.Lime.copy(alpha = 0.22f),
                                        radius = orbitRadiusPx * 0.54f,
                                        center = c,
                                        style = Stroke(width = 1.dp.toPx()),
                                    )
                                }

                                // Central high-contrast Add Teacher Planet
                                CosmicPlanetNode(
                                    title = "مدرس جديد",
                                    icon = Icons.Rounded.Add,
                                    accentColor = CosmicPalette.Lime,
                                    size = centerSize,
                                    filledAccent = true,
                                    onClick = onOpenJoinTeacher,
                                    testTag = "student_study_join_teacher",
                                )

                                // 8 evenly spaced orbiting planets (45° apart)
                                planets.forEachIndexed { index, planet ->
                                    val rad = (-90.0 + index * 45.0) * PI / 180.0
                                    val offsetX = (orbitRadiusPx * cos(rad)).roundToInt()
                                    val offsetY = (orbitRadiusPx * sin(rad)).roundToInt()
                                    CosmicPlanetNode(
                                        title = planet.title,
                                        icon = planet.icon,
                                        accentColor = planet.accent,
                                        size = planetSize,
                                        onClick = planet.onClick,
                                        testTag = planet.tag,
                                        modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "study_hub_schedule_cta") {
                    CosmicPillButton(
                        text = "افتح جدولك الدراسي",
                        onClick = onOpenSchedule,
                        leadingIcon = Icons.Rounded.CalendarMonth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        testTag = "student_study_schedule",
                    )
                }

                item(key = "study_hub_planner_card") {
                    CosmicCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("student_study_planner"),
                        onClick = onOpenPlanner,
                        borderColor = CosmicPalette.Cyan.copy(alpha = 0.5f),
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(CosmicPalette.Cyan.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EventNote,
                                    contentDescription = null,
                                    tint = CosmicPalette.Cyan,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "جدولي الشخصي",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CosmicPalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "مؤقت التركيز ومهامك وملاحظاتك في مساحة واحدة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicPalette.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
