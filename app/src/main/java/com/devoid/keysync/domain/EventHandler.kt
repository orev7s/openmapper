package com.devoid.keysync.domain

import com.devoid.keysync.model.SnapMode
import android.util.Log
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.nativeKeyCode
import com.devoid.keysync.model.AppConfig
import com.devoid.keysync.model.DraggableItem
import com.devoid.keysync.model.DraggableItemType
import com.devoid.keysync.model.EventInjector
import com.devoid.keysync.model.KeyMap
import com.devoid.keysync.model.KeymapType
import com.devoid.keysync.model.MultiModeTouchHandler
import com.devoid.keysync.model.TouchMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow


//class EventHandler(
//    private val eventInjector: EventInjector
//) {
//    private val TAG = "EventHandler"
//    private var items: Map<Set<Int>, KeyMap> = mapOf()//contains key mappings for keycodes
//
//    private var multiModeTouchHandler: MultiModeTouchHandler
//
//    private val pressedKeys =
//        mutableMapOf<Int, Boolean>()
//    private val pointerIds =
//        mutableMapOf<Int, Int?>()//contains bindings for keycodes
//    private val pressedKeysGroup =
//        mutableMapOf<Int, Boolean>()//separate map because groups(like "wasd" ,cancellable) are registered under a const in $pressedKeys
//    private val _shootingModeState =
//        MutableStateFlow<ShootingModeState>(ShootingModeState.Disabled(false))
//    val isShootingMode = _shootingModeState.map { it is ShootingModeState.Enabled }.stateIn(
//        scope = CoroutineScope(Dispatchers.Main),
//        started = SharingStarted.Eagerly,
//        initialValue = false
//    )
//
//
//    var mousePointerPosition = Offset.Zero
//
//    var appConfig = AppConfig.Default
//
//    init {
//        multiModeTouchHandler = TapModeTouchHandler(eventInjector)
//    }
//
//    fun setTouchMode(touchMode: TouchMode) {
//        multiModeTouchHandler = when (touchMode) {
//            TouchMode.TAP -> {
//                TapModeTouchHandler(eventInjector)
//            }
//
//            TouchMode.HOLD -> {
//                HoldModeTouchHandler(eventInjector)
//            }
//
//            TouchMode.MIXED -> {
//                MixedModeTouchHandler(eventInjector)
//            }
//        }
//    }
//
//    fun handleKeyEvent(keyEvent: KeyEvent): Boolean {
//        Log.i(TAG,"key event: $keyEvent")
//        val keyCode = if (isWASD(keyEvent)) KEYCODE_WASD else keyEvent.keyCode
//        if (keyCode == appConfig.shootingModeKeyCode){
//            if (keyEvent.action != MotionEvent.ACTION_DOWN) return true
//            toggleShootingMode(false)
//        }
//        if (pointerIds[keyCode] == null)//no keybinding for $keycode
//            return false
//        when (keyEvent.action) {
//            MotionEvent.ACTION_DOWN -> {
//                val pointerId = pointerIds[keyCode]!!
//                if (keyCode == KEYCODE_WASD) {
//                    if (pressedKeysGroup[keyEvent.keyCode] != true) {
//                        pressedKeys[keyCode] = true
//                        processWasdEvent(keyEvent, pointerId)
//                        pressedKeysGroup[keyEvent.keyCode] = true
//                    }
//                    return true
//                }
//                if (pressedKeys[keyEvent.keyCode] != true) {
//                    pressedKeys[keyCode] = true
//                    processKeyEvent(keyEvent, pointerId)
//                }
//                return true
//            }
//
//            MotionEvent.ACTION_UP -> {
//                if (isWASD(keyEvent)) {
//                    val pointerId = pointerIds[KEYCODE_WASD]!!
//                    pressedKeysGroup[keyEvent.keyCode] = false
//                    processWasdEvent(keyEvent, pointerId)
//                    pressedKeys[KEYCODE_WASD] = false
//                    return true
//                }
//                val pointerId = pointerIds[keyEvent.keyCode]!!
//                processKeyEvent(keyEvent, pointerId)
//                pressedKeys[keyEvent.keyCode] = false
//                return true
//            }
//
//            else -> {
//                return false
//            }
//        }
//    }
//
//
//    private fun processKeyEvent(keyEvent: KeyEvent, pointerId: Int) {
//        if (keyEvent.action == MotionEvent.ACTION_DOWN) {
//            val itemKey = setOf(keyEvent.keyCode)
//            items[itemKey]?.let {
//                if (it.type == KeymapType.CANCELABLE) {
//                    val isPressed = pressedKeysGroup[keyEvent.keyCode] ?: false
//                    val keyMap =
//                        if (isPressed) items[setOf(keyEvent.keyCode, KEYCODE_CANCEL)]!! else it
//                    multiModeTouchHandler.handleTouchEvent(
//                        keyEvent,
//                        isPressed,
//                        pointerId,
//                        keyMap
//                    ).run {
//                        pressedKeysGroup[keyEvent.keyCode] = this
//                    }
//                    toggleShootingMode()
//                    return
//                }
//                eventInjector.injectPointer(pointerId, it.position, it.end!!)
//            }
//        } else if (keyEvent.action == MotionEvent.ACTION_UP) {
//            val itemKey = setOf(keyEvent.keyCode, KEYCODE_CANCEL)
//            items[itemKey]?.let {
//                val isPressed = pressedKeysGroup[keyEvent.keyCode] ?: false
//                multiModeTouchHandler.handleTouchEvent(
//                    keyEvent,
//                    isPressed,
//                    pointerId,
//                    it
//                ).let { shouldToggleShootingMode ->
//                    if (isShootingMode.value == shouldToggleShootingMode) {
//                        pressedKeysGroup[keyEvent.keyCode] = shouldToggleShootingMode
//                        toggleShootingMode()
//                    }
//                }
//            } ?: eventInjector.releasePointer(pointerId)
//        }
//    }
//
//    private fun toggleShootingMode(temp:Boolean=true) {
//        when (_shootingModeState.value) {
//            ShootingModeState.Disabled(temp) -> {
//                _shootingModeState.value = ShootingModeState.Enabled
//                val key = setOf(appConfig.shootingModeKeyCode)
//                val pointerId = pointerIds[appConfig.shootingModeKeyCode]
//                items[key]?.let {
//                    eventInjector.injectPointer(pointerId!!, it.position)
//                }
//            }
//
//            ShootingModeState.Enabled -> {
//                _shootingModeState.value = ShootingModeState.Disabled(temp)
//                val pointerId = pointerIds[appConfig.shootingModeKeyCode]
//                eventInjector.releasePointer(pointerId!!)
//            }
//
//            else -> {}
//        }
//    }
//
//    private fun processWasdEvent(keyEvent: KeyEvent, pointerId: Int) {
//        if (keyEvent.action == MotionEvent.ACTION_DOWN) {
//            val itemKey =
//                getPressedWasdKey()?.let { setOf(it, keyEvent.keyCode) }
//                    ?: setOf(keyEvent.keyCode)
//            items[itemKey]?.let {
//                if (itemKey.size > 1) {
//                    eventInjector.transFormGesture(pointerId, it.position)
//                    return
//                }
//                it.center?.let { center ->
//                    eventInjector.injectGesture(
//                        pointerId,
//                        center,
//                        it.position
//                    )
//                }
//            }
//        } else if (keyEvent.action == MotionEvent.ACTION_UP) {
//            val pressedWASDKey = getPressedWasdKey()
//            pressedWASDKey?.let { keyCode ->//check if other keys(W,A,S,D) are pressed
//                items[setOf(keyCode)]?.let {
//                    eventInjector.transFormGesture(pointerId, it.position)
//                }
//            } ?: eventInjector.releaseGesture(pointerId)
//        }
//    }
//
//    private fun getPressedWasdKey(): Int? {
//        val wasdKeys = listOf(Key.W, Key.A, Key.S, Key.D)
//
//        wasdKeys.forEach { iKey ->
//            if (pressedKeysGroup[iKey.nativeKeyCode] == true) {
//                return iKey.nativeKeyCode
//            }
//        }
//        return null
//    }
//
//    private fun isWASD(keyEvent: KeyEvent): Boolean {
//        return when (keyEvent.keyCode) {
//            Key.W.nativeKeyCode, Key.A.nativeKeyCode, Key.S.nativeKeyCode, Key.D.nativeKeyCode -> {
//                true
//            }
//
//            else -> false
//        }
//    }
//
//    fun handleMouseButton(mouseButton: Int, pressed: Boolean):Boolean {
//        val keyCode = when (mouseButton) {
//            MotionEvent.BUTTON_PRIMARY -> KEYCODE_LMC
//
//            MotionEvent.BUTTON_SECONDARY -> KEYCODE_RMC
//
//            MotionEvent.BUTTON_TERTIARY -> KEYCODE_MMC
//            else -> return false
//        }
//       return when (keyCode) {
//            KEYCODE_LMC, appConfig.fireKeyCode -> {
//                if (!isShootingMode.value) {
//                    simulateNativeClick(KEYCODE_LMC, pressed)
//                    return true
//                }
//                if (KEYCODE_LMC!= appConfig.fireKeyCode) return false
//                val pointerId = pointerIds[KEYCODE_LMC] ?: return false
//                if (pressed) {
//                    val itemKey = setOf(KEYCODE_LMC)
//                    items[itemKey]?.let {
//                        eventInjector.injectPointer(pointerId, it.position, it.end!!)
//                    }
//                } else {
//                    eventInjector.releasePointer(pointerId)
//                }
//                true
//            }
//
//            appConfig.shootingModeKeyCode -> {
//                if (!pressed)
//                    return true
//                toggleShootingMode(false)
//
////                val itemKey = setOf(appConfig.shootingModeKeyCode)
////                if (items[itemKey] == null)
////                    return false
////                val pointerId = pointerIds[appConfig.shootingModeKeyCode]?:return false
////                if (isShootingMode.value) {
////                    eventInjector.releasePointer(pointerId)
////                    _shootingModeState.value = ShootingModeState.Disabled(false)
////                } else {
////                    items[itemKey]?.let {
////                        eventInjector.injectPointer(pointerId, it.position, it.end!!)
////                    }
////                    _shootingModeState.value = ShootingModeState.Enabled
////                }
////                true
//                true
//            }
//
//            KEYCODE_RMC,appConfig.scopeKeyCode -> {
//                if (isShootingMode.value) {
//                    val pointerId = pointerIds[KEYCODE_RMC] ?: return false
//                    if (pressed) {
//                        val itemKey = setOf(KEYCODE_RMC)
//                        items[itemKey]?.let {
//                            eventInjector.injectPointer(pointerId, it.position, it.end!!)
//                        }
//                    } else {
//                        eventInjector.releasePointer(pointerId)
//                    }
//                }
//                true
//            }
//
//           else -> false
//       }
//    }
//
//
//    fun handlePointerMove(position: Offset): Boolean {
//        if (!isShootingMode.value) {
//            val pointerId = pointerIds[KEYCODE_LMC]!!
//            eventInjector.updatePointerPosition(
//                pointerID = pointerId,
//                position
//            )//update the position of visible mouse pressed pointer
//            return true
//        }
//        val pointerId = pointerIds[appConfig.shootingModeKeyCode]
//        pointerId?.let {
//            eventInjector.updatePointerPosition(it, position)
//            return true
//        } ?: return false
//    }
//
//    private fun simulateNativeClick(keyCode: Int, isPressed: Boolean) {
//        val pointerId = pointerIds[keyCode]!!
//        if (isPressed) {
//            eventInjector.injectPointer(pointerId, mousePointerPosition)
//        } else {
//            eventInjector.releasePointer(pointerId)
//        }
//    }
//
//    fun clear() {
//        eventInjector.clear()
//        pressedKeys.clear()
//        pressedKeysGroup.clear()
//        _shootingModeState.value = ShootingModeState.Disabled(false)
//    }
//
//    fun updateKeyMapping(items: List<DraggableItem>) {
//        val map = hashMapOf<Set<Int>, KeyMap>()
//        pointerIds.clear()
//        items.forEach {
//            Log.i(TAG,"adding keymaping for: $it")
//            when (it) {
//                is DraggableItem.WASDGroup -> {
//                    map[setOf(Key.W.nativeKeyCode)] = KeyMap(position = it.w, center = it.center)
//                    map[setOf(Key.A.nativeKeyCode)] = KeyMap(position = it.a, center = it.center)
//                    map[setOf(Key.S.nativeKeyCode)] = KeyMap(position = it.s, center = it.center)
//                    map[setOf(Key.D.nativeKeyCode)] = KeyMap(position = it.d, center = it.center)
//                    val wd = Offset(
//                        x = it.w.x + ((it.d.x - it.w.x) / 2),
//                        y = it.w.y + ((it.d.y - it.w.y) / 2)
//                    )
//                    val wa = Offset(
//                        x = it.w.x - ((it.w.x - it.a.x) / 2),
//                        y = it.w.y + ((it.a.y - it.w.y) / 2)
//                    )
//                    val sd = Offset(
//                        x = it.s.x + ((it.d.x - it.s.x) / 2),
//                        y = it.s.y + ((it.d.y - it.s.y) / 2)
//                    )
//                    val sa = Offset(
//                        x = it.a.x + ((it.s.x - it.a.x) / 2),
//                        y = it.a.y + ((it.s.y - it.a.y) / 2)
//                    )
//                    map[setOf(Key.W.nativeKeyCode, Key.A.nativeKeyCode)] =
//                        KeyMap(position = wa, center = it.center)
//                    map[setOf(Key.W.nativeKeyCode, Key.D.nativeKeyCode)] =
//                        KeyMap(position = wd, center = it.center)
//                    map[setOf(Key.S.nativeKeyCode, Key.D.nativeKeyCode)] =
//                        KeyMap(position = sd, center = it.center)
//                    map[setOf(Key.S.nativeKeyCode, Key.A.nativeKeyCode)] =
//                        KeyMap(position = sa, center = it.center)
//
//                    if (!pointerIds.containsKey(KEYCODE_WASD)) {
//                        pointerIds[KEYCODE_WASD] = pointerIds.size
//                    }
//                }
//
//                is DraggableItem.VariableKey -> {
//                    it.keyCode?.let { keyCode ->
//                        var position =
//                            it.position
//                        val shrinkSize =
//                            it.size / 3f  //shrink the size so that artificial taps can be accurate on circular buttons
//                        val end =
//                            position + Offset(x = it.size - shrinkSize, y = it.size - shrinkSize)
//                        position = Offset(position.x + shrinkSize, position.y + shrinkSize)
//
//                        map[setOf(keyCode)] =
//                            KeyMap(position = position, end = end)
//                        if (!pointerIds.containsKey(keyCode)) {
//                            pointerIds[keyCode] = pointerIds.size
//                        }
//                    }
//                }
//
//                is DraggableItem.FixedKey -> {
//                   val keyCode= when(it.type){
//                        DraggableItemType.SHOOTING_MODE -> appConfig.shootingModeKeyCode
//                        DraggableItemType.FIRE -> appConfig.fireKeyCode
//                        DraggableItemType.SCOPE -> appConfig.scopeKeyCode
//                        else->it.keyCode
//                    }
//                    it.apply {
//                        val shrinkSize =
//                            size / 3f                                     //shrink the size so that artificial taps can be accurate on circular buttons
//                        val end = position + Offset(x = size - shrinkSize, y = size - shrinkSize)
//                        position = Offset(position.x + shrinkSize, position.y + shrinkSize)
//                        map[setOf(keyCode)] =
//                            KeyMap(position = position, end = end)
//                        if (!pointerIds.containsKey(keyCode)) {
//                            pointerIds[keyCode] = pointerIds.size
//                        }
//                    }
//
//                }
//
//                is DraggableItem.CancelableKey -> {
//                    if (it.keyCode == null)
//                        return@forEach
//                    var position =
//                        it.position
//                    var cancelPosition =
//                        it.cancelPosition
//                    val shrinkSize =
//                        it.size / 3f                                     //shrink the size so that artificial taps can be accurate on circular buttons
//                    val end = position + Offset(x = it.size - shrinkSize, y = it.size - shrinkSize)
//                    val cancelEnd =
//                        cancelPosition + Offset(x = it.size - shrinkSize, y = it.size - shrinkSize)
//                    position = Offset(position.x + shrinkSize, position.y + shrinkSize)
//                    cancelPosition =
//                        Offset(cancelPosition.x + shrinkSize, cancelPosition.y + shrinkSize)
//                    map[setOf(it.keyCode!!)] =
//                        KeyMap(type = KeymapType.CANCELABLE, position = position, end = end)
//
//                    map[setOf(it.keyCode!!, KEYCODE_CANCEL)] =
//                        KeyMap(
//                            type = KeymapType.CANCELABLE,
//                            position = cancelPosition,
//                            end = cancelEnd
//                        )
//                    pointerIds[it.keyCode!!] = pointerIds.size
//                }
//            }
//        }
//        if (!pointerIds.containsKey(KEYCODE_LMC)) {
//            pointerIds[KEYCODE_LMC] = pointerIds.size
//        }
//        this.items = map
//    }
//
//}
private const val MASK_W = 1 shl 0
private const val MASK_A = 1 shl 1
private const val MASK_S = 1 shl 2
private const val MASK_D = 1 shl 3

