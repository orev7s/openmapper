package com.devoid.keysync.domain

import android.view.InputEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import com.devoid.keysync.model.EventManager
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Minimal EventManager so the injector can run without the Android framework. */
private class FakeEventManager : EventManager {
    override suspend fun addPointer(id: Int, x: Float, y: Float): Int = 0
    override suspend fun updatePointer(id: Int, x: Float, y: Float): Boolean = true
    override suspend fun removePointer(id: Int): Int = 0
    override suspend fun createMotionEvent(action: Int, downTime: Long): MotionEvent? = null
    override suspend fun offsetPointer(id: Int, offset: Offset): Boolean = true
    override suspend fun getPointerAction(pointerId: Int, isUp: Boolean): Int =
        if (isUp) MotionEvent.ACTION_UP else MotionEvent.ACTION_DOWN
    override suspend fun getPointerLocation(pointerId: Int): Offset? = Offset.Zero
    override suspend fun clear(): Boolean = true
}

private class TestInjector : EventInjectorImpl(FakeEventManager()) {
    val injected = mutableListOf<InputEvent>()
    override fun inject(event: InputEvent) {
        injected += event
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EventInjectorCloseTest {

    /** close() must be safe to call twice, and later input must not crash on the dead scope/queue. */
    @Test
    fun close_twiceThenInject_doesNotThrow() {
        val injector = TestInjector()
        // register a live animator so close() has something to cancel
        injector.injectGesture(1, Offset(0f, 0f), Offset(100f, 100f))
        injector.close()
        injector.close()
        // after close: queue closed + scope cancelled, none of these may throw
        injector.injectPointer(2, Offset(5f, 5f))
        injector.updatePointerPosition(2, Offset(1f, 1f))
        injector.releaseGesture(2)
        injector.releasePointer(2)
        injector.clear()
        assertTrue(true)
    }
}
