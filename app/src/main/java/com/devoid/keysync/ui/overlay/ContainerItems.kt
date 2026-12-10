package com.devoid.keysync.ui.overlay

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.Popup
import com.devoid.keysync.model.SnapMode
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.devoid.keysync.R


@Composable
fun CircularTextField(
    value: String,
    borderColor: Color = MaterialTheme.colorScheme.secondary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(50.dp)
            .clip(CircleShape)
            .border(width = 1.dp, color = borderColor, CircleShape)
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))

    ) {
        Text(
            value,
            modifier = Modifier
                .wrapContentSize()
                .padding(4.dp)
                .align(Alignment.Center), style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.inverseSurface,
            )
        )
    }
}

@Composable
fun RemoveButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(20.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Remove",
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun IconKey(
    modifier: Modifier = Modifier.alpha(0.0f),
    background:Color=MaterialTheme.colorScheme.surface,
    borderColor: Color,
    onClick: (() -> Unit)?,
    removable: Boolean = true,
    onRemove: () -> Unit,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(50.dp), contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .border(1.dp, borderColor, CircleShape)
                .background(background.copy(alpha = 0.5f))
                .clickable (enabled = onClick!=null, onClick = onClick?:{}),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        if (removable) {
            RemoveButton(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(24.dp, -24.dp), onClick = onRemove
            )
        }
    }
}

@Composable
fun BagMapKey(
    modifier: Modifier = Modifier.padding(8.dp),
    borderColor: Color = MaterialTheme.colorScheme.primary,
    text: String = "ads",
    onClick: (() -> Unit)?,
    onRemove: () -> Unit
) {
    IconKey(modifier = modifier, borderColor = borderColor, onClick = onClick, onRemove = onRemove) {
        Image(
            modifier = Modifier
                .alpha(0.6f)
                .fillMaxSize()
                .padding(2.dp),
            painter = painterResource(R.drawable.bag),
            contentDescription = "pointer",
            colorFilter = ColorFilter.tint(borderColor)
        )
        Text(
            text = text,
            color = MaterialTheme.colorScheme.inverseSurface
        )
    }
}

@Composable
fun CancelKey(
    modifier: Modifier = Modifier.padding(8.dp),
    borderColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    IconKey(modifier = modifier, removable = false, onRemove = {}, onClick = onClick, borderColor = borderColor) {
        Image(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            painter = painterResource(R.drawable.cancel),
            contentDescription = "pointer",
            colorFilter = ColorFilter.tint(borderColor)
        )
    }
}

@Composable
fun MousePointer(
    modifier: Modifier = Modifier.padding(8.dp),
    borderColor: Color = MaterialTheme.colorScheme.primary,
    onRemove: () -> Unit
) {
    IconKey(modifier=modifier,borderColor = borderColor, onClick = null, onRemove = onRemove, icon = {
        Image(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            painter = painterResource(R.drawable.move),
            contentDescription = "pointer",
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.secondary)
        )
    })
}

@Composable
fun FireKey(
    modifier: Modifier = Modifier.padding(8.dp),
    borderColor: Color = MaterialTheme.colorScheme.primary,
    onRemove: () -> Unit
) {

    IconKey(modifier=modifier, borderColor = borderColor, onClick = null, onRemove = onRemove) {
        Image(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            painter = painterResource(R.drawable.bullet),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
            contentDescription = "fire"
        )
    }

}

