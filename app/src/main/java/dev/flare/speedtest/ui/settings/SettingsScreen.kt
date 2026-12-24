package dev.flare.speedtest.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.flare.speedtest.BuildConfig
import dev.flare.speedtest.R
import dev.flare.speedtest.domain.AppSettings
import dev.flare.speedtest.domain.SpeedUnit
import dev.flare.speedtest.domain.TestPlan
import dev.flare.speedtest.domain.ThemeMode
import dev.flare.speedtest.ui.components.ChoiceOption
import dev.flare.speedtest.ui.components.ConnectedChoice
import dev.flare.speedtest.ui.components.SectionTitle
import dev.flare.speedtest.ui.components.ShapeIcon
import dev.flare.speedtest.ui.components.formatBytes
import dev.flare.speedtest.ui.theme.dynamicColorSupported

private const val SOURCE_URL = "https://github.com/david-x3d/flare"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUnit: (SpeedUnit) -> Unit,
    onSaveMobileData: (Boolean) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onSaveHistory: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showLicenses by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection), horizontalAlignment = Alignment.CenterHorizontally) {
        LargeFlexibleTopAppBar(title = { Text(stringResource(R.string.settings_title)) }, scrollBehavior = scrollBehavior)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 640.dp).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            SectionTitle(stringResource(R.string.section_appearance))
            ChoiceRow(0, 2, Icons.Rounded.Contrast, stringResource(R.string.settings_theme)) {
                ConnectedChoice(
                    listOf(
                        ChoiceOption(ThemeMode.SYSTEM, stringResource(R.string.theme_system)),
                        ChoiceOption(ThemeMode.LIGHT, stringResource(R.string.theme_light), Icons.Rounded.LightMode),
                        ChoiceOption(ThemeMode.DARK, stringResource(R.string.theme_dark), Icons.Rounded.DarkMode),
                    ),
                    settings.themeMode, onTheme,
                )
            }
            SwitchRow(
                1, 2, Icons.Rounded.Palette, stringResource(R.string.settings_dynamic_color),
                stringResource(if (dynamicColorSupported) R.string.settings_dynamic_color_desc else R.string.settings_dynamic_color_unavailable),
                settings.dynamicColor && dynamicColorSupported, onDynamicColor, enabled = dynamicColorSupported,
            )

            SectionTitle(stringResource(R.string.section_test))
            ChoiceRow(0, 5, Icons.Rounded.Straighten, stringResource(R.string.settings_unit)) {
                ConnectedChoice(
                    listOf(
                        ChoiceOption(SpeedUnit.MBIT_PER_SECOND, stringResource(R.string.unit_mbit)),
                        ChoiceOption(SpeedUnit.MBYTE_PER_SECOND, stringResource(R.string.unit_mbyte)),
                    ),
                    settings.unit, onUnit,
                )
            }
            SwitchRow(
                1, 5, Icons.Rounded.DataSaverOn, stringResource(R.string.save_mobile_data),
                stringResource(R.string.save_mobile_data_hint, formatBytes(TestPlan.DataSaver.maxBytes), formatBytes(TestPlan.Standard.maxBytes)),
                settings.saveMobileData, onSaveMobileData,
            )
            SwitchRow(2, 5, Icons.Rounded.History, stringResource(R.string.save_history), stringResource(R.string.save_history_hint), settings.saveHistory, onSaveHistory)
            SwitchRow(3, 5, Icons.Rounded.ScreenLockPortrait, stringResource(R.string.keep_screen_on), stringResource(R.string.keep_screen_on_hint), settings.keepScreenOn, onKeepScreenOn)
            SwitchRow(4, 5, Icons.Rounded.Vibration, stringResource(R.string.haptics), stringResource(R.string.haptics_hint), settings.haptics, onHaptics)

            SectionTitle(stringResource(R.string.section_about))
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(0, 3),
                colors = rowColors(),
                leadingContent = { RowIcon(Icons.Rounded.Info) },
                supportingContent = { Text(stringResource(R.string.about_body)) },
            ) { Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME)) }
            LinkRow(1, 3, Icons.Rounded.Code, stringResource(R.string.about_source), SOURCE_URL.removePrefix("https://"), external = true) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)))
                } catch (_: ActivityNotFoundException) {
                    // No browser installed; the address is readable in the row.
                }
            }
            LinkRow(2, 3, Icons.Rounded.Gavel, stringResource(R.string.about_licenses), stringResource(R.string.about_licenses_hint), external = false) { showLicenses = true }
        }
    }
    if (showLicenses) LicensesDialog { showLicenses = false }
}

@Composable
private fun rowColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

@Composable
private fun RowIcon(icon: ImageVector) =
    ShapeIcon(icon, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)

@Composable
private fun ChoiceRow(index: Int, count: Int, icon: ImageVector, title: String, control: @Composable () -> Unit) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = rowColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { RowIcon(icon) },
        supportingContent = { Column(Modifier.padding(top = 4.dp)) { control() } },
    ) { Text(title) }
}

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
