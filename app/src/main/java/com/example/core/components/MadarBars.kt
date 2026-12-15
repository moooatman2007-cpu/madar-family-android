package com.example.core.components

import androidx.compose.foundation.border
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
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
    NOTIFICATIONS("notifications", "الإشعارات", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_tab_notifications"),
    // Keep family messaging as a first-class destination in the merged release navigation.
    MESSAGES("messaging", "الرسائل", Icons.Rounded.ChatBubbleOutline, Icons.Outlined.ChatBubbleOutline, "nav_tab_messages"),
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
    NOTIFICATIONS("student_notifications", "الإشعارات", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "student_nav_notifications"),
    // Students keep their own messaging destination, separate from the parent conversation list.
    MESSAGES("student_messaging", "الرسائل", Icons.Rounded.ChatBubbleOutline, Icons.Outlined.ChatBubbleOutline, "student_nav_messages"),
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
    NavigationBarContainer(
        modifier = modifier,
        testTag = "parent_bottom_bar",
    ) {
        MadarBottomTab.entries.forEach { tab ->
            MadarNavigationItem(
                label = tab.label,
                testTag = tab.testTag,
                selected = tab == currentTab,
                selectedIcon = tab.selectedIcon,
                unselectedIcon = tab.unselectedIcon,
                unreadCount = if (tab == MadarBottomTab.NOTIFICATIONS) unreadNotificationsCount else 0,
                selectedColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                iconTone = MadarBadgeTone.NAVY,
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
    NavigationBarContainer(
        modifier = modifier,
        testTag = "student_bottom_bar",
    ) {
        StudentBottomTab.entries.forEach { tab ->
            MadarNavigationItem(
                label = tab.label,
                testTag = tab.testTag,
                selected = tab == currentTab,
                selectedIcon = tab.selectedIcon,
                unselectedIcon = tab.unselectedIcon,
                unreadCount = if (tab == StudentBottomTab.NOTIFICATIONS) unreadNotificationsCount else 0,
                selectedColor = MaterialTheme.colorScheme.secondary,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTone = MadarBadgeTone.POSITIVE,
                onClick = { onTabSelected(tab) },
            )
        }
    }
}

@Composable
private fun NavigationBarContainer(
    modifier: Modifier,
    testTag: String,
    content: @Composable RowScope.() -> Unit,
) {
    val ext = MadarThemeTokens.colors
    Column(modifier = modifier.testTag(testTag)) {
        HorizontalDivider(thickness = 1.dp, color = ext.hairline)
        NavigationBar(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .border(1.dp, ext.hairline, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 18.dp, bottomEnd = 18.dp)),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 5.dp,
            windowInsets = WindowInsets.navigationBars,
            content = content,
        )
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
    selectedColor: androidx.compose.ui.graphics.Color,
    indicatorColor: androidx.compose.ui.graphics.Color,
    iconTone: MadarBadgeTone,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .testTag(testTag)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) indicatorColor else androidx.compose.ui.graphics.Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            val icon: @Composable () -> Unit = {
                if (selected) {
                    Madar3DIcon(
                        imageVector = selectedIcon,
                        size = 30.dp,
                        tone = iconTone,
                        contentDescription = label,
                    )
                } else {
                    Icon(
                        imageVector = unselectedIcon,
                        contentDescription = label,
                        modifier = Modifier.size(23.dp),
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
                                text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
