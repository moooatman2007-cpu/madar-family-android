package com.example.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.MadarElevation
import com.example.core.designsystem.MadarRadius
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarThemeTokens
import com.example.presentation.screens.student.cosmic.CosmicDimensions
import com.example.presentation.screens.student.cosmic.CosmicPalette

enum class MadarBottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("home", "الرئيسية", Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    CHILDREN("children", "الأبناء", Icons.Rounded.Group, Icons.Outlined.Group, "nav_tab_children"),
    MESSAGING("messaging", "التواصل", Icons.Rounded.ChatBubbleOutline, Icons.Outlined.ChatBubbleOutline, "nav_tab_messages"),
    SCHEDULE("schedule", "الجدول", Icons.Rounded.CalendarToday, Icons.Outlined.CalendarToday, "nav_tab_schedule"),
    ACCOUNT("account", "حسابي", Icons.Rounded.Person, Icons.Outlined.PersonOutline, "nav_tab_account"),
}

enum class StudentBottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("student_home", "الرئيسية", Icons.Rounded.Home, Icons.Outlined.Home, "student_nav_home"),
    STUDY("student_study", "دراستي", Icons.Rounded.School, Icons.Outlined.School, "student_nav_study"),
    SCHEDULE("student_schedule", "الجدول", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarToday, "student_nav_schedule"),
    MESSAGES("student_messaging", "التواصل", Icons.Rounded.ChatBubbleOutline, Icons.Outlined.ChatBubbleOutline, "student_nav_messages"),
    ACCOUNT("student_account", "حسابي", Icons.Rounded.Person, Icons.Outlined.PersonOutline, "student_nav_account"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MadarTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBackClick: () -> Unit = {},
    centered: Boolean = false,
    showDivider: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val ext = MadarThemeTokens.colors
    val spacing = MadarThemeTokens.spacing
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val hasSubtitle = !subtitle.isNullOrBlank()
    val expandedHeight = if (hasSubtitle) {
        maxOf(MadarSizes.topBarMinHeight, 56.dp * fontScale)
    } else {
        maxOf(MadarSizes.topBarMinHeight, 48.dp * fontScale)
    }
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        titleContentColor = ext.navyHeading,
        navigationIconContentColor = ext.navyHeading,
        actionIconContentColor = ext.navyHeading,
    )

    val navIcon: @Composable () -> Unit = {
        if (showBack) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.testTag("top_bar_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                )
            }
        }
    }

    Column {
        if (centered) {
            CenterAlignedTopAppBar(
                expandedHeight = expandedHeight,
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = navIcon,
                actions = actions,
                colors = colors,
            )
        } else {
            TopAppBar(
                expandedHeight = expandedHeight,
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = if (hasSubtitle) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (hasSubtitle) {
                            Text(
                                text = subtitle.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = navIcon,
                actions = actions,
                colors = colors,
            )
        }
        if (showDivider) {
            HorizontalDivider(thickness = spacing.hairlineThickness, color = ext.hairline)
        }
    }
}

@Composable
fun MadarBottomBar(
    currentTab: MadarBottomTab?,
    unreadNotificationsCount: Int = 0,
    onTabSelected: (MadarBottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBarContainer(
        modifier = modifier,
        testTag = "parent_bottom_bar",
    ) { isCompact ->
        MadarBottomTab.entries.forEach { tab ->
            MadarNavigationItem(
                label = tab.label,
                testTag = tab.testTag,
                selected = tab == currentTab,
                selectedIcon = tab.selectedIcon,
                unselectedIcon = tab.unselectedIcon,
                unreadCount = 0,
                selectedColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                useLegacy3DIcon = false,
                iconTone = MadarBadgeTone.NAVY,
                isCompact = isCompact,
                onClick = { onTabSelected(tab) },
            )
        }
    }
}

@Composable
fun StudentBottomBar(
    currentTab: StudentBottomTab,
    unreadNotificationsCount: Int,
    onTabSelected: (StudentBottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barBg = CosmicPalette.Surface
    val barBorder = CosmicPalette.Border
    val activePill = CosmicPalette.Lime
    val activeInk = CosmicPalette.TextOnBright
    val inactiveInk = CosmicPalette.TextPrimary
    val badgePink = CosmicPalette.Pink

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
                horizontal = CosmicDimensions.BottomBarHorizontalPadding,
                vertical = CosmicDimensions.BottomBarVerticalPadding,
            ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_bottom_bar"),
            shape = RoundedCornerShape(CosmicDimensions.PillCorner),
            color = barBg,
            border = androidx.compose.foundation.BorderStroke(1.dp, barBorder),
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompact = maxWidth <= 340.dp || LocalDensity.current.fontScale > 1.15f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = CosmicDimensions.BottomBarVisualHeight)
                        .padding(
                            horizontal = CosmicDimensions.BottomBarInnerHorizontalPadding,
                            vertical = CosmicDimensions.BottomBarInnerVerticalPadding,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    StudentBottomTab.entries.forEach { tab ->
                        val isSelected = tab == currentTab
                        val showBadge = tab == StudentBottomTab.HOME && unreadNotificationsCount > 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(CosmicDimensions.PillCorner))
                                .background(if (isSelected) activePill else Color.Transparent)
                                .clickable(role = Role.Tab, onClick = { onTabSelected(tab) })
                                .padding(
                                    horizontal = if (isCompact) 2.dp else 4.dp,
                                    vertical = CosmicDimensions.BottomBarItemVerticalPadding,
                                )
                                .testTag(tab.testTag)
                                .semantics { this.selected = isSelected },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                if (showBadge) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = CosmicDimensions.BottomBarBadgeHeight)
                                            .clip(RoundedCornerShape(CosmicDimensions.PillCorner))
                                            .background(badgePink)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (unreadNotificationsCount > 9) "\u20669+\u2069" else unreadNotificationsCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                lineHeight = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            ),
                                            color = activeInk,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    Spacer(Modifier.height(1.dp))
                                }
                                Text(
                                    text = tab.label,
                                    style = (if (isCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        lineHeight = 14.sp,
                                    ),
                                    color = if (isSelected) activeInk else inactiveInk,
                                    maxLines = 1,
                                    softWrap = false,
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

@Composable
private fun NavigationBarContainer(
    modifier: Modifier,
    testTag: String,
    content: @Composable RowScope.(isCompact: Boolean) -> Unit,
) {
    val ext = MadarThemeTokens.colors
    val spacing = MadarThemeTokens.spacing
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(MadarRadius.heroCard),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = MadarElevation.bottomBar,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = spacing.space16),
                thickness = spacing.hairlineThickness,
                color = ext.hairline,
            )
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                val isCompact = maxWidth < MadarSizes.compactWidthBreakpoint
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MadarSizes.bottomBarMinHeight)
                        .padding(horizontal = spacing.space4, vertical = spacing.space4),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    content(isCompact)
                }
            }
        }
    }
}