const val KEYCODE_CANCEL = 1 shl 4//cancel button for cancelable components

const val KEYCODE_WASD = 1 shl 5//custom keycode for key groups
const val KEYCODE_LMC = 1 shl 6//mouse left click
const val KEYCODE_RMC = 1 shl 7//mouse right click
const val KEYCODE_MMC = 1 shl 8//mouse middle click
const val KEYCODE_WHEEL_UP = 1 shl 9//mouse wheel up
const val KEYCODE_WHEEL_DOWN = 1 shl 10//mouse wheel down


private fun keyToWasdMask(keyCode: Int): Int = when (keyCode) {
    Key.W.nativeKeyCode -> MASK_W
    Key.A.nativeKeyCode -> MASK_A
    Key.S.nativeKeyCode -> MASK_S
    Key.D.nativeKeyCode -> MASK_D
    else -> 0
}

class EventHandler(
    private val eventInjector: EventInjector
) {

    /* ---------- state ---------- */

    private val keyMap = HashMap<Int, KeyMap>(64)

    private val pressed = BooleanArray(338)
    private val cancelToggle = BooleanArray(338)
    private val pointerIds = IntArray(2048) { -1 }

    private var wasdMask = 0
    private var lastWasdMask = 0

    // pointers of held drag-aim keys: they follow mouse movement while held
    private val dragAimPointers = HashSet<Int>()

    private val keyIdMap = HashMap<Int, Int>(64)
    private var nextKeyId = 0


    @Volatile
    private var shootingMode = false
    private val _shootingModeFlow = MutableStateFlow(false)
    val shootingModeFlow = _shootingModeFlow.asStateFlow()


    var mousePointerPosition = Offset.Zero
    var appConfig = AppConfig.Default

    private var cancelableTouchHandler: MultiModeTouchHandler = MixedModeTouchHandler(eventInjector)
    private var normalTouchHandler: MultiModeTouchHandler = MixedModeTouchHandler(eventInjector)


    /** Called when a drag-aim key is pressed (first one): cursor should jump to the button centre. */
    var onDragAimStart: ((Offset, SnapMode?) -> Unit)? = null

    /** Called when the last drag-aim key is released: cursor should return to where it was. */
    var onDragAimEnd: (() -> Unit)? = null
    val isDragAiming: Boolean get() = dragAimPointers.isNotEmpty()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val wheelActive = HashSet<Int>()
    private val zoneRadius = HashMap<Int, Float>()
    private val zoneCur = HashMap<Int, Offset>()

    private fun startDragAim(pointerId: Int, map: KeyMap) {
        val end = map.end ?: map.position
        val center = Offset((map.position.x + end.x) / 2f, (map.position.y + end.y) / 2f)
        // start the touch at the point of the button closest to the cursor, not its centre,
        // so the cursor only has to move as little as possible
        val start = if (map.startAtCursor) Offset(
            mousePointerPosition.x.coerceIn(minOf(map.position.x, end.x), maxOf(map.position.x, end.x)),
            mousePointerPosition.y.coerceIn(minOf(map.position.y, end.y), maxOf(map.position.y, end.y))
        ) else center
        val wasAiming = dragAimPointers.isNotEmpty()
        eventInjector.injectPointer(pointerId, start)
        dragAimPointers.add(pointerId)
        if (map.zone) {
            zoneRadius[pointerId] = map.zoneRadius
            zoneCur[pointerId] = Offset.Zero
        } else {
            zoneRadius.remove(pointerId)
            zoneCur.remove(pointerId)
        }
        if (!wasAiming) onDragAimStart?.invoke(start, map.snap)
    }

    private fun stopDragAim(pointerId: Int) {
        val removed = dragAimPointers.remove(pointerId)
        zoneRadius.remove(pointerId)
        zoneCur.remove(pointerId)
        eventInjector.releasePointer(pointerId)
        if (removed && dragAimPointers.isEmpty()) onDragAimEnd?.invoke()
    }

    /** Mouse wheel bound to a key: a short tap at the button. */
    fun handleScroll(up: Boolean): Boolean {
        val keyCode = if (up) KEYCODE_WHEEL_UP else KEYCODE_WHEEL_DOWN
        val pointerId = pointerIds[keyCode]
        if (pointerId == -1) return false
        val map = keyMap[keyCode] ?: return false
        if (!wheelActive.add(pointerId)) return true
        val end = map.end ?: map.position
        eventInjector.injectPointer(
            pointerId,
            Offset((map.position.x + end.x) / 2f, (map.position.y + end.y) / 2f)
        )
        mainHandler.postDelayed({
            eventInjector.releasePointer(pointerId)
            wheelActive.remove(pointerId)
        }, appConfig.wheelTapMs.toLong())
        return true
    }

    val hasActiveInput: Boolean get() = wasdMask != 0 || dragAimPointers.isNotEmpty()

    private fun keyId(keyCode: Int): Int =
        keyIdMap.getOrPut(keyCode) { nextKeyId++ }

    /* ---------- touch mode ---------- */

    fun setCancelableTouchMode(mode: TouchMode) {
        cancelableTouchHandler = when (mode) {
            TouchMode.TAP -> CancelableTapModeTouchHandler(eventInjector)
            TouchMode.HOLD -> CancelableHoldModeTouchHandler(eventInjector)
            TouchMode.MIXED -> CancelableMixedModeTouchHandler(eventInjector)
        }
    }
    fun setNormalBtnTouchMode(mode: TouchMode) {
        normalTouchHandler = when (mode) {
            TouchMode.TAP -> TapModeTouchHandler(eventInjector)
            TouchMode.HOLD -> HoldModeTouchHandler(eventInjector)
            TouchMode.MIXED -> MixedModeTouchHandler(eventInjector)
        }
    }



    private fun setShootingMode(enabled: Boolean) {
        if (shootingMode == enabled) return

        shootingMode = enabled
        _shootingModeFlow.value = enabled
    }


    /* ---------- key events ---------- */

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val wasdBit = keyToWasdMask(event.keyCode)
        val pointerIdKey = if (wasdBit != 0) KEYCODE_WASD else event.keyCode

        val pointerId = pointerIds[pointerIdKey]
        if (pointerId == -1 || event.keyCode !in pressed.indices) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (pressed[event.keyCode]) return true
                pressed[event.keyCode] = true

                if (wasdBit != 0) {
                    wasdMask = wasdMask or wasdBit
                    handleWasd(pointerId)
                } else {
                    handleKeyDown(event.keyCode, pointerId)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                pressed[event.keyCode] = false

                if (wasdBit != 0) {
                    wasdMask = wasdMask and wasdBit.inv()
                    handleWasd(pointerId)
                } else {
                    handleKeyUp(event.keyCode, pointerId)
                }
                return true
            }
        }
        return false
    }

    /* ---------- WASD ---------- */

    private fun handleWasd(pointerId: Int) {
        if (wasdMask == 0) {
            eventInjector.releaseGesture(pointerId)
            lastWasdMask = 0
            return
        }

        keyMap[wasdMask]?.let {
            val wasActive = lastWasdMask != 0
//            val isCombo = wasdMask.countOneBits() > 1

            if (wasActive) {
                // gesture already exists → transform
                eventInjector.transFormGesture(pointerId, it.position)
            } else {
                // first key press → inject
                eventInjector.injectGesture(pointerId, it.center!!, it.position)
            }

            lastWasdMask = wasdMask
        }
    }


    /* ---------- normal keys ---------- */

    private fun handleKeyDown(keyCode: Int, pointerId: Int) {
        keyMap[keyCode]?.let {
            if ((it.dragAim || it.zone) && it.type != KeymapType.CANCELABLE) {
                startDragAim(pointerId, it)
                return
            }
            if (keyCode == appConfig.shootingModeKeyCode) {
                toggleShootingMode()
                return
            }
            if (it.type == KeymapType.CANCELABLE) {
                val id = keyId(keyCode)
                cancelToggle[id] = if (cancelToggle[id]){
                    keyMap[keyCode or KEYCODE_CANCEL]?.let {
                        cancelableTouchHandler.handleTouchEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode),cancelToggle[id],pointerId,it)
                    }?:false
                }else{
                    cancelableTouchHandler.handleTouchEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode),cancelToggle[id],pointerId,it)
                }
            } else {
                val id = keyId(keyCode)
                pressed[id]=normalTouchHandler.handleTouchEvent(
                    KeyEvent(KeyEvent.ACTION_DOWN, keyCode),
                    pressed[id],
                    pointerId,
                    it
                )
            }
        }
    }

    private fun handleKeyUp(keyCode: Int, pointerId: Int) {
//        val cancelKey = keyCode or KEYCODE_CANCEL
        val id = keyId(keyCode)
        keyMap[keyCode]?.let {
            if ((it.dragAim || it.zone) && it.type != KeymapType.CANCELABLE) {
                stopDragAim(pointerId)
                return
            }
            if (it.type == KeymapType.CANCELABLE){
                cancelToggle[id] = if (cancelToggle[id]){
                    keyMap[keyCode or KEYCODE_CANCEL]?.let {
                        cancelableTouchHandler.handleTouchEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode),cancelToggle[id],pointerId,it)
                    }?:false
                }else{
                    cancelableTouchHandler.handleTouchEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode),cancelToggle[id],pointerId,it)
                }
                return
            }
            pressed[id] =  normalTouchHandler.handleTouchEvent(
                KeyEvent(KeyEvent.ACTION_UP, keyCode),
                pressed[id],
                pointerId,
                it
            )
        } ?: eventInjector.releasePointer(pointerId)
    }

    /* ---------- mouse ---------- */

    fun handleMouseButton(button: Int, pressed: Boolean): Boolean {
        val keyCode = when (button) {
            MotionEvent.BUTTON_PRIMARY -> KEYCODE_LMC
            MotionEvent.BUTTON_SECONDARY -> KEYCODE_RMC
            MotionEvent.BUTTON_TERTIARY -> KEYCODE_MMC
            else -> return false
        }
        if (keyCode == appConfig.shootingModeKeyCode) {
            if (!pressed) return false
            toggleShootingMode()
            return true
        }
        val pointerId = pointerIds[keyCode]
        if (pointerId == -1) return false

        keyMap[keyCode]?.let { km ->
            if ((km.dragAim || km.zone) && km.type != KeymapType.CANCELABLE) {
                if (pressed) startDragAim(pointerId, km) else stopDragAim(pointerId)
                return true
            }
        }

        if (!shootingMode) {
            simulateNativeClick(pointerId = pointerId, pressed = pressed)
            return true
        }

        keyMap[keyCode]?.let {
            if (pressed)
                eventInjector.injectPointer(pointerId, it.position, it.end!!)
            else
                eventInjector.releasePointer(pointerId)
        }
        return true
    }

    fun handlePointerMove(position: Offset, aimDelta: Offset = position): Boolean {
        if (dragAimPointers.isNotEmpty()) {
            dragAimPointers.toList().forEach { id ->
                val r = zoneRadius[id]
                if (r == null) {
                    eventInjector.updatePointerPosition(id, aimDelta)
                } else {
                    val d = aimDelta * appConfig.zoneSensitivity
                    val cur = zoneCur[id] ?: Offset.Zero
                    var nxt = cur + d
                    val len = nxt.getDistance()
                    if (len > r) nxt = nxt * (r / len)
                    val eff = nxt - cur
                    zoneCur[id] = nxt
                    if (eff != Offset.Zero) eventInjector.updatePointerPosition(id, eff)
                }
            }
            return true
        }
        val pointerId = if (shootingMode)
            pointerIds[appConfig.shootingModeKeyCode]
        else
            pointerIds[KEYCODE_LMC]
        val delta = if (shootingMode) aimDelta else position

        pointerId.takeIf { it != -1 }?.let {
            eventInjector.updatePointerPosition(it, delta)
            return true
        }
        return false
    }

    /* ---------- shooting mode ---------- */

    private fun toggleShootingMode() {
        val newState = !shootingMode
        setShootingMode(newState)

        val key = appConfig.shootingModeKeyCode
        val pointerId = pointerIds[key]

        if (pointerId != -1) {
            if (newState)
                keyMap[key]?.let { eventInjector.injectPointer(pointerId, it.position) }
            else
                eventInjector.releasePointer(pointerId)
        }
    }


    private fun simulateNativeClick(
        pointerId: Int,
        position: Offset = mousePointerPosition,
        pressed: Boolean
    ) {
        if (pressed)
            eventInjector.injectPointer(pointerId, position)
        else
            eventInjector.releasePointer(pointerId)
    }

    /* ---------- mapping ---------- */

    fun updateKeyMapping(items: List<DraggableItem>) {
        // Release anything still held: ids are reallocated below, so old touches would leak.
        if (hasActiveInput || pressed.any { it }) clear()
        keyMap.clear()
        pointerIds.fill(-1)
        var nextPointer = 0

        fun alloc(key: Int) {
            if (pointerIds[key] == -1)
                pointerIds[key] = nextPointer++
        }

        items.forEach { item ->
            when (item) {
                is DraggableItem.WASDGroup -> {
                    keyMap[MASK_W] = KeyMap(position = item.w, center = item.center)
                    keyMap[MASK_A] = KeyMap(position = item.a, center = item.center)
                    keyMap[MASK_S] = KeyMap(position = item.s, center = item.center)
                    keyMap[MASK_D] = KeyMap(position = item.d, center = item.center)
                    val wa = Offset(
                        x = item.w.x - ((item.w.x - item.a.x) / 2),
                        y = item.w.y + ((item.a.y - item.w.y) / 2)
                    )
                    val wd = Offset(
                        x = item.w.x + ((item.d.x - item.w.x) / 2),
                        y = item.w.y + ((item.d.y - item.w.y) / 2)
                    )
                    val sa = Offset(
                        x = item.a.x + ((item.s.x - item.a.x) / 2),
                        y = item.a.y + ((item.s.y - item.a.y) / 2)
                    )
                    val sd = Offset(
                        x = item.s.x + ((item.d.x - item.s.x) / 2),
                        y = item.s.y + ((item.d.y - item.s.y) / 2)
                    )
                    keyMap[MASK_W or MASK_A] = KeyMap(position = wa, center = item.center)
                    keyMap[MASK_W or MASK_D] = KeyMap(position = wd, center = item.center)
                    keyMap[MASK_S or MASK_A] = KeyMap(position = sa, center = item.center)
                    keyMap[MASK_S or MASK_D] = KeyMap(position = sd, center = item.center)

                    alloc(KEYCODE_WASD)
                }

                is DraggableItem.VariableKey -> {
                    val k = item.keyCode ?: return@forEach
                    var position = item.position
                    val shrinkSize =
                        item.size / 3f  //shrink the size so that artificial taps can be accurate on circular buttons
                    val end =
                        position + Offset(x = item.size - shrinkSize, y = item.size - shrinkSize)
                    position = Offset(position.x + shrinkSize, position.y + shrinkSize)

                    keyMap[k] = KeyMap(position = position, end = end, dragAim = item.dragAim, zone = item.zone, zoneRadius = item.zoneRadius, startAtCursor = item.startAtCursor, snap = item.snap)
                    alloc(k)
                }

                is DraggableItem.FixedKey -> {
                    val k = when (item.type) {
                        DraggableItemType.SHOOTING_MODE -> appConfig.shootingModeKeyCode
                        DraggableItemType.FIRE -> appConfig.fireKeyCode
                        DraggableItemType.SCOPE -> appConfig.scopeKeyCode
                        else -> item.keyCode
                    }
                    var position = item.position
                    val shrinkSize =
                        item.size / 3f  //shrink the size so that artificial taps can be accurate on circular buttons
                    val end =
                        position + Offset(x = item.size - shrinkSize, y = item.size - shrinkSize)
                    position = Offset(position.x + shrinkSize, position.y + shrinkSize)
                    keyMap[k] = KeyMap(position = position, end = end)
                    alloc(k)
                }

                is DraggableItem.CancelableKey -> {
                    val k = item.keyCode ?: return@forEach
                    var position =
                        item.position
                    var cancelPosition =
                        item.cancelPosition
                    val shrinkSize =
                        item.size / 3f                                     //shrink the size so that artificial taps can be accurate on circular buttons
                    val end =
                        position + Offset(x = item.size - shrinkSize, y = item.size - shrinkSize)
                    val cancelEnd =
                        cancelPosition + Offset(
                            x = item.size - shrinkSize,
                            y = item.size - shrinkSize
                        )
                    position = Offset(position.x + shrinkSize, position.y + shrinkSize)
                    cancelPosition =
                        Offset(cancelPosition.x + shrinkSize, cancelPosition.y + shrinkSize)
                    keyMap[k] =
                        KeyMap(type = KeymapType.CANCELABLE, position = position, end = end)
                    val cancelKey = k or KEYCODE_CANCEL
                    keyMap[cancelKey] =
                        KeyMap(
                            type = KeymapType.CANCELABLE,
                            position = cancelPosition,
                            end = cancelEnd
                        )
                    alloc(k)
                }
            }
        }

        alloc(KEYCODE_LMC)
    }

    fun clear() {
        eventInjector.clear()
        pressed.fill(false)
        zoneRadius.clear()
        zoneCur.clear()
        if (dragAimPointers.isNotEmpty()) {
            dragAimPointers.clear()
            onDragAimEnd?.invoke()
        }
        wasdMask = 0
        lastWasdMask = 0
        wheelActive.clear()
        cancelToggle.fill(false)
        setShootingMode(false)
    }
}
