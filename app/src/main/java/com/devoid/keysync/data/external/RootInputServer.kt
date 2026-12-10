package com.devoid.keysync.data.external

import android.os.IBinder
import android.os.Parcel
import android.view.InputEvent
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException

/**
 * Runs as root via `su -c app_process`. Reads length-prefixed, marshalled InputEvents
 * from stdin and injects them through IInputManager. Exits when stdin closes.
 */
object RootInputServer {
    @JvmStatic
    fun main(args: Array<String>) {
        val serviceManager = Class.forName("android.os.ServiceManager")
        val binder = serviceManager.getMethod("getService", String::class.java)
            .invoke(null, "input") as IBinder
        val stub = Class.forName("android.hardware.input.IInputManager\$Stub")
        val manager = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
        val inject = Class.forName("android.hardware.input.IInputManager")
            .getMethod("injectInputEvent", InputEvent::class.java, Int::class.java)

        val input = DataInputStream(BufferedInputStream(System.`in`))
        while (true) {
            val len = try {
                input.readInt()
            } catch (e: EOFException) {
                break
            }
            val bytes = ByteArray(len)
            input.readFully(bytes)
            val parcel = Parcel.obtain()
            try {
                parcel.unmarshall(bytes, 0, len)
                parcel.setDataPosition(0)
                val event = InputEvent.CREATOR.createFromParcel(parcel)
                inject.invoke(manager, event, 1)
            } catch (t: Throwable) {
                System.err.println("inject failed: $t")
            } finally {
                parcel.recycle()
            }
        }
    }
}
