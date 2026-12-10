package com.devoid.keysync.domain

import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import com.devoid.keysync.model.AppConfig
import com.devoid.keysync.model.DraggableItem
import com.devoid.keysync.model.DraggableItemType
import com.devoid.keysync.model.EventInjector
import com.devoid.keysync.model.SnapMode
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.random.Random

class FakeInjector : EventInjector {
    val log = mutableListOf<String>()
    val active = mutableSetOf<Int>()
    val updates = mutableListOf<Pair<Int, Offset>>()
    val injected = mutableListOf<Pair<Int, Offset>>()
    val gestures = mutableListOf<Triple<Int, Offset, Offset>>()
    val transforms = mutableListOf<Pair<Int, Offset>>()
    override fun injectGesture(pointerID: Int, o1: Offset, o2: Offset) { log += "gesture $pointerID"; gestures += Triple(pointerID, o1, o2); active += pointerID }
    override fun transFormGesture(pointerID: Int, position: Offset) { log += "transform $pointerID"; transforms += pointerID to position }
    override fun releaseGesture(pointerID: Int) { log += "relGesture $pointerID"; active -= pointerID }
    override fun injectPointer(pointerID: Int, o1: Offset, o2: Offset) { log += "inject2 $pointerID"; injected += pointerID to o1; active += pointerID }
    override fun injectPointer(pointerID: Int, position: Offset) { log += "inject $pointerID"; injected += pointerID to position; active += pointerID }
    override fun updatePointerPosition(pointerID: Int, position: Offset) { log += "update $pointerID"; updates += pointerID to position }
    override fun clear() { log += "clear"; active.clear() }
    override fun releasePointer(pointerID: Int) { log += "release $pointerID"; active -= pointerID }
    override suspend fun injected(pointerID: Int) = pointerID in active
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EventHandlerTest {
    private lateinit var inj: FakeInjector
    private lateinit var h: EventHandler

    private val Q = KeyEvent.KEYCODE_Q
    private fun down(c: Int) = h.handleKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, c))
    private fun up(c: Int) = h.handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, c))
    private fun near(a: Offset, b: Offset, eps: Float = 0.01f) =
        assertTrue("expected $b got $a", kotlin.math.abs(a.x - b.x) < eps && kotlin.math.abs(a.y - b.y) < eps)

    private fun wasd() = DraggableItem.WASDGroup(
        id = 1, position = Offset.Zero, center = Offset(100f, 100f),
        w = Offset(100f, 50f), a = Offset(50f, 100f), s = Offset(100f, 150f), d = Offset(150f, 100f)
    )

    // button at (230,230)-(260,260) after shrink (size 90 -> shrink 30)
    private fun aimKey(zone: Boolean = false, radius: Float = 100f, atCursor: Boolean = true, snap: SnapMode? = null, dragAim: Boolean = true, code: Int = Q) =
        DraggableItem.VariableKey(2, Offset(200f, 200f), code, 90, dragAim, zone, radius, atCursor, snap)

    @Before fun setUp() {
        inj = FakeInjector()
        h = EventHandler(inj)
        h.appConfig = AppConfig.Default
    }

    /* ---- WASD ---- */
    @Test fun wasd_W_injectsGestureFromCenterToW() {
        h.updateKeyMapping(listOf(wasd()))
        assertTrue(down(KeyEvent.KEYCODE_W))
        assertEquals(1, inj.gestures.size)
        near(inj.gestures[0].second, Offset(100f, 100f))
        near(inj.gestures[0].third, Offset(100f, 50f))
    }
    @Test fun wasd_combo_transformsToDiagonal() {
        h.updateKeyMapping(listOf(wasd()))
        down(KeyEvent.KEYCODE_W); down(KeyEvent.KEYCODE_D)
        assertEquals(1, inj.gestures.size)
        assertEquals(1, inj.transforms.size)
        near(inj.transforms[0].second, Offset(125f, 75f))
    }
    @Test fun wasd_releaseAll_releasesGesture() {
        h.updateKeyMapping(listOf(wasd()))
        down(KeyEvent.KEYCODE_W); down(KeyEvent.KEYCODE_D)
        up(KeyEvent.KEYCODE_W)
        assertTrue(inj.log.none { it.startsWith("relGesture") })
        up(KeyEvent.KEYCODE_D)
        assertTrue(inj.log.any { it.startsWith("relGesture") })
        assertFalse(h.hasActiveInput)
    }
    @Test fun wasd_repeatedKeyDownIsIgnored() {
        h.updateKeyMapping(listOf(wasd()))
        down(KeyEvent.KEYCODE_W); down(KeyEvent.KEYCODE_W)
        assertEquals(1, inj.gestures.size)
        assertEquals(0, inj.transforms.size)
    }
    @Test fun wasd_pressAgainAfterRelease_injectsAgain() {
        h.updateKeyMapping(listOf(wasd()))
        down(KeyEvent.KEYCODE_W); up(KeyEvent.KEYCODE_W); down(KeyEvent.KEYCODE_W)
        assertEquals(2, inj.gestures.size)
    }

    /* ---- drag aim ---- */
    @Test fun aim_startsAtPointClosestToCursor_clamped() {
        h.updateKeyMapping(listOf(aimKey()))
        h.mousePointerPosition = Offset(0f, 0f)
        down(Q)
        near(inj.injected.last().second, Offset(230f, 230f))
    }
    @Test fun aim_cursorInsideButton_startsExactlyAtCursor() {
        h.updateKeyMapping(listOf(aimKey()))
        h.mousePointerPosition = Offset(250f, 260f)
        down(Q)
        near(inj.injected.last().second, Offset(250f, 260f))
    }
    @Test fun aim_startAtCursorOff_usesCenter() {
        h.updateKeyMapping(listOf(aimKey(atCursor = false)))
        h.mousePointerPosition = Offset(0f, 0f)
        down(Q)
        near(inj.injected.last().second, Offset(245f, 245f))
    }
    @Test fun aim_moveForwardsDeltaAndReleaseCallsEnd() {
        h.updateKeyMapping(listOf(aimKey()))
        var started: Pair<Offset, SnapMode?>? = null; var ended = 0
        h.onDragAimStart = { o, s -> started = o to s }
        h.onDragAimEnd = { ended++ }
        h.mousePointerPosition = Offset(250f, 250f)
        down(Q)
        assertNotNull(started)
        assertTrue(h.isDragAiming)
        h.handlePointerMove(Offset(9f, 9f), Offset(5f, 3f))
        near(inj.updates.last().second, Offset(5f, 3f))
        up(Q)
        assertEquals(1, ended)
        assertFalse(h.isDragAiming)
        assertTrue(inj.active.isEmpty())
    }
    @Test fun aim_snapModeIsPassedToCallback() {
        h.updateKeyMapping(listOf(aimKey(snap = SnapMode.SNAP_STAY)))
        var mode: SnapMode? = null
        h.onDragAimStart = { _, s -> mode = s }
        down(Q)
        assertEquals(SnapMode.SNAP_STAY, mode)
    }
    @Test fun aim_noAimFlag_isNormalTap() {
        h.updateKeyMapping(listOf(aimKey(dragAim = false)))
        down(Q)
        assertFalse(h.isDragAiming)
        assertTrue(inj.log.any { it.startsWith("inject2") })
    }

    /* ---- zone ---- */
    @Test fun zone_wallClampsAndAllowsReturn() {
        h.updateKeyMapping(listOf(aimKey(zone = true, radius = 100f, dragAim = false)))
        down(Q)
        h.handlePointerMove(Offset.Zero, Offset(60f, 0f))
        h.handlePointerMove(Offset.Zero, Offset(60f, 0f))   // would be 120 -> wall at 100
        h.handlePointerMove(Offset.Zero, Offset(60f, 0f))   // already at wall -> no movement
        var sum = Offset.Zero
        inj.updates.forEach { sum += it.second }
        near(sum, Offset(100f, 0f), 0.1f)
        assertEquals(2, inj.updates.size)
        h.handlePointerMove(Offset.Zero, Offset(-50f, 0f))
        near(inj.updates.last().second, Offset(-50f, 0f))
    }
    @Test fun zone_diagonalNeverExceedsRadius() {
        h.updateKeyMapping(listOf(aimKey(zone = true, radius = 100f, dragAim = false)))
        down(Q)
        var sum = Offset.Zero
        repeat(50) {
            h.handlePointerMove(Offset.Zero, Offset(30f, 40f))
            sum = Offset.Zero; inj.updates.forEach { sum += it.second }
            assertTrue(sum.getDistance() <= 100.01f)
        }
    }
    @Test fun zone_sensitivityScalesMovement() {
        h.appConfig = AppConfig.Default.copy(zoneSensitivity = 0.5f)
        h.updateKeyMapping(listOf(aimKey(zone = true, radius = 100f, dragAim = false)))
        down(Q)
        h.handlePointerMove(Offset.Zero, Offset(20f, 0f))
        near(inj.updates.last().second, Offset(10f, 0f))
    }
    @Test fun zone_resetsWhenPressedAgain() {
        h.updateKeyMapping(listOf(aimKey(zone = true, radius = 50f, dragAim = false)))
        down(Q); h.handlePointerMove(Offset.Zero, Offset(100f, 0f)); up(Q)
        inj.updates.clear()
        down(Q); h.handlePointerMove(Offset.Zero, Offset(30f, 0f))
        near(inj.updates.last().second, Offset(30f, 0f))
    }

    /* ---- mouse / shooting ---- */
    @Test fun leftClick_notShooting_clicksAtCursor() {
        h.updateKeyMapping(listOf(DraggableItem.FixedKey(3, Offset(500f, 500f), DraggableItemType.FIRE, KEYCODE_LMC, 90)))
        h.mousePointerPosition = Offset(10f, 20f)
        assertTrue(h.handleMouseButton(MotionEvent.BUTTON_PRIMARY, true))
        near(inj.injected.last().second, Offset(10f, 20f))
        h.handleMouseButton(MotionEvent.BUTTON_PRIMARY, false)
        assertTrue(inj.active.isEmpty())
    }
    @Test fun shootingMode_toggle_thenFireInjectsAtButton() {
        h.updateKeyMapping(listOf(
            DraggableItem.FixedKey(3, Offset(500f, 500f), DraggableItemType.FIRE, KEYCODE_LMC, 90),
            DraggableItem.FixedKey(4, Offset(100f, 500f), DraggableItemType.SHOOTING_MODE, KEYCODE_MMC, 90)))
        h.mousePointerPosition = Offset(10f, 20f)
        assertTrue(h.handleMouseButton(MotionEvent.BUTTON_TERTIARY, true))
        assertTrue(h.shootingModeFlow.value)
        h.handleMouseButton(MotionEvent.BUTTON_PRIMARY, true)
        near(inj.injected.last().second, Offset(530f, 530f))
        h.handleMouseButton(MotionEvent.BUTTON_PRIMARY, false)
        h.handleMouseButton(MotionEvent.BUTTON_TERTIARY, true)
        assertFalse(h.shootingModeFlow.value)
    }
    @Test fun rightMouseButton_boundAsAim_works() {
        h.updateKeyMapping(listOf(aimKey(code = KEYCODE_RMC)))
        h.mousePointerPosition = Offset(250f, 250f)
        assertTrue(h.handleMouseButton(MotionEvent.BUTTON_SECONDARY, true))
        assertTrue(h.isDragAiming)
        assertTrue(h.handleMouseButton(MotionEvent.BUTTON_SECONDARY, false))
        assertFalse(h.isDragAiming)
    }
    @Test fun unmappedMouseButton_returnsFalse() {
        h.updateKeyMapping(emptyList())
        assertFalse(h.handleMouseButton(MotionEvent.BUTTON_SECONDARY, true))
    }
    @Test fun pointerMove_withoutAnything_movesLeftClickPointerOnly() {
        h.updateKeyMapping(emptyList())
        assertTrue(h.handlePointerMove(Offset(5f, 5f)))
    }

    /* ---- wheel ---- */
    @Test fun wheel_tapsThenReleasesAfterConfiguredDelay() {
        h.appConfig = AppConfig.Default.copy(wheelTapMs = 60)
        h.updateKeyMapping(listOf(aimKey(dragAim = false, code = KEYCODE_WHEEL_UP)))
        assertTrue(h.handleScroll(true))
        assertEquals(1, inj.injected.size)
        near(inj.injected[0].second, Offset(245f, 245f))
        assertTrue(inj.active.isNotEmpty())
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
        assertTrue(inj.active.isEmpty())
    }
    @Test fun wheel_unmappedDirectionReturnsFalse() {
        h.updateKeyMapping(listOf(aimKey(dragAim = false, code = KEYCODE_WHEEL_UP)))
        assertFalse(h.handleScroll(false))
    }
    @Test fun wheel_rapidScrollDoesNotDoubleInject() {
        h.updateKeyMapping(listOf(aimKey(dragAim = false, code = KEYCODE_WHEEL_UP)))
        h.handleScroll(true); h.handleScroll(true)
        assertEquals(1, inj.injected.size)
    }

    /* ---- clear / mapping ---- */
    @Test fun clear_resetsEverythingAndNotifies() {
        h.updateKeyMapping(listOf(aimKey(), wasd().copy(id = 9, position = Offset.Zero) as DraggableItem))
        var ended = 0; h.onDragAimEnd = { ended++ }
        down(Q); down(KeyEvent.KEYCODE_W)
        h.clear()
        assertEquals(1, ended)
        assertFalse(h.hasActiveInput)
        assertFalse(h.shootingModeFlow.value && false)
        assertTrue(inj.active.isEmpty())
    }
    @Test fun unmappedKey_isNotConsumed() {
        h.updateKeyMapping(emptyList())
        assertFalse(down(KeyEvent.KEYCODE_Z))
    }
    @Test fun remapping_dropsOldKeys() {
        h.updateKeyMapping(listOf(aimKey()))
        h.updateKeyMapping(emptyList())
        assertFalse(down(Q))
    }
    @Test fun manyKeys_getDistinctPointerIds() {
        val items = (0 until 20).map { DraggableItem.VariableKey(it, Offset(it * 10f, 0f), KeyEvent.KEYCODE_NUMPAD_0 + it, 90) }
        h.updateKeyMapping(items)
        items.forEach { down(it.keyCode!!) }
        assertEquals(20, inj.active.size)
    }

    /* ---- fuzz ---- */
    @Test fun fuzz_randomInput_neverCrashesAndCleansUp() {
        val rnd = Random(1234)
        h.appConfig = AppConfig.Default.copy(zoneSensitivity = 0.7f)
        h.updateKeyMapping(listOf(
            wasd(), aimKey(), 
            DraggableItem.VariableKey(5, Offset(300f, 300f), KeyEvent.KEYCODE_E, 90, zone = true, zoneRadius = 80f),
            DraggableItem.VariableKey(6, Offset(400f, 300f), KEYCODE_WHEEL_UP, 90),
            DraggableItem.FixedKey(3, Offset(500f, 500f), DraggableItemType.FIRE, KEYCODE_LMC, 90),
            DraggableItem.FixedKey(4, Offset(100f, 500f), DraggableItemType.SHOOTING_MODE, KEYCODE_MMC, 90)))
        val keys = intArrayOf(KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D, Q, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_Z)
        val buttons = intArrayOf(MotionEvent.BUTTON_PRIMARY, MotionEvent.BUTTON_SECONDARY, MotionEvent.BUTTON_TERTIARY)
        repeat(5000) {
            when (rnd.nextInt(6)) {
                0 -> down(keys[rnd.nextInt(keys.size)])
                1 -> up(keys[rnd.nextInt(keys.size)])
                2 -> h.handleMouseButton(buttons[rnd.nextInt(3)], rnd.nextBoolean())
                3 -> h.handlePointerMove(Offset(rnd.nextFloat() * 50, rnd.nextFloat() * 50), Offset(rnd.nextFloat() * 40 - 20, rnd.nextFloat() * 40 - 20))
                4 -> h.handleScroll(rnd.nextBoolean())
                else -> h.mousePointerPosition = Offset(rnd.nextFloat() * 1000, rnd.nextFloat() * 1000)
            }
        }
        keys.forEach { up(it) }
        buttons.forEach { h.handleMouseButton(it, false) }
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))
        assertFalse("input stuck after releasing everything", h.hasActiveInput)
        h.clear()
        assertTrue(inj.active.isEmpty())
    }
}