@Composable
private fun RowScope.MadarNavigationItem(
    label: String,
    testTag: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    unreadCount: Int,
    selectedColor: Color,
    indicatorColor: Color,
    useLegacy3DIcon: Boolean,
    iconTone: MadarBadgeTone,
    isCompact: Boolean,
    onClick: () -> Unit,
) {
    val spacing = MadarThemeTokens.spacing
    val pillHorizontalPadding = if (isCompact) spacing.space8 else spacing.space12
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = MadarSizes.bottomBarItemMinHeight)
            .clip(RoundedCornerShape(MadarRadius.navPill))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = spacing.space4 / 2, vertical = spacing.space4)
            .testTag(testTag)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) indicatorColor else Color.Transparent)
                .padding(horizontal = pillHorizontalPadding, vertical = spacing.space4),
            contentAlignment = Alignment.Center,
        ) {
            val icon: @Composable () -> Unit = {
                if (selected && useLegacy3DIcon) {
                    Madar3DIcon(
                        imageVector = selectedIcon,
                        size = if (isCompact) MadarSizes.icon2xl else MadarSizes.iconHero,
                        tone = iconTone,
                        contentDescription = label,
                    )
                } else {
                    Icon(
                        imageVector = if (selected) selectedIcon else unselectedIcon,
                        contentDescription = label,
                        tint = if (selected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(MadarSizes.iconXl),
                    )
                }
            }
            if (unreadCount > 0) {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ) {
                            Text(
                                text = if (unreadCount > 9) "\u20669+\u2069" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    },
                ) {
                    icon()
                }
            } else {
                icon()
            }
        }
        Spacer(Modifier.height(spacing.space4 / 2))
        Text(
            text = label,
            style = if (isCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
