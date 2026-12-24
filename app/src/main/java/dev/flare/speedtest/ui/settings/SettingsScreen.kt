package dev.flare.speedtest.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.BuildConfig
import androidx.core.net.toUri
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.domain.ColorTheme
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.TestPlan
import dev.flare.speedtest.domain.ThemeMode
import dev.flare.speedtest.ui.components.ChoiceOption
import dev.flare.speedtest.ui.components.ConnectedChoice
import dev.flare.speedtest.ui.components.SectionTitle
import dev.flare.speedtest.ui.components.ShapeIcon
import dev.flare.speedtest.ui.components.StageButton
import dev.flare.speedtest.ui.components.SystemBars
import dev.flare.speedtest.ui.components.formatBytes
import dev.flare.speedtest.ui.test.asText
import dev.flare.speedtest.ui.theme.BigStyle
import dev.flare.speedtest.ui.theme.Flare
import dev.flare.speedtest.ui.theme.Stage
import dev.flare.speedtest.ui.theme.resolve
import dev.flare.speedtest.ui.theme.wallpaperColorsSupported

private const val SOURCE_URL = "https://github.com/david-x3d/flare"

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUnit: (SpeedUnit) -> Unit,
    onSaveMobileData: (Boolean) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onColorTheme: (ColorTheme) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onSaveHistory: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showLicenses by remember { mutableStateOf(false) }
    val stage = Flare.palette.run { stage(download) }
    SystemBars(stage.back, MaterialTheme.colorScheme.surface)

    // Opaque, or the start screen shows through while this page slides in.
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(stage.back)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StageButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), stage.shade, stage.front, onClick = onBack)
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLargeEmphasized, color = stage.front, modifier = Modifier.padding(start = 12.dp).semantics { heading() })
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().background(stage.back, RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp)).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                contentAlignment = Alignment.TopCenter,
            ) { ColorThemes(settings.colorTheme, onColorTheme, stage, Modifier.widthIn(max = 608.dp)) }
        Column(
            Modifier.widthIn(max = 640.dp).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            SectionTitle(stringResource(R.string.settings_theme))
            ConnectedChoice(
                listOf(
                    ChoiceOption(ThemeMode.SYSTEM, stringResource(R.string.theme_system)),
                    ChoiceOption(ThemeMode.LIGHT, stringResource(R.string.theme_light), Icons.Rounded.LightMode),
                    ChoiceOption(ThemeMode.DARK, stringResource(R.string.theme_dark), Icons.Rounded.DarkMode),
                ),
                settings.themeMode, onTheme,
            )
            SectionTitle(stringResource(R.string.settings_unit))
            ConnectedChoice(
                listOf(
                    ChoiceOption(SpeedUnit.MBIT_PER_SECOND, stringResource(R.string.unit_mbit)),
                    ChoiceOption(SpeedUnit.MBYTE_PER_SECOND, stringResource(R.string.unit_mbyte)),
                ),
                settings.unit, onUnit,
            )

            SectionTitle(stringResource(R.string.section_test))
            SwitchRow(
                0, 4, Icons.Rounded.DataSaverOn, stringResource(R.string.save_mobile_data),
                stringResource(R.string.save_mobile_data_hint, formatBytes(TestPlan.DataSaver.maxBytes), formatBytes(TestPlan.Standard.maxBytes)),
                settings.saveMobileData, onSaveMobileData,
            )
            SwitchRow(1, 4, Icons.Rounded.History, stringResource(R.string.save_history), stringResource(R.string.save_history_hint), settings.saveHistory, onSaveHistory)
            SwitchRow(2, 4, Icons.Rounded.ScreenLockPortrait, stringResource(R.string.keep_screen_on), stringResource(R.string.keep_screen_on_hint), settings.keepScreenOn, onKeepScreenOn)
            SwitchRow(3, 4, Icons.Rounded.Vibration, stringResource(R.string.haptics), stringResource(R.string.haptics_hint), settings.haptics, onHaptics)

            SectionTitle(stringResource(R.string.section_about))
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(0, 3),
                colors = rowColors(),
                leadingContent = { RowIcon(Icons.Rounded.Info) },
                supportingContent = { Text(stringResource(R.string.about_body)) },
            ) { Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME)) }
            LinkRow(1, 3, Icons.Rounded.Code, stringResource(R.string.about_source), SOURCE_URL.removePrefix("https://"), external = true) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, SOURCE_URL.toUri()))
                } catch (_: ActivityNotFoundException) {
                    // No browser installed; the address is readable in the row.
                }
            }
            LinkRow(2, 3, Icons.Rounded.Gavel, stringResource(R.string.about_licenses), stringResource(R.string.about_licenses_hint), external = false) { showLicenses = true }
        }
        }
    }
    if (showLicenses) LicensesDialog { showLicenses = false }
}

