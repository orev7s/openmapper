package com.devoid.keysync.ui.overlay

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.devoid.keysync.domain.KEYCODE_LMC
import com.devoid.keysync.domain.KEYCODE_MMC
import com.devoid.keysync.domain.KEYCODE_RMC
import com.devoid.keysync.domain.KEYCODE_WHEEL_DOWN
import com.devoid.keysync.domain.KEYCODE_WHEEL_UP

/**
 * While [isFocused] is true, a real mouse button press (left only when pressed on the circle itself,
 * right/middle anywhere) or a wheel scroll on this element is captured as the key binding.
 */
fun Modifier.captureMouseKey(
    isFocused: () -> Boolean,
    onCaptured: (Int) -> Unit
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            if (change.type != PointerType.Mouse || !isFocused()) continue
            when (event.type) {
                PointerEventType.Press -> {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val onCircle = (change.position - center).getDistance() <= 20.dp.toPx()
                    val code = when {
                        event.buttons.isSecondaryPressed -> KEYCODE_RMC
                        event.buttons.isTertiaryPressed -> KEYCODE_MMC
                        event.buttons.isPrimaryPressed && onCircle -> KEYCODE_LMC
                        else -> null
                    }
                    if (code != null) {
                        onCaptured(code)
                        event.changes.forEach { it.consume() }
                    }
                }

                PointerEventType.Scroll -> {
                    val dy = change.scrollDelta.y
                    if (dy != 0f) {
                        onCaptured(if (dy < 0f) KEYCODE_WHEEL_UP else KEYCODE_WHEEL_DOWN)
                        event.changes.forEach { it.consume() }
                    }
                }

                else -> {}
            }
        }
    }
}
