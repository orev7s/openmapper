package com.devoid.keysync.service

import android.annotation.SuppressLint
import kotlinx.coroutines.cancel
import android.content.Context
import android.content.res.Resources
import android.os.Build
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.ui.geometry.Offset
import androidx.core.view.WindowInsetsCompat
import androidx.datastore.preferences.core.Preferences
import com.devoid.keysync.data.local.DataStoreManager
import com.devoid.keysync.model.AppConfig
import com.devoid.keysync.model.SnapMode
import com.devoid.keysync.model.DraggableItem
import com.devoid.keysync.model.DraggableItemType
import com.devoid.keysync.domain.EventHandler
import com.devoid.keysync.data.external.ShizukuSystemServerAPi
import com.devoid.keysync.data.external.RootInputApi
import com.devoid.keysync.data.external.InputBackend
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

class FloatingWindowStateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStoreManager: DataStoreManager
) {

    val scope = CoroutineScope(Dispatchers.Main +SupervisorJob())

    private val shizukuSystemServerAPi by lazy { ShizukuSystemServerAPi() }
    private var rootApi: RootInputApi? = null
    private val eventHandler: EventHandler by lazy {
        if (InputBackend.rootGranted) RootInputApi(context).also { rootApi = it }.getEventHandler()
        else shizukuSystemServerAPi.getEventHandler()
    }
    val windowManager: WindowManager by lazy { context.getSystemService(WindowManager::class.java) }
    private val displayMetrics = context.resources.displayMetrics

    val pointerSensitivity = MutableStateFlow(0.5f)
    val overlayOpacity = MutableStateFlow(0.5f)

    private var buttonConfigKey :Preferences.Key<String>? = null

    private val _appConfig =MutableStateFlow(AppConfig.Default)
    val keysConfig = _appConfig.asStateFlow()

    private val sensitivityMult get() = pointerSensitivity.value * 2f

    private val _isBubbleExpanded = MutableStateFlow(false)
    val isBubbleExpanded = _isBubbleExpanded.asStateFlow()

    private val _mousePointerOffset =
        MutableStateFlow(Offset(displayMetrics.widthPixels / 2f, displayMetrics.heightPixels / 2f))
    val pointerOffset = _mousePointerOffset.asStateFlow()

    private val _containerItems = MutableStateFlow(listOf<DraggableItem>())
    val containerItems = _containerItems.asStateFlow()

    private val _isShootingMode = MutableStateFlow(false)
    val isShootingMode = _isShootingMode.asStateFlow()
    init {
        // Touch the backend (may spawn `su`) off the main thread.
        scope.launch(kotlinx.coroutines.Dispatchers.Default) {
            eventHandler.shootingModeFlow.collect { _isShootingMode.value = it }
        }
    }

    private var cursorBeforeAim: Offset? = null
    private var activeSnap: SnapMode = SnapMode.NONE

    init {
        eventHandler.onDragAimStart = { target, keySnap ->
            activeSnap = if (isShootingMode.value) SnapMode.NONE else (keySnap ?: _appConfig.value.snapMode)
            if (activeSnap != SnapMode.NONE) {
                if (cursorBeforeAim == null) cursorBeforeAim = _mousePointerOffset.value
                _mousePointerOffset.value = target
            }
        }
        eventHandler.onDragAimEnd = {
            if (activeSnap == SnapMode.SNAP_RETURN) {
                cursorBeforeAim?.let { _mousePointerOffset.value = it }
            }
            cursorBeforeAim = null
        }
    }

    init {
        scope.launch {
            isBubbleExpanded.drop(1).collect{isExpanded->
                if (isExpanded)
                    return@collect
                buttonConfigKey?.let {
                    dataStoreManager.save(DataStoreManager.OVERLAY_OPACITY,overlayOpacity.value)
                    dataStoreManager.save(DataStoreManager.POINTER_SENSITIVITY,pointerSensitivity.value)
                    dataStoreManager.saveWithHistory(it, it.name.removePrefix("buttons_config_"), containerItems.value)
                }
                _appConfig.value = dataStoreManager.getKeyConfig(DataStoreManager.KEYS_CONFIG).first()
                eventHandler.appConfig = _appConfig.value
                eventHandler.setCancelableTouchMode(_appConfig.value.cancellableTouchMode)
                eventHandler.setNormalBtnTouchMode(_appConfig.value.normalBtnTouchMode)
            }
        }
        scope.launch {
            _appConfig.value = dataStoreManager.getKeyConfig(DataStoreManager.KEYS_CONFIG).first()
            eventHandler.setCancelableTouchMode(_appConfig.value.cancellableTouchMode)
            eventHandler.setNormalBtnTouchMode(_appConfig.value.normalBtnTouchMode)
            eventHandler.appConfig = _appConfig.value
        }

    }

    fun loadButtonsConfig(packageName:String){
        buttonConfigKey= DataStoreManager.getButtonsConfigKey(packageName)
        scope.launch {
            _containerItems.value=dataStoreManager.getButtons(buttonConfigKey!!).first()
            eventHandler.updateKeyMapping(containerItems.value)
            // button sizes / WASD anchors are only known once the overlay has been laid out,
            // so rebuild the mapping a few times right after launch (no Edit -> Apply needed)
            scope.launch {
                _appConfig.value = dataStoreManager.getKeyConfig(DataStoreManager.KEYS_CONFIG).first()
                eventHandler.appConfig = _appConfig.value
                eventHandler.setCancelableTouchMode(_appConfig.value.cancellableTouchMode)
                eventHandler.setNormalBtnTouchMode(_appConfig.value.normalBtnTouchMode)
                for (d in longArrayOf(600, 900, 1500)) {
                    kotlinx.coroutines.delay(d)
                    if (!_isBubbleExpanded.value && !eventHandler.hasActiveInput) eventHandler.updateKeyMapping(containerItems.value)
                }
            }
            dataStoreManager.getFloat(DataStoreManager.OVERLAY_OPACITY).first()?.let {
                overlayOpacity.value = it
            }
            dataStoreManager.getFloat(DataStoreManager.POINTER_SENSITIVITY).first()?.let {
                pointerSensitivity.value = it
            }
        }
    }

    fun addNewItem(itemType: DraggableItemType) {
        val itemID = containerItems.value.sumOf { it.id } + 1
        val offset = Offset(0f, 200f + 90f * (containerItems.value.size % 6))
        val item = when (itemType) {
            DraggableItemType.KEY -> {
                DraggableItem.VariableKey(itemID, position = offset, size = 0)
            }

            DraggableItemType.WASD_KEY -> {
                DraggableItem.WASDGroup(itemID, offset)
            }

            DraggableItemType.SHOOTING_MODE -> {
                DraggableItem.FixedKey(
                    itemID,
                    offset,
                    size = 0,
                    type = itemType,
                    keyCode = keysConfig.value.shootingModeKeyCode
                )

            }

            DraggableItemType.FIRE -> {
                DraggableItem.FixedKey(
                    itemID,
                    offset,
                    size = 0,
                    type = itemType,
                    keyCode = keysConfig.value.fireKeyCode
                )
            }
            DraggableItemType.BAG_MAP->{
                DraggableItem.CancelableKey(
                    itemID,
                    offset,
                    cancelPosition = offset,
                    size = 0,
                    type = itemType
                )}
            DraggableItemType.SCOPE->{
                DraggableItem.FixedKey(
                    itemID,
                    offset,
                    size = 0,
                    type = itemType,
                    keyCode = keysConfig.value.scopeKeyCode
                    )
            }
        }
        _containerItems.value = containerItems.value.plus(item)
    }

    fun removeItem(id: Int) {
        _containerItems.value = _containerItems.value.filterNot { it.id == id }
    }

    fun onFloatingBubbleClick() {
        _isBubbleExpanded.value = !_isBubbleExpanded.value
        if (!_isBubbleExpanded.value) {
            eventHandler.updateKeyMapping(containerItems.value)
        }
    }

    fun onKeyEvent(keyEvent: KeyEvent): Boolean {
        if (_isBubbleExpanded.value)
            return false
        eventHandler.mousePointerPosition = pointerOffset.value
        return eventHandler.handleKeyEvent(keyEvent)
    }

    fun onMouseEvent(motionEvent: MotionEvent): Boolean {
        if (isBubbleExpanded.value)
            return false
        when (motionEvent.action) {

            MotionEvent.ACTION_BUTTON_PRESS -> {
                eventHandler.mousePointerPosition = pointerOffset.value
                eventHandler.handleMouseButton(motionEvent.actionButton, true)
            }

            MotionEvent.ACTION_BUTTON_RELEASE -> {
                eventHandler.handleMouseButton(motionEvent.actionButton, false)
            }

            MotionEvent.ACTION_SCROLL -> {
                val v = motionEvent.getAxisValue(MotionEvent.AXIS_VSCROLL)
                if (v > 0f) eventHandler.handleScroll(true)
                else if (v < 0f) eventHandler.handleScroll(false)
            }

            MotionEvent.ACTION_MOVE -> {
                val cfg = _appConfig.value
                val raw = Offset(motionEvent.rawX, motionEvent.rawY)
                val offset = raw * (cfg.mouseSensitivity * sensitivityMult)
                val aimMult = cfg.aimSensitivity * sensitivityMult
                val aimOffset = Offset(
                    raw.x * aimMult,
                    raw.y * aimMult * cfg.aimYRatio * (if (cfg.invertAimY) -1f else 1f)
                )
                val holdCursor = eventHandler.isDragAiming && activeSnap != SnapMode.NONE
                if (!isShootingMode.value && !holdCursor) {
                    val position = _mousePointerOffset.value + offset
                    _mousePointerOffset.value = Offset(
                        position.x.coerceIn(0f, displayMetrics.widthPixels.toFloat()),
                        position.y.coerceIn(0f, displayMetrics.heightPixels.toFloat())
                    )
                }
                return eventHandler.handlePointerMove(offset, aimOffset)

            }
        }
        return true
    }

    fun clearActivePointers() {
        eventHandler.clear()
    }

    fun onDestroy(){
        _isBubbleExpanded.value = false
        eventHandler.clear()
        rootApi?.close()
        rootApi = null
        scope.cancel()
    }

    @SuppressLint("InternalInsetResource", "DiscouragedApi")
    private fun getStatusBrHeight(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return windowManager.currentWindowMetrics.windowInsets.getInsets(WindowInsetsCompat.Type.statusBars()).top
        } else {
            val resourceId =
                Resources.getSystem().getIdentifier("status_bar_height", "dimen", "android")
            return if (resourceId > 0) Resources.getSystem()
                .getDimensionPixelSize(resourceId) else 0

        }
    }
}