/** Every colour scheme as a small picture of itself. */
@Composable
private fun ColorThemes(selected: ColorTheme, onSelect: (ColorTheme) -> Unit, stage: Stage, modifier: Modifier) {
    val themes = ColorTheme.entries.filter { it != ColorTheme.WALLPAPER || wallpaperColorsSupported }
    Column(modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.settings_colors), style = BigStyle.copy(fontSize = 34.dp.asText(), lineHeight = 38.dp.asText()), color = stage.front, modifier = Modifier.semantics { heading() })
        val columns = if (LocalDensity.current.fontScale > 1.15f) 3 else 4
        themes.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { ThemeTile(it, it == selected, { onSelect(it) }, stage, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ThemeTile(theme: ColorTheme, selected: Boolean, onClick: () -> Unit, stage: Stage, modifier: Modifier) {
    val swatch = theme.resolve()
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val pick by animateFloatAsState(if (selected) 1f else 0f, spec, label = "pick")
    Column(
        modifier.clip(RoundedCornerShape(24.dp, 24.dp, 6.dp, 6.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // The outline keeps the tile visible on a background of its own colour.
        Column(
            Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(24.dp)).border(if (selected) 4.dp else 1.5.dp, stage.front.copy(alpha = if (selected) 1f else 0.35f), RoundedCornerShape(24.dp)),
        ) {
            Box(Modifier.fillMaxWidth().weight(1.9f).background(swatch.download.fill), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(34.dp).graphicsLayer {
                        rotationZ = 90f * pick
                        scaleX = 1f + 0.18f * pick
                        scaleY = 1f + 0.18f * pick
                    }.background(swatch.download.ink, MaterialShapes.Cookie9Sided.toShape()),
                )
                if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = swatch.download.fill, modifier = Modifier.size(22.dp))
            }
            Row(Modifier.fillMaxWidth().weight(1f)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(swatch.upload.fill))
                Box(Modifier.weight(1f).fillMaxHeight().background(swatch.ping.fill))
            }
        }
        Text(stringResource(theme.label()), style = MaterialTheme.typography.labelMedium, color = stage.front, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
    }
}

private fun ColorTheme.label() = when (this) {
    ColorTheme.LIME -> R.string.colors_lime
    ColorTheme.OCEAN -> R.string.colors_ocean
    ColorTheme.BERRY -> R.string.colors_berry
    ColorTheme.LAVENDER -> R.string.colors_lavender
    ColorTheme.SUN -> R.string.colors_sun
    ColorTheme.EMBER -> R.string.colors_ember
    ColorTheme.MONO -> R.string.colors_mono
    ColorTheme.WALLPAPER -> R.string.colors_wallpaper
}

@Composable
private fun rowColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

@Composable
private fun RowIcon(icon: ImageVector) =
    ShapeIcon(icon, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)

@Composable
private fun SwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    hint: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onChange,
        // The switch shows the state; the row itself keeps its look.
        shapes = shapes.copy(selectedShape = shapes.shape),
        enabled = enabled,
        colors = ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceContainer,
            disabledContainerColor = colors.surfaceContainer,
            selectedContainerColor = colors.surfaceContainer,
            selectedContentColor = colors.onSurface,
            selectedSupportingContentColor = colors.onSurfaceVariant,
        ),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { RowIcon(icon) },
        supportingContent = { Text(hint) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = if (!checked) null else {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                },
            )
        },
    ) { Text(title) }
}

@Composable
private fun LinkRow(index: Int, count: Int, icon: ImageVector, title: String, hint: String, external: Boolean, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = rowColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { RowIcon(icon) },
        supportingContent = { Text(hint) },
        trailingContent = if (!external) null else {
            { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp)) }
        },
    ) { Text(title) }
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val fontLicense = remember { context.assets.open("licenses/google-sans-flex-OFL.txt").bufferedReader().use { it.readText() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_licenses)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.licenses_libraries), style = MaterialTheme.typography.bodyMedium)
                Text("Google Sans Flex", style = MaterialTheme.typography.titleMedium)
                Text(fontLicense, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
