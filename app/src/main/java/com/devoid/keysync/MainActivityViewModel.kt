package com.devoid.keysync

import android.content.Context
import android.content.Context.INPUT_SERVICE
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.hardware.input.InputManager
import android.net.Uri
import android.widget.Toast
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.InputDevice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devoid.keysync.data.external.InputBackend
import com.devoid.keysync.data.local.DataStoreManager
import com.devoid.keysync.model.AppConfig
import com.devoid.keysync.model.InputBackendType
import com.devoid.keysync.model.DraggableItem
import com.devoid.keysync.service.FloatingBubbleService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import javax.inject.Inject


@HiltViewModel
class MainActivityViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStoreManager: DataStoreManager
) :
    ViewModel(), Shizuku.OnRequestPermissionResultListener {
    private val TAG = "MainActivityViewModel"
    private val SHIZUKU_REQ_CODE = 10
    private val _shizukuState = MutableStateFlow<UiState>(UiState.ShizukuNotRunning)
    val shizukuState = _shizukuState.asStateFlow()

    private val _addedPackages = MutableStateFlow<List<String>>(listOf())
    val addedPackages = _addedPackages.asStateFlow()

    private val _appConfig = MutableStateFlow(AppConfig.Default)
    val appConfig = _appConfig.asStateFlow()


    private val _connectedDevices = MutableStateFlow<Map<Int, String>>(hashMapOf())
    val connectedDevices = _connectedDevices.asStateFlow()

    init {
        Shizuku.addRequestPermissionResultListener(this)
        Shizuku.addBinderReceivedListener {
            val binder = Shizuku.getBinder()
            binder?.let {
                if (!InputBackend.rootGranted) _shizukuState.value = UiState.ShizukuRunning(it)
            }
        }
        Shizuku.addBinderDeadListener {
            if (!InputBackend.rootGranted) _shizukuState.value = UiState.ShizukuNotRunning
        }
        getShizukuBinder()
        getConnectedExternalDevices()
        viewModelScope.launch {
            _addedPackages.value = dataStoreManager.getList(DataStoreManager.ADDED_PACKAGES).first()
            _appConfig.value = dataStoreManager.getKeyConfig(DataStoreManager.KEYS_CONFIG).first()
        }
    }

    fun saveKeyConfig(newAppConfig: AppConfig) {
        when (newAppConfig.inputBackend) {
            InputBackendType.ROOT -> if (!InputBackend.rootGranted) requestRoot()
            else -> InputBackend.rootGranted = false
        }
        val newFireKeyCode = newAppConfig.fireKeyCode
        val newShootingModeKeyCode = newAppConfig.shootingModeKeyCode
        if (newFireKeyCode != appConfig.value.fireKeyCode ||
            newShootingModeKeyCode != appConfig.value.shootingModeKeyCode
        ) {
            viewModelScope.launch {
                dataStoreManager.getButtonsConfigKeys().first().forEach {
                    val buttonsConfig = dataStoreManager.getButtons(it).first().toMutableList()
                    buttonsConfig.forEachIndexed { index, value ->
                        if (value is DraggableItem.FixedKey) {
                            if (value.keyCode == appConfig.value.fireKeyCode) {
                                buttonsConfig[index] = value.copy(keyCode = newFireKeyCode)
                            } else if (value.keyCode == appConfig.value.shootingModeKeyCode) {
                                buttonsConfig[index] = value.copy(keyCode = newShootingModeKeyCode)
                            }
                        }
                    }
                    dataStoreManager.save(it, buttonsConfig)
                }
            }
        }
        viewModelScope.launch {
            dataStoreManager.save(DataStoreManager.KEYS_CONFIG, newAppConfig)
            _appConfig.value = newAppConfig
        }
    }

    fun removePackages(packages: Collection<Int>) {
        viewModelScope.launch {
            _addedPackages.value = _addedPackages.value.filterIndexed { index, packageName ->
                if (index !in packages) {
                    true
                } else {
                    if (appConfig.value.deleteDataOnRemove) {
                        dataStoreManager.remove(DataStoreManager.getButtonsConfigKey(packageName))
                    }
                    false
                }
            }
            dataStoreManager.saveList(DataStoreManager.ADDED_PACKAGES, _addedPackages.value)
        }
    }

    fun addPackage(packages: String) {
        if (_addedPackages.value.contains(packages))
            return
        _addedPackages.value = _addedPackages.value.plus(packages)
        viewModelScope.launch {
            dataStoreManager.saveList(DataStoreManager.ADDED_PACKAGES, _addedPackages.value)
        }
    }

    private val layoutJson = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun layoutHistory(packageName: String) = dataStoreManager.getHistory(packageName)

    fun restoreLayout(packageName: String, snapshot: com.devoid.keysync.model.LayoutSnapshot) {
        viewModelScope.launch {
            dataStoreManager.saveWithHistory(
                DataStoreManager.getButtonsConfigKey(packageName), packageName, snapshot.items, "Restored"
            )
        }
    }

    fun deleteLayoutSnapshot(packageName: String, id: Long) {
        viewModelScope.launch { dataStoreManager.deleteSnapshot(packageName, id) }
    }

    fun exportLayoutJson(packageName: String, items: List<com.devoid.keysync.model.DraggableItem>): String =
        layoutJson.encodeToString(
            com.devoid.keysync.model.LayoutExport(
                com.devoid.keysync.model.LayoutExport.FORMAT, 1, packageName, items
            )
        )

    /** Returns the package the layout was imported into, or null if the file is not a valid layout. */
    suspend fun importLayoutJson(text: String): String? {
        val export = runCatching {
            layoutJson.decodeFromString<com.devoid.keysync.model.LayoutExport>(text)
        }.getOrNull() ?: return null
        if (export.format != com.devoid.keysync.model.LayoutExport.FORMAT) return null
        if (!Regex("^[A-Za-z0-9_.]{1,200}$").matches(export.packageName)) return null
        dataStoreManager.saveWithHistory(
            DataStoreManager.getButtonsConfigKey(export.packageName), export.packageName, export.items, "Imported"
        )
        addPackage(export.packageName)
        return export.packageName
    }

    fun getInstalledPackages(): List<PackageInfo> {
        return context.packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
            .filter { it.applicationInfo!!.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
    }

    fun getPackageLabel(packageName: String): String {
        try {
            val packageInfo = context.packageManager.getApplicationInfo(packageName, 0)
            return context.packageManager.getApplicationLabel(packageInfo).toString()
        }catch (e:Exception){
            return "Not found"
        }
    }

    private fun getConnectedExternalDevices() {
        val inputManager = context.getSystemService(INPUT_SERVICE) as InputManager
        val deviceIds = inputManager.inputDeviceIds
        val devices = HashMap<Int, String>()
        deviceIds.forEach { deviceId ->
            val device = inputManager.getInputDevice(deviceId)
            device?.let {
                if (it.isExternal) {
                    devices[it.id] = getDeviceName(it)
                }
            }
        }
        _connectedDevices.value = devices
        inputManager.registerInputDeviceListener(object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                val device = inputManager.getInputDevice(deviceId)
                device?.let {
                    if (it.isExternal) {
                        _connectedDevices.value =
                            _connectedDevices.value.plus(it.id to getDeviceName(it))
                    }
                }
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                _connectedDevices.value = _connectedDevices.value.minus(deviceId)

            }

            override fun onInputDeviceChanged(deviceId: Int) {
                val device = inputManager.getInputDevice(deviceId)
                device?.let {
                    if (it.isExternal) {
                        _connectedDevices.value =
                            _connectedDevices.value.plus(it.id to getDeviceName(it))
                    }
                }
            }
        }, Handler(Looper.getMainLooper()))
    }

    private fun getDeviceName(inputDevice: InputDevice): String {
        return inputDevice.name.takeIf { name -> name.isNotEmpty() } ?: when (inputDevice.sources) {
            InputDevice.SOURCE_MOUSE -> "Mouse"
            InputDevice.SOURCE_KEYBOARD -> "Keyboard"
            else -> "Unknown Device"
        }

    }

    suspend fun getPackageIcon(packageName: String): Drawable {
        return withContext(Dispatchers.IO) {
            try {
                return@withContext   context.packageManager.getApplicationIcon(packageName)
            }catch (e:Exception){
                return@withContext context.getDrawable(R.drawable.apk_document)!!
            }
        }
    }

    private fun getShizukuBinder() {
        Shizuku.getBinder()?.let {
            _shizukuState.value = UiState.ShizukuRunning(it)
        } ?: {
            _shizukuState.value = UiState.ShizukuNotRunning
        }
    }

    override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
        val granted = grantResult == PackageManager.PERMISSION_GRANTED
        if (granted) {
            Shizuku.getBinder()?.let {
                _shizukuState.value = UiState.ShizukuRunning(it)
            } ?: { _shizukuState.value = UiState.ShizukuNotRunning }
        }
    }

    fun requestShizukuPermission(): Boolean {
        if (Shizuku.shouldShowRequestPermissionRationale()) {
            return false
        }
        // Request the permission
        Shizuku.requestPermission(SHIZUKU_REQ_CODE)
        return true
    }

    fun requestRoot() {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try {
                val p = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
                val o = p.inputStream.bufferedReader().readText()
                p.waitFor()
                o.contains("uid=0")
            } catch (e: Exception) {
                false
            }
            InputBackend.rootGranted = ok
            if (ok) {
                try {
                    ProcessBuilder(
                        "su", "-c",
                        "appops set ${context.packageName} GET_USAGE_STATS allow"
                    ).redirectErrorStream(true).start().waitFor()
                } catch (_: Exception) {
                }
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (ok) "Root access granted." else "Root access denied or unavailable.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun openGithub() {
        val url = "https://github.com/orev7s/openmapper"
        val i = Intent(Intent.ACTION_VIEW)
        i.setData(Uri.parse(url))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }

    sealed interface UiState {
        data object ShizukuNotRunning : UiState
        data object RootRunning : UiState
        data class ShizukuRunning(val binder: IBinder) : UiState
    }

    override fun onCleared() {
        Shizuku.removeRequestPermissionResultListener(this)
        Log.i("MainActivityViewModel", "onCleared: main viewModelCleared ")
    }

    fun launchPackage(packageName: String,packageManager: PackageManager,isServiceRunning:Boolean) {
        try {
            val packageIntent =
                packageManager.getLaunchIntentForPackage(packageName)
            packageIntent?.let {
                it.flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            context.startActivity(packageIntent)
            if (!isServiceRunning) {
                launchFloatingBubbleService(packageName)
            }
        }catch (e:Exception){
            //failed to launch package
            Log.e(TAG,"failed to launch package",e)
        }
    }
    private fun launchFloatingBubbleService(packageName: String) {
        val serviceIntent = Intent(
            context,
            FloatingBubbleService::class.java
        )
        serviceIntent.putExtra(FloatingBubbleService.INTENT_EXTRA_PACAKAGE, packageName)
        context.startForegroundService(serviceIntent)
    }
}