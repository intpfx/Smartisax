package com.smartisax.browser.platform

import android.os.IBinder
import android.os.Parcel

internal interface AdbBinderGateway {
    fun wirelessPort(): Int
    fun allowWirelessDebugging(alwaysAllow: Boolean, bssid: String)
    fun denyWirelessDebugging()
}

internal fun interface AdbServiceLookup {
    fun getService(name: String): IBinder?
}

internal interface ParcelHandle {
    val parcel: Parcel
    fun writeInterfaceToken(descriptor: String)
    fun writeInt(value: Int)
    fun writeString(value: String)
    fun readException()
    fun readInt(): Int
    fun recycle()
}

internal fun interface ParcelHandleFactory {
    fun obtain(): ParcelHandle
}

internal class AndroidAdbBinderGateway(
    private val serviceLookup: AdbServiceLookup = ReflectiveAdbServiceLookup,
    private val parcelFactory: ParcelHandleFactory = AndroidParcelHandleFactory,
) : AdbBinderGateway {
    override fun wirelessPort(): Int = withBinderParcels { binder, data, reply ->
        data.writeInterfaceToken(WirelessAdbContract.ADB_DESCRIPTOR)
        binder.transact(
            WirelessAdbContract.ADB_GET_WIRELESS_PORT,
            data.parcel,
            reply.parcel,
            0,
        )
        reply.readException()
        reply.readInt()
    }

    override fun allowWirelessDebugging(alwaysAllow: Boolean, bssid: String) {
        withBinderParcels { binder, data, reply ->
            data.writeInterfaceToken(WirelessAdbContract.ADB_DESCRIPTOR)
            data.writeInt(if (alwaysAllow) 1 else 0)
            data.writeString(bssid)
            binder.transact(
                WirelessAdbContract.ADB_ALLOW_WIRELESS_DEBUGGING,
                data.parcel,
                reply.parcel,
                0,
            )
            reply.readException()
        }
    }

    override fun denyWirelessDebugging() {
        withBinderParcels { binder, data, reply ->
            data.writeInterfaceToken(WirelessAdbContract.ADB_DESCRIPTOR)
            binder.transact(
                WirelessAdbContract.ADB_DENY_WIRELESS_DEBUGGING,
                data.parcel,
                reply.parcel,
                0,
            )
            reply.readException()
        }
    }

    private inline fun <T> withBinderParcels(
        operation: (IBinder, ParcelHandle, ParcelHandle) -> T,
    ): T {
        val binder = serviceLookup.getService(WirelessAdbContract.ADB_SERVICE)
            ?: throw IllegalStateException("adb service not found")
        val data = parcelFactory.obtain()
        val reply = parcelFactory.obtain()
        return try {
            operation(binder, data, reply)
        } finally {
            reply.recycle()
            data.recycle()
        }
    }
}

private object ReflectiveAdbServiceLookup : AdbServiceLookup {
    override fun getService(name: String): IBinder? {
        val serviceManager = Class.forName("android.os.ServiceManager")
        val getService = serviceManager.getDeclaredMethod("getService", String::class.java)
        getService.isAccessible = true
        return getService.invoke(null, name) as? IBinder
    }
}

private object AndroidParcelHandleFactory : ParcelHandleFactory {
    override fun obtain(): ParcelHandle = AndroidParcelHandle(Parcel.obtain())
}

private class AndroidParcelHandle(
    override val parcel: Parcel,
) : ParcelHandle {
    override fun writeInterfaceToken(descriptor: String) = parcel.writeInterfaceToken(descriptor)

    override fun writeInt(value: Int) = parcel.writeInt(value)

    override fun writeString(value: String) = parcel.writeString(value)

    override fun readException() = parcel.readException()

    override fun readInt(): Int = parcel.readInt()

    override fun recycle() = parcel.recycle()
}
