package com.devoid.keysync.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devoid.keysync.model.AppConfig
import com.devoid.keysync.model.InputBackendType
import com.devoid.keysync.model.SnapMode
import com.devoid.keysync.model.ThemePreference
import com.devoid.keysync.model.TouchMode
import com.devoid.keysync.util.capitalizeFirst
import com.devoid.keysync.util.keyCodeToString
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    appConfig: AppConfig = AppConfig.Default,
    onSave: (AppConfig) -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onNavigateAbout: () -> Unit = {}
) {
    var newConfig by rememberSaveable(
        stateSaver = Saver<AppConfig, String>(
            save = { kotlinx.serialization.json.Json.encodeToString(AppConfig.serializer(), it) },
            restore = { kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(AppConfig.serializer(), it) }
        )
    ) { mutableStateOf(appConfig) }
    val def = AppConfig.Default
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        modifier = Modifier.padding(end = 12.dp),
                        enabled = newConfig != appConfig,
                        onClick = { onSave(newConfig) }
                    ) { Text("Save") }
                }
            )
        }
    ) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection("Input method", "Choose how OpenMapper sends touches. Nothing is detected automatically.") {
                ChoiceRow(
                    title = "Backend",
                    desc = "Root needs su access. Shizuku must be running.",
                    options = listOf(InputBackendType.ROOT, InputBackendType.SHIZUKU),
                    selected = newConfig.inputBackend,
                    label = { if (it == InputBackendType.ROOT) "Root" else "Shizuku" }
                ) { newConfig = newConfig.copy(inputBackend = it) }
            }

            SettingsSection("Sensitivity", "Fine tune how fast the cursor and aiming move.") {
                SliderRow("Cursor speed", "Speed of the on-screen mouse pointer", newConfig.mouseSensitivity, 0.1f..4f, def.mouseSensitivity) {
                    newConfig = newConfig.copy(mouseSensitivity = it)
                }
                RowDivider()
                SliderRow("Aim speed", "Speed while aiming (shooting mode and AIM keys)", newConfig.aimSensitivity, 0.1f..4f, def.aimSensitivity) {
                    newConfig = newConfig.copy(aimSensitivity = it)
                }
                RowDivider()
                SliderRow("Vertical ratio", "Vertical aim speed relative to horizontal", newConfig.aimYRatio, 0.25f..2f, def.aimYRatio) {
                    newConfig = newConfig.copy(aimYRatio = it)
                }
                RowDivider()
                SliderRow("Zone speed", "Extra multiplier while inside a ZONE key", newConfig.zoneSensitivity, 0.1f..3f, def.zoneSensitivity) {
                    newConfig = newConfig.copy(zoneSensitivity = it)
                }
                RowDivider()
                ToggleRow("Invert vertical aim", "Moving the mouse up aims down", newConfig.invertAimY) {
                    newConfig = newConfig.copy(invertAimY = it)
                }
            }

            SettingsSection("Aim & zone", "What the cursor does when an AIM or ZONE key is held.") {
                ChoiceRow(
                    title = "Cursor snapping",
                    desc = "Snap the cursor onto the button while the key is held",
                    options = SnapMode.entries,
                    selected = newConfig.snapMode,
                    label = {
                        when (it) {
                            SnapMode.NONE -> "Don't snap"
                            SnapMode.SNAP_RETURN -> "Snap & return"
                            SnapMode.SNAP_STAY -> "Snap & stay"
                        }
                    }
                ) { newConfig = newConfig.copy(snapMode = it) }
                RowDivider()
                SliderRow(
                    "Wheel tap length", "How long a mouse-wheel key presses the button",
                    newConfig.wheelTapMs.toFloat(), 20f..250f, def.wheelTapMs.toFloat(),
                    format = { "${it.roundToInt()} ms" }
                ) { newConfig = newConfig.copy(wheelTapMs = it.roundToInt()) }
            }

            SettingsSection("Key bindings", "Click a field, then press the key you want.") {
                KeyConfigTextField(title = "Toggle shooting mode", value = newConfig.shootingModeKeyCode.keyCodeToString()) {
                    newConfig = newConfig.copy(shootingModeKeyCode = it.nativeKeyEvent.keyCode)
                    true
                }
                RowDivider()
                KeyConfigTextField(title = "Fire", value = newConfig.fireKeyCode.keyCodeToString()) {
                    newConfig = newConfig.copy(fireKeyCode = it.nativeKeyEvent.keyCode)
                    true
                }
                RowDivider()
                KeyConfigTextField(title = "Scope", value = newConfig.scopeKeyCode.keyCodeToString()) {
                    newConfig = newConfig.copy(scopeKeyCode = it.nativeKeyEvent.keyCode)
                    true
                }
            }

            SettingsSection("Touch behaviour") {
                ChoiceRow(
                    title = "Cancelable buttons",
                    desc = "Touch behaviour for cancelable buttons",
                    options = TouchMode.entries,
                    selected = newConfig.cancellableTouchMode,
                    label = { it.name.capitalizeFirst() }
                ) { newConfig = newConfig.copy(cancellableTouchMode = it) }
                RowDivider()
                ChoiceRow(
                    title = "Normal buttons",
                    desc = "Touch behaviour for all other buttons",
                    options = TouchMode.entries,
                    selected = newConfig.normalBtnTouchMode,
                    label = { it.name.capitalizeFirst() }
                ) { newConfig = newConfig.copy(normalBtnTouchMode = it) }
            }

            SettingsSection("Overlay") {
                SliderRow("Button size", "Default size of overlay buttons", newConfig.buttonScale, 0.4f..2f, def.buttonScale) {
                    newConfig = newConfig.copy(buttonScale = it)
                }
                RowDivider()
                ToggleRow("Close overlay when leaving the game", "Needs Usage Access permission", newConfig.autoCloseOverlay) {
                    newConfig = newConfig.copy(autoCloseOverlay = it)
                }
                RowDivider()
                ToggleRow("Delete data on remove", "Delete key mapping for removed apps", newConfig.deleteDataOnRemove) {
                    newConfig = newConfig.copy(deleteDataOnRemove = it)
                }
            }

            SettingsSection("Appearance") {
                ChoiceRow(
                    title = "Theme",
                    desc = "Set theme preference for this app",
                    options = ThemePreference.entries,
                    selected = newConfig.themePreference,
                    label = { it.name.replace('_', ' ').capitalizeFirst() }
                ) { newConfig = newConfig.copy(themePreference = it) }
            }

            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { newConfig = AppConfig.Default.copy(inputBackend = newConfig.inputBackend) }
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Text("Reset to defaults", modifier = Modifier.padding(start = 12.dp), fontWeight = FontWeight.SemiBold)
            }
            FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = onNavigateAbout) {
                Icon(Icons.Rounded.Info, contentDescription = null)
                Text("About", modifier = Modifier.padding(start = 12.dp), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(Modifier.padding(vertical = 4.dp)) { content() }
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun RowTitle(title: String, desc: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
        if (desc != null) {
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ToggleRow(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowTitle(title, desc, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    title: String,
    desc: String?,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    default: Float,
    format: (Float) -> String = { "%.2fx".format(it) },
    onChange: (Float) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowTitle(title, desc, Modifier.weight(1f))
            if (value != default) {
                TextButton(onClick = { onChange(default) }) { Text("Reset") }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    format(value),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(
    title: String,
    desc: String?,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RowTitle(title, desc)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(label(option)) }
                )
            }
        }
    }
}

@Composable
fun KeyConfigTextField(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    onKeyEvent: (KeyEvent) -> Boolean
) {
    val focusRequester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .clickable { focusRequester.requestFocus() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Text(
            modifier = Modifier
                .border(
                    BorderStroke(
                        if (hasFocus) 2.dp else 1.dp,
                        if (hasFocus) Color.Cyan else MaterialTheme.colorScheme.outline
                    ),
                    RoundedCornerShape(12.dp)
                )
                .padding(vertical = 8.dp, horizontal = 16.dp)
                .focusRequester(focusRequester)
                .onKeyEvent { onKeyEvent(it) }
                .onFocusChanged { hasFocus = it.isFocused }
                .focusable(),
            text = if (hasFocus) "Press a key…" else value,
            style = MaterialTheme.typography.labelLarge,
            color = LocalContentColor.current
        )
    }
}
