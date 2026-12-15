package com.example.core.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FamilyRestroom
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.MadarThemeTokens

enum class MadarBottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("home", "الرئيسية", Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    CHILDREN("children", "الأبناء", Icons.Rounded.FamilyRestroom, Icons.Outlined.FamilyRestroom, "nav_tab_children"),
    SCHEDULE("schedule", "الجدول", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_tab_schedule"),
    MESSAGES("messaging", "الرسائل", Icons.Rounded.ChatBubbleOutline, Icons.Outlined.ChatBubbleOutline, "nav_tab_messages"),
    NOTIFICATIONS("notifications", "الإشعارات", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_tab_notifications"),
    ACCOUNT("account", "حسابي", Icons.Rounded.Person, Icons.Outlined.Person, "nav_tab_account"),
}

enum class StudentBottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("student_home", "الرئيسية", Icons.Rounded.Home, Icons.Outlined.Home, "student_nav_home"),
    TEACHERS("student_teachers", "مدرسوني", Icons.Rounded.School, Icons.Outlined.School, "student_nav_teachers"),
    SCHEDULE("student_schedule", "الجدول", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "student_nav_schedule"),
    MESSAGES("student_messaging", "الرسائل", Icons.Rounded.ChatBubbleOutline, Icons.Outlined.ChatBubbleOutline, "student_nav_messages"),
    NOTIFICATIONS("student_notifications", "الإشعارات", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "student_nav_notifications"),
    ACCOUNT("student_account", "حسابي", Icons.Rounded.Person, Icons.Outlined.Person, "student_nav_account"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MadarTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBackClick: () -> Unit = {},
    centered: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val ext = MadarThemeTokens.colors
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
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = navIcon,
                actions = actions,
                colors = colors,
            )
        } else {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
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
        HorizontalDivider(thickness = 1.dp, color = ext.hairline)
    }
}

@Composable
fun MadarBottomBar(
    currentTab: MadarBottomTab,
    unreadNotificationsCount: Int,
    onTabSelected: (MadarBottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = MadarThemeTokens.colors
    Column(modifier = modifier.testTag("parent_bottom_bar")) {
        HorizontalDivider(thickness = 1.dp, color = ext.hairline)
        NavigationBar(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .border(1.dp, ext.hairline, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 18.dp, bottomEnd = 18.dp)),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 5.dp,
            windowInsets = WindowInsets.navigationBars,
        ) {
            MadarBottomTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {
                            testTag = tab.testTag
                            contentDescription = tab.label
                            role = Role.Tab
                            this.selected = selected
                            onClick(label = tab.label) {
                                onTabSelected(tab)
                                true
                            }
                        },
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        NavigationBarItem(
                    selected = selected,
                    onClick = { onTabSelected(tab) },
                    modifier = Modifier.weight(1f),
                    icon = {
                        val iconVec = if (selected) tab.selectedIcon else tab.unselectedIcon
                        if (tab == MadarBottomTab.NOTIFICATIONS && unreadNotificationsCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ) {
                                        Text(
                                            text = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                },
                            ) {
                                if (selected) {
                                    Madar3DIcon(
                                        imageVector = iconVec,
                                        size = 30.dp,
                                        tone = MadarBadgeTone.NAVY,
                                        contentDescription = tab.label,
                                    )
                                } else {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                            }
                        } else {
                            if (selected) {
                                    Madar3DIcon(
                                        imageVector = iconVec,
                                        size = 30.dp,
                                        tone = MadarBadgeTone.NAVY,
                                        contentDescription = tab.label,
                                    )
                                } else {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                        }
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
                    }
                }
            }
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
    val ext = MadarThemeTokens.colors
    Column(modifier = modifier.testTag("student_bottom_bar")) {
        HorizontalDivider(thickness = 1.dp, color = ext.hairline)
        NavigationBar(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .border(1.dp, ext.hairline, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 18.dp, bottomEnd = 18.dp)),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 5.dp,
            windowInsets = WindowInsets.navigationBars,
        ) {
            StudentBottomTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {
                            testTag = tab.testTag
                            contentDescription = tab.label
                            role = Role.Tab
                            this.selected = selected
                            onClick(label = tab.label) {
                                onTabSelected(tab)
                                true
                            }
                        },
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        NavigationBarItem(
                    selected = selected,
                    onClick = { onTabSelected(tab) },
                    modifier = Modifier.weight(1f),
                    icon = {
                        val iconVec = if (selected) tab.selectedIcon else tab.unselectedIcon
                        if (tab == StudentBottomTab.NOTIFICATIONS && unreadNotificationsCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ) {
                                        Text(
                                            text = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                },
                            ) {
                                if (selected) {
                                    Madar3DIcon(
                                        imageVector = iconVec,
                                        size = 30.dp,
                                        tone = MadarBadgeTone.POSITIVE,
                                        contentDescription = tab.label,
                                    )
                                } else {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                            }
                        } else {
                            if (selected) {
                                    Madar3DIcon(
                                        imageVector = iconVec,
                                        size = 30.dp,
                                        tone = MadarBadgeTone.POSITIVE,
                                        contentDescription = tab.label,
                                    )
                                } else {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                        }
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
                    }
                }
            }
        }
    }
}
