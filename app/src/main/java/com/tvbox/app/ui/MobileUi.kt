package com.tvbox.app.ui

import android.content.pm.ActivityInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.ui.theme.TvColors

internal val TvBoxUiState.useMobileLayout: Boolean
    get() = appSettingsLoaded && appSettings.deviceMode == DeviceMode.Mobile

// Playback owns its orientation while the player is on screen.
internal fun TvBoxUiState.browseOrientation(): Int? = when {
    screen == TvScreen.Live || screen == TvScreen.Player -> null
    screen == TvScreen.PlatformLive && platformLiveDestination == PlatformLiveDestination.Player -> null
    !useMobileLayout -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
}

internal enum class MobileDestination(val label: String, val icon: String) {
    Home("首页", "M3 10l9-7 9 7v11h-6v-6H9v6H3Z"),
    Search("搜索", "M17 10.5a6.5 6.5 0 1 1-13 0 6.5 6.5 0 1 1 13 0ZM15.5 15.5l4.5 4.5"),
    Television("电视", "M3 5h18v13H3ZM12 18v3m-5 0h10"),
    Live("直播", "M12 14v7m-3-2h6M12 10a2 2 0 1 1 0 4 2 2 0 1 1 0-4ZM7.8 7.8a6 6 0 0 0 0 8.4m8.4-8.4a6 6 0 0 1 0 8.4M5 5a10 10 0 0 0 0 14m14-14a10 10 0 0 1 0 14"),
    Settings("设置", "M3 6h4m4 0h10M3 12h10m4 0h4M3 18h4m4 0h10M11 6a2 2 0 1 1-4 0 2 2 0 1 1 4 0Zm6 6a2 2 0 1 1-4 0 2 2 0 1 1 4 0Zm-6 6a2 2 0 1 1-4 0 2 2 0 1 1 4 0Z"),
}

internal val TvBoxUiState.mobileDestination: MobileDestination?
    get() = if (!useMobileLayout) null else when (screen) {
        TvScreen.Home -> MobileDestination.Home
        TvScreen.Search, TvScreen.AiRecommend -> MobileDestination.Search
        TvScreen.PlatformLive -> MobileDestination.Live.takeUnless { platformLiveDestination == PlatformLiveDestination.Player }
        TvScreen.Settings -> MobileDestination.Settings
        else -> null
    }

@Composable
internal fun MobileNavigationBar(current: MobileDestination, actions: TvBoxViewModel) {
    Column(Modifier.fillMaxWidth().background(TvColors.Surface)) {
        HorizontalDivider(color = TvColors.Border)
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            MobileDestination.entries.forEach { destination ->
                val selected = current == destination
                val tint = if (selected) TvColors.AccentStrong else TvColors.TextSecondary
                Column(
                    Modifier.weight(1f).heightIn(min = 58.dp)
                        .selectable(selected, role = Role.Tab, onClick = {
                            if (!selected) when (destination) {
                                MobileDestination.Home -> actions.openHome()
                                MobileDestination.Search -> actions.openSearch()
                                MobileDestination.Television -> actions.openLive()
                                MobileDestination.Live -> actions.openPlatformLive()
                                MobileDestination.Settings -> actions.openSettings()
                            }
                        }).padding(horizontal = 2.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    MobileGlyph(destination.icon, tint, 23.dp)
                    Text(destination.label, color = tint, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun MobilePageHeading(title: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        action()
    }
}

@Composable
internal fun MobileUnderlineTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.heightIn(min = 46.dp).selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    ) {
        Text(label, color = if (selected) TvColors.AccentStrong else TvColors.TextSecondary,
            style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(24.dp, 2.dp).background(if (selected) TvColors.Accent else Color.Transparent))
    }
}

@Composable
internal fun MobileGlyph(pathData: String, tint: Color, size: Dp = 22.dp) {
    val path = remember(pathData) { PathParser().parsePathString(pathData).toPath() }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
            drawPath(path, tint, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
