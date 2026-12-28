package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.YtokStrings
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokPinkBright
import com.example.ui.theme.YtokWhite

enum class YtokTab {
    HOME,
    DISCOVER,
    CREATE,
    LIVE,
    PROFILE,
}

@Composable
fun YtokBottomBar(
    currentTab: YtokTab,
    strings: YtokStrings,
    immersiveDark: Boolean,
    onSelectTab: (YtokTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (immersiveDark) YtokObsidian.copy(alpha = 0.94f) else MaterialTheme.colorScheme.surface
    val activeColor = if (immersiveDark) YtokWhite else MaterialTheme.colorScheme.primary
    val inactiveColor = if (immersiveDark) YtokWhite.copy(alpha = 0.56f) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = bgColor,
        tonalElevation = if (immersiveDark) 0.dp else 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            BottomTabItem(
                label = strings.navHome,
                icon = if (currentTab == YtokTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                selected = currentTab == YtokTab.HOME,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                testTag = "nav_home",
                onClick = { onSelectTab(YtokTab.HOME) },
            )
            BottomTabItem(
                label = strings.navDiscover,
                icon = if (currentTab == YtokTab.DISCOVER) Icons.Rounded.Explore else Icons.Outlined.Explore,
                selected = currentTab == YtokTab.DISCOVER,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                testTag = "nav_discover",
                onClick = { onSelectTab(YtokTab.DISCOVER) },
            )
            // Signature Ytok Pink Create (+) button
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .width(56.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(YtokTab.CREATE) }
                    .testTag("nav_create"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(YtokPinkBright, YtokPink)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.navCreate,
                        tint = YtokWhite,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            BottomTabItem(
                label = strings.navLive,
                icon = if (currentTab == YtokTab.LIVE) Icons.Rounded.LiveTv else Icons.Outlined.LiveTv,
                selected = currentTab == YtokTab.LIVE,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                testTag = "nav_live",
                onClick = { onSelectTab(YtokTab.LIVE) },
            )
            BottomTabItem(
                label = strings.navProfile,
                icon = if (currentTab == YtokTab.PROFILE) Icons.Rounded.Person else Icons.Outlined.PersonOutline,
                selected = currentTab == YtokTab.PROFILE,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                testTag = "nav_profile",
                onClick = { onSelectTab(YtokTab.PROFILE) },
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val tint = if (selected) activeColor else inactiveColor
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
fun YtokNavRail(
    currentTab: YtokTab,
    strings: YtokStrings,
    onSelectTab: (YtokTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            YtokLogoMark(size = 40.dp, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        },
        modifier = modifier,
    ) {
        val items = listOf(
            Triple(YtokTab.HOME, strings.navHome, if (currentTab == YtokTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home),
            Triple(YtokTab.DISCOVER, strings.navDiscover, if (currentTab == YtokTab.DISCOVER) Icons.Rounded.Explore else Icons.Outlined.Explore),
            Triple(YtokTab.CREATE, strings.navCreate, Icons.Rounded.Add),
            Triple(YtokTab.LIVE, strings.navLive, if (currentTab == YtokTab.LIVE) Icons.Rounded.LiveTv else Icons.Outlined.LiveTv),
            Triple(YtokTab.PROFILE, strings.navProfile, if (currentTab == YtokTab.PROFILE) Icons.Rounded.Person else Icons.Outlined.PersonOutline),
        )
        items.forEach { (tab, label, icon) ->
            NavigationRailItem(
                selected = currentTab == tab,
                onClick = { onSelectTab(tab) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}
