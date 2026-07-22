package com.smartisax.browser.platform

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AdbBinderGatewayTest {
    @Test
    fun wirelessPortUsesAdbServiceDescriptorTransactionAndReplyInOrder() {
        val harness = BinderHarness(port = 37_099)

        assertEquals(37_099, harness.gateway.wirelessPort())

        assertEquals(listOf("adb"), harness.serviceNames)
        assertEquals(listOf(Transaction(10, 0)), harness.binder.transactions)
        assertEquals(listOf("token:android.debug.IAdbManager"), harness.data().writes)
        assertEquals(1, harness.reply().readExceptionCalls)
        assertEquals(1, harness.reply().readIntCalls)
        assertTrue(harness.data().recycled)
        assertTrue(harness.reply().recycled)
    }

    @Test
    fun allowWritesTokenBooleanAndSentinelAndIgnoresFalseTransact() {
        val harness = BinderHarness(transactResult = false)

        harness.gateway.allowWirelessDebugging(true, "__smartisax_current_wifi__")

        assertEquals(listOf("adb"), harness.serviceNames)
        assertEquals(listOf(Transaction(4, 0)), harness.binder.transactions)
        assertEquals(
            listOf(
                "token:android.debug.IAdbManager",
                "int:1",
                "string:__smartisax_current_wifi__",
            ),
            harness.data().writes,
        )
        assertEquals(1, harness.reply().readExceptionCalls)
        assertEquals(0, harness.reply().readIntCalls)
        assertTrue(harness.data().recycled)
        assertTrue(harness.reply().recycled)
    }

    @Test
    fun denyUsesTransactionFiveWithZeroFlags() {
        val harness = BinderHarness()

        harness.gateway.denyWirelessDebugging()

        assertEquals(listOf("adb"), harness.serviceNames)
        assertEquals(listOf(Transaction(5, 0)), harness.binder.transactions)
        assertEquals(listOf("token:android.debug.IAdbManager"), harness.data().writes)
        assertEquals(1, harness.reply().readExceptionCalls)
        assertTrue(harness.data().recycled)
        assertTrue(harness.reply().recycled)
    }

    @Test
    fun dataAndReplyRecycleFromFinallyWhenReplyThrows() {
        val harness = BinderHarness(replyFailure = IllegalStateException("reply failed"))

        val thrown = assertThrows(IllegalStateException::class.java) {
            harness.gateway.wirelessPort()
        }

        assertEquals("reply failed", thrown.message)
        assertEquals(listOf(Transaction(10, 0)), harness.binder.transactions)
        assertTrue(harness.data().recycled)
        assertTrue(harness.reply().recycled)
        assertFalse(harness.data().writes.isEmpty())
    }

    private data class Transaction(val code: Int, val flags: Int)

    private class RecordingBinder(
        private val transactResult: Boolean,
    ) : Binder() {
        val transactions = mutableListOf<Transaction>()

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            transactions += Transaction(code, flags)
            return transactResult
        }
    }

    private class RecordingParcelHandle(
        private val intResult: Int,
        private val readFailure: RuntimeException?,
    ) : ParcelHandle {
        override val parcel: Parcel = Parcel.obtain()
        val writes = mutableListOf<String>()
        var readExceptionCalls = 0
        var readIntCalls = 0
        var recycled = false

        override fun writeInterfaceToken(descriptor: String) {
            writes += "token:$descriptor"
        }

        override fun writeInt(value: Int) {
            writes += "int:$value"
        }

        override fun writeString(value: String) {
            writes += "string:$value"
        }

        override fun readException() {
            readExceptionCalls += 1
            readFailure?.let { throw it }
        }

        override fun readInt(): Int {
            readIntCalls += 1
            return intResult
        }

        override fun recycle() {
            recycled = true
            parcel.recycle()
        }
    }

    private class RecordingParcelFactory(
        private val port: Int,
        private val replyFailure: RuntimeException?,
    ) : ParcelHandleFactory {
        val handles = mutableListOf<RecordingParcelHandle>()

        override fun obtain(): ParcelHandle {
            val isReply = handles.size % 2 == 1
            return RecordingParcelHandle(port, if (isReply) replyFailure else null)
                .also(handles::add)
        }
    }

    private class BinderHarness(
        port: Int = 0,
        transactResult: Boolean = true,
        replyFailure: RuntimeException? = null,
    ) {
        val binder = RecordingBinder(transactResult)
        val serviceNames = mutableListOf<String>()
        private val parcels = RecordingParcelFactory(port, replyFailure)
        val gateway = AndroidAdbBinderGateway(
            serviceLookup = AdbServiceLookup { name: String ->
                serviceNames += name
                binder as IBinder
            },
            parcelFactory = parcels,
        )

        fun data(): RecordingParcelHandle = parcels.handles[0]

        fun reply(): RecordingParcelHandle = parcels.handles[1]
    }
}
