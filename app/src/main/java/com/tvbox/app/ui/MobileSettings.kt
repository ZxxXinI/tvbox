package com.tvbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvbox.app.BuildConfig
import com.tvbox.app.domain.DeviceMode
import com.tvbox.app.ui.theme.TvColors

internal enum class MobileSettingsPage(val label: String, val category: SettingsCategory) {
    Appearance("设备与外观", SettingsCategory.Appearance),
    Playback("播放", SettingsCategory.Playback),
    Video("视频接口", SettingsCategory.Video),
    Television("电视源", SettingsCategory.Television),
    Ai("大模型", SettingsCategory.Ai),
    Update("更新", SettingsCategory.About),
    About("关于", SettingsCategory.About),
    Feedback("问题反馈", SettingsCategory.Feedback),
}

@Composable
internal fun MobileSettingsIndex(
    mode: DeviceMode, onDevice: () -> Unit, onOpen: (MobileSettingsPage) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        MobilePageHeading("设置")
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 7.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val shape = RoundedCornerShape(11.dp)
            Box(Modifier.clip(shape).background(TvColors.SurfaceRaised)) {
                MobileSettingsEntry("设备模式", "M7 3h10v18H7Zm4 15h2", mode.displayName, onDevice, accentValue = true)
            }
            MobileSettingsGroup("体验", listOf(MobileSettingsPage.Appearance, MobileSettingsPage.Playback), onOpen)
            MobileSettingsGroup("内容与服务", listOf(MobileSettingsPage.Video, MobileSettingsPage.Television, MobileSettingsPage.Ai), onOpen)
            MobileSettingsGroup(
                "系统", listOf(MobileSettingsPage.Update, MobileSettingsPage.About, MobileSettingsPage.Feedback), onOpen,
            )
        }
    }
}

@Composable
private fun MobileSettingsGroup(title: String, pages: List<MobileSettingsPage>, onOpen: (MobileSettingsPage) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, Modifier.padding(start = 3.dp), style = MaterialTheme.typography.labelLarge, color = TvColors.TextSecondary)
        Column(Modifier.clip(RoundedCornerShape(11.dp)).background(TvColors.Surface)) {
            pages.forEachIndexed { index, page ->
                if (index != 0) SettingsDivider()
                val icon = if (page == MobileSettingsPage.Update) "M20 7v5h-5M4 17v-5h5M5 9a7.5 7.5 0 0 1 12-4l3 4M4 15l3 4a7.5 7.5 0 0 0 12-4"
                else page.category.iconPath
                MobileSettingsEntry(page.label, icon, if (page == MobileSettingsPage.Update) "v${BuildConfig.VERSION_NAME}" else "",
                    onClick = { onOpen(page) })
            }
        }
    }
}

@Composable
private fun MobileSettingsEntry(title: String, icon: String, value: String, onClick: () -> Unit, accentValue: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        MobileGlyph(icon, TvColors.TextSecondary)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
        if (value.isNotBlank()) Text(value, color = if (accentValue) TvColors.AccentStrong else TvColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        Text("›", color = TvColors.TextSecondary)
    }
}

@Composable
internal fun MobileSettingsDetail(
    title: String,
    onBack: () -> Unit,
    scrollContent: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        MobilePageHeading(title) { TextButton(onClick = onBack) { Text("返回") } }
        key(title) {
            val scroll = if (scrollContent) Modifier.verticalScroll(rememberScrollState()) else Modifier
            val fillPanel = if (scrollContent) Modifier else Modifier.fillMaxSize()
            Column(Modifier.weight(1f).fillMaxWidth().then(scroll).padding(top = 8.dp, bottom = 20.dp)) {
                Column(fillPanel.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(TvColors.Surface)
                    .padding(horizontal = 4.dp, vertical = 6.dp)) {
                    CompositionLocalProvider(LocalSettingsPanelCompact provides false) { content() }
                }
            }
        }
    }
}