@Composable
fun WASDKeysGroup(
    modifier: Modifier = Modifier,
    onRemove: () -> Unit,
    onPanIconDrag: (Offset) -> Unit
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
                .background(Color.Black.copy(alpha = 0.1f))
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
            ) {
                CircularTextField("W", onClick = {})
                Spacer(modifier = Modifier.size(22.dp))
                CircularTextField("S", onClick = {})
            }
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
            ) {
                CircularTextField("A", onClick = {})
                Spacer(modifier = Modifier.size(22.dp))
                CircularTextField("D", onClick = {})
            }

        }
        RemoveButton(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(56.dp, (-56).dp), onClick = onRemove
        )
        IconButton(
            onClick = {}, modifier = Modifier
                .align(Alignment.Center)
                .offset(56.dp, 56.dp)
                .size(16.dp)
                .rotate(-90f)
                .pointerInput("wasd") {
                    detectDragGestures { change, dragAmount ->
                        onPanIconDrag(dragAmount)
                    }
                }
        ) {
            Icon(
                painter = painterResource(R.drawable.pan_zoom),
                contentDescription = "Scale",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
fun KeyCircular(
    modifier: Modifier = Modifier,
    value: String,
    borderColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    dragAim: Boolean = false,
    onToggleDragAim: (() -> Unit)? = null,
    zone: Boolean = false,
    onToggleZone: (() -> Unit)? = null,
    startAtCursor: Boolean = true,
    onToggleStartAtCursor: (() -> Unit)? = null,
    snap: SnapMode? = null,
    onSnapChange: ((SnapMode?) -> Unit)? = null,
    gearDx: Dp = (-24).dp,
    gearDy: Dp = (-24).dp,
) {
    val menuOpen = remember { mutableStateOf(false) }
    val menuPositionProvider = remember {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val below = anchorBounds.bottom + popupContentSize.height <= windowSize.height
                val y = if (below) anchorBounds.bottom else anchorBounds.top - popupContentSize.height
                val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                return IntOffset(x, y.coerceAtLeast(0))
            }
        }
    }
    Column {
        Box(modifier = modifier.padding(8.dp)) {
            CircularTextField(value = value, borderColor, onClick = onClick)
            if (onToggleDragAim != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(gearDx, gearDy)
                        .clip(CircleShape)
                        .background(
                            if (menuOpen.value) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                        )
                        .clickable { menuOpen.value = !menuOpen.value }
                        .padding(5.dp)
                ) {
                    Text(
                        "\u2699",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (menuOpen.value) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
            RemoveButton(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(24.dp, -24.dp), onClick = onRemove
            )
        }
        if (menuOpen.value && onToggleDragAim != null) {
            Popup(
                popupPositionProvider = menuPositionProvider,
                onDismissRequest = { menuOpen.value = false },
                properties = androidx.compose.ui.window.PopupProperties(dismissOnClickOutside = true)
            ) {
            Column(
                modifier = Modifier
                    .width(200.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.93f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                KeyOptionRow("Aim (drag)", dragAim, onToggleDragAim)
                if (onToggleZone != null) KeyOptionRow("Zone (wall)", zone, onToggleZone)
                if (onToggleStartAtCursor != null) KeyOptionRow("Start at cursor", startAtCursor, onToggleStartAtCursor)
                if (onSnapChange != null) {
                    Text(
                        "Cursor snap",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf<Pair<SnapMode?, String>>(
                            null to "Auto",
                            SnapMode.NONE to "Off",
                            SnapMode.SNAP_RETURN to "Back",
                            SnapMode.SNAP_STAY to "Stay"
                        ).forEach { (opt, label) ->
                            Text(
                                label,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (snap == opt) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { onSnapChange(opt) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (snap == opt) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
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
private fun KeyOptionRow(label: String, checked: Boolean, onChange: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = { onChange() }, modifier = Modifier.scale(0.7f))
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewCancelKEy() {
    CancelKey(){}
}

@Preview(showBackground = true)
@Composable
private fun PreviewBagMap() {
    BagMapKey(onRemove = {}, onClick = {})
}

@Preview(showBackground = true)
@Composable
private fun PreviewMousePointer() {
    MousePointer() {}
}

@Preview(showBackground = true)
@Composable
private fun PreviewFireKey() {
    FireKey() {}
}

@Preview(showBackground = true)
@Composable
private fun WASDKeysGroupPreview() {
    MaterialTheme {
        WASDKeysGroup(onRemove = {}, onPanIconDrag = {})
    }
}

@Preview(showBackground = true)
@Composable
fun KeyPreview() {
    var text = remember { mutableStateOf("?") }
    MaterialTheme {
        KeyCircular(
            value = text.value,
            onRemove = {

            }, onClick = {}
        )
    }
}
