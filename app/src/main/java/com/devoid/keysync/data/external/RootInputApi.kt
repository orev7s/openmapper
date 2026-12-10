package com.devoid.keysync.data.external

import android.content.Context
import android.os.Parcel
import android.util.Log
import android.view.InputEvent
import com.devoid.keysync.domain.EventHandler
import com.devoid.keysync.domain.EventInjectorImpl
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import kotlin.concurrent.thread

/** Which privileged backend injects input. Set by the UI once root has been granted. */
object InputBackend {
    @Volatile
    var rootGranted = false
}

class RootInputApi(context: Context) {
    private val TAG = "RootInputApi"
    private val process: Process
    private val out: DataOutputStream

    init {
        val apk = context.applicationInfo.sourceDir
        val cmd = "export CLASSPATH=$apk; exec app_process /system/bin " +
                "com.devoid.keysync.data.external.RootInputServer"
        process = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        out = DataOutputStream(BufferedOutputStream(process.outputStream))
        thread(isDaemon = true, name = "root-input-log") {
            try {
                process.inputStream.bufferedReader().forEachLine { Log.d(TAG, it) }
            } catch (_: Exception) {
            }
        }
    }

    private fun send(event: InputEvent) {
        val parcel = Parcel.obtain()
        val bytes = try {
            event.writeToParcel(parcel, 0)
            parcel.marshall()
        } finally {
            parcel.recycle()
        }
        synchronized(out) {
            try {
                out.writeInt(bytes.size)
                out.write(bytes)
                out.flush()
            } catch (e: Exception) {
                Log.e(TAG, "root helper write failed", e)
            }
        }
    }

    private var injector: EventInjectorImpl? = null

    fun getEventHandler(): EventHandler {
        val inj = object : EventInjectorImpl() {
            override fun inject(event: InputEvent) {
                send(event)
            }
        }
        injector = inj
        return EventHandler(inj)
    }

    /** Stops the injector and kills the root helper process. */
    fun close() {
        runCatching { injector?.close() }
        runCatching { synchronized(out) { out.close() } }
        runCatching { process.destroy() }
    }
}
