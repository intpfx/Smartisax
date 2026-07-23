package com.smartisax.browser

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import java.io.IOException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class SmartisaxProjectionCapture private constructor() {
    private interface ParcelPort {
        fun writeInterfaceToken(value: String)

        fun writeInt(value: Int)

        fun writeString(value: String?)

        fun readException()

        fun readInt(): Int

        fun readStrongBinder(): IBinder?

        fun recycle()
    }

    private interface BinderRuntime {
        fun service(name: String): Any?

        fun obtainParcel(): ParcelPort

        fun uid(): Int

        fun packageName(context: Context?): String

        fun transact(
            binder: IBinder,
            code: Int,
            data: ParcelPort,
            reply: ParcelPort,
            flags: Int,
        ): Boolean
    }

    private interface IntentRuntime {
        fun manager(context: Context?, serviceName: String): Any?

        fun mediaProjection(
            manager: Any,
            resultCode: Int,
            intent: Intent,
        ): MediaProjection?
    }

    private interface ProbeRuntime {
        @Throws(Exception::class)
        fun hasProjectionPermission(context: Context?): Boolean

        @Throws(Exception::class)
        fun createMediaProjection(context: Context?): Any

        fun stop(projection: Any)
    }

    private fun interface ClassResolver {
        @Throws(Exception::class)
        fun resolve(name: String): Class<*>
    }

    private class AndroidParcelPort(val parcel: Parcel) : ParcelPort {
        override fun writeInterfaceToken(value: String) {
            parcel.writeInterfaceToken(value)
        }

        override fun writeInt(value: Int) {
            parcel.writeInt(value)
        }

        override fun writeString(value: String?) {
            parcel.writeString(value)
        }

        override fun readException() {
            parcel.readException()
        }

        override fun readInt(): Int = parcel.readInt()

        override fun readStrongBinder(): IBinder? = parcel.readStrongBinder()

        override fun recycle() {
            parcel.recycle()
        }
    }

    private object AndroidBinderRuntime : BinderRuntime {
        override fun service(name: String): Any? {
            val serviceManager = Class.forName("android.os.ServiceManager")
            val getService = serviceManager.getDeclaredMethod("getService", String::class.java)
            return getService.invoke(null, name)
        }

        override fun obtainParcel(): ParcelPort = AndroidParcelPort(Parcel.obtain())

        override fun uid(): Int = Process.myUid()

        override fun packageName(context: Context?): String = context!!.packageName

        override fun transact(
            binder: IBinder,
            code: Int,
            data: ParcelPort,
            reply: ParcelPort,
            flags: Int,
        ): Boolean {
            return binder.transact(
                code,
                (data as AndroidParcelPort).parcel,
                (reply as AndroidParcelPort).parcel,
                flags,
            )
        }
    }

    private object AndroidIntentRuntime : IntentRuntime {
        override fun manager(context: Context?, serviceName: String): Any? {
            return context!!.getSystemService(serviceName)
        }

        override fun mediaProjection(
            manager: Any,
            resultCode: Int,
            intent: Intent,
        ): MediaProjection? {
            return (manager as MediaProjectionManager).getMediaProjection(resultCode, intent)
        }
    }

    private object AndroidProbeRuntime : ProbeRuntime {
        override fun hasProjectionPermission(context: Context?): Boolean {
            return SmartisaxProjectionCapture.hasProjectionPermission(context)
        }

        override fun createMediaProjection(context: Context?): Any {
            return SmartisaxProjectionCapture.createMediaProjection(context)
        }

        override fun stop(projection: Any) {
            (projection as MediaProjection).stop()
        }
    }

    private object AndroidClassResolver : ClassResolver {
        override fun resolve(name: String): Class<*> = Class.forName(name)
    }

    companion object {
        private const val SERVICE_NAME = "media_projection"
        private const val DESCRIPTOR =
            "android.media.projection.IMediaProjectionManager"
        private const val RAW_BINDER_ROUTE =
            "raw-binder-transact-media-projection"
        private const val TRANSACTION_HAS_PROJECTION_PERMISSION = 1
        private const val TRANSACTION_CREATE_PROJECTION = 2
        private const val TYPE_SCREEN_CAPTURE = 0
        private const val EXTRA_MEDIA_PROJECTION =
            "android.media.projection.extra.EXTRA_MEDIA_PROJECTION"

        @JvmStatic
        @Throws(JSONException::class)
        fun probe(context: Context?, display: Point?): JSONObject {
            return probe(context, display, AndroidProbeRuntime, AndroidClassResolver)
        }

        @Throws(JSONException::class)
        private fun probe(
            context: Context?,
            display: Point?,
            runtime: ProbeRuntime,
            resolver: ClassResolver,
        ): JSONObject {
            val json = JSONObject()
            json.put("ok", true)
            json.put("backend", "mediaprojection-texture")
            json.put("goal", "1080p30-minimum-1080p60-default")
            json.put(
                "source",
                "MediaProjection VirtualDisplay to WebRTC SurfaceTextureHelper",
            )
            json.put("copyPath", "no Java Bitmap copy; no ARGB to I420 loop")
            json.put("tokenRoute", RAW_BINDER_ROUTE)
            json.put("display", displayJson(display))
            json.put("classes", classesJson(resolver))
            val permission = JSONObject()
            try {
                permission.put(
                    "hasProjectionPermission",
                    runtime.hasProjectionPermission(context),
                )
                permission.put("binderCreateProjection", "available")
                permission.put("route", RAW_BINDER_ROUTE)
            } catch (error: Throwable) {
                permission.put("hasProjectionPermission", false)
                permission.put("binderCreateProjection", "failed")
                permission.put("error", error.toString())
            }
            json.put("permission", permission)
            try {
                val projection = runtime.createMediaProjection(context)
                json.put("createProjection", "ok")
                json.put("mediaProjectionClass", projection.javaClass.name)
                try {
                    runtime.stop(projection)
                } catch (_: RuntimeException) {
                }
            } catch (error: Throwable) {
                json.put("createProjection", "failed")
                json.put("createProjectionError", error.toString())
            }
            return json
        }

        @JvmStatic
        @Throws(IOException::class)
        fun createMediaProjection(context: Context?): MediaProjection {
            return createMediaProjection(context, AndroidBinderRuntime, AndroidIntentRuntime)
        }

        @Throws(IOException::class)
        private fun createMediaProjection(
            context: Context?,
            binderRuntime: BinderRuntime,
            intentRuntime: IntentRuntime,
        ): MediaProjection {
            try {
                val token = createProjectionToken(context, binderRuntime)
                val projection =
                    mediaProjectionFromIntent(context, token, intentRuntime)
                if (projection != null) {
                    return projection
                }
                throw IOException("media_projection_intent_returned_null")
            } catch (error: IOException) {
                throw error
            } catch (error: Throwable) {
                throw IOException("create_media_projection_failed", error)
            }
        }

        @JvmStatic
        @Throws(Exception::class)
        fun hasProjectionPermission(context: Context?): Boolean {
            return hasProjectionPermission(context, AndroidBinderRuntime)
        }

        @Throws(Exception::class)
        private fun hasProjectionPermission(
            context: Context?,
            runtime: BinderRuntime,
        ): Boolean {
            val manager = projectionManagerBinder(runtime)
            val data = runtime.obtainParcel()
            val reply = runtime.obtainParcel()
            try {
                data.writeInterfaceToken(DESCRIPTOR)
                data.writeInt(runtime.uid())
                data.writeString(runtime.packageName(context))
                transactOrThrow(
                    manager,
                    TRANSACTION_HAS_PROJECTION_PERMISSION,
                    data,
                    reply,
                    runtime,
                )
                return reply.readInt() != 0
            } finally {
                reply.recycle()
                data.recycle()
            }
        }

        @Throws(Exception::class)
        private fun createProjectionToken(
            context: Context?,
            runtime: BinderRuntime,
        ): Any {
            val manager = projectionManagerBinder(runtime)
            val data = runtime.obtainParcel()
            val reply = runtime.obtainParcel()
            val token: IBinder?
            try {
                data.writeInterfaceToken(DESCRIPTOR)
                data.writeInt(runtime.uid())
                data.writeString(runtime.packageName(context))
                data.writeInt(TYPE_SCREEN_CAPTURE)
                data.writeInt(1)
                transactOrThrow(
                    manager,
                    TRANSACTION_CREATE_PROJECTION,
                    data,
                    reply,
                    runtime,
                )
                token = reply.readStrongBinder()
            } finally {
                reply.recycle()
                data.recycle()
            }
            if (token == null) {
                throw IOException("createProjection_returned_null")
            }
            return token
        }

        @Throws(Exception::class)
        private fun projectionManagerBinder(runtime: BinderRuntime): IBinder {
            val binder = runtime.service(SERVICE_NAME)
            if (binder !is IBinder) {
                throw IOException("media_projection_service_binder_unavailable")
            }
            return binder
        }

        @Throws(Exception::class)
        private fun transactOrThrow(
            binder: IBinder,
            code: Int,
            data: ParcelPort,
            reply: ParcelPort,
            runtime: BinderRuntime,
        ) {
            if (!runtime.transact(binder, code, data, reply, 0)) {
                throw IOException("media_projection_transact_${code}_returned_false")
            }
            reply.readException()
        }

        @JvmStatic
        @Throws(Exception::class)
        private fun transactOrThrow(
            binder: IBinder,
            code: Int,
            data: Parcel,
            reply: Parcel,
        ) {
            if (!binder.transact(code, data, reply, 0)) {
                throw IOException("media_projection_transact_${code}_returned_false")
            }
            reply.readException()
        }

        @JvmStatic
        private fun mediaProjectionFromIntent(
            context: Context?,
            token: Any?,
        ): MediaProjection? {
            return mediaProjectionFromIntent(context, token, AndroidIntentRuntime)
        }

        private fun mediaProjectionFromIntent(
            context: Context?,
            token: Any?,
            runtime: IntentRuntime,
        ): MediaProjection? {
            return try {
                val binder = projectionBinder(token)
                val intent = Intent()
                val extras = Bundle()
                extras.putBinder(EXTRA_MEDIA_PROJECTION, binder)
                intent.putExtras(extras)
                val manager = runtime.manager(context, Context.MEDIA_PROJECTION_SERVICE)
                    ?: return null
                runtime.mediaProjection(manager, Activity.RESULT_OK, intent)
            } catch (_: Throwable) {
                null
            }
        }

        @JvmStatic
        @Throws(Exception::class)
        private fun projectionBinder(token: Any?): IBinder {
            if (token is IBinder) {
                return token
            }
            throw IOException("projection_token_is_not_binder")
        }

        @JvmStatic
        @Throws(JSONException::class)
        private fun classesJson(): JSONObject = classesJson(AndroidClassResolver)

        @Throws(JSONException::class)
        private fun classesJson(resolver: ClassResolver): JSONObject {
            val json = JSONObject()
            putClass(
                json,
                "MediaProjection",
                "android.media.projection.MediaProjection",
                resolver,
            )
            putClass(
                json,
                "MediaProjectionManager",
                "android.media.projection.MediaProjectionManager",
                resolver,
            )
            putClass(
                json,
                "IMediaProjectionManager",
                "android.media.projection.IMediaProjectionManager",
                resolver,
            )
            putClass(json, "ServiceManager", "android.os.ServiceManager", resolver)
            putClass(
                json,
                "ScreenCapturerAndroid",
                "org.webrtc.ScreenCapturerAndroid",
                resolver,
            )
            putClass(
                json,
                "SurfaceTextureHelper",
                "org.webrtc.SurfaceTextureHelper",
                resolver,
            )
            return json
        }

        @JvmStatic
        @Throws(JSONException::class)
        private fun putClass(json: JSONObject, key: String, name: String) {
            putClass(json, key, name, AndroidClassResolver)
        }

        @Throws(JSONException::class)
        private fun putClass(
            json: JSONObject,
            key: String,
            name: String,
            resolver: ClassResolver,
        ) {
            try {
                resolver.resolve(name)
                json.put(key, true)
            } catch (error: Throwable) {
                json.put(key, false)
                json.put("${key}Error", error.toString())
            }
        }

        @JvmStatic
        @Throws(JSONException::class)
        private fun displayJson(display: Point?): JSONObject {
            val json = JSONObject()
            val width = display?.x ?: 0
            val height = display?.y ?: 0
            json.put("width", width)
            json.put("height", height)
            val targets = JSONArray()
            targets.put(
                targetJson(
                    "minimum",
                    1080,
                    heightFor(width, height, 1080),
                    30,
                ),
            )
            targets.put(
                targetJson(
                    "default",
                    1080,
                    heightFor(width, height, 1080),
                    60,
                ),
            )
            json.put("targets", targets)
            return json
        }

        @Throws(JSONException::class)
        private fun targetJson(
            label: String,
            width: Int,
            height: Int,
            fps: Int,
        ): JSONObject {
            val json = JSONObject()
            json.put("label", label)
            json.put("width", width)
            json.put("height", height)
            json.put("fps", fps)
            return json
        }

        @JvmStatic
        private fun heightFor(
            displayWidth: Int,
            displayHeight: Int,
            width: Int,
        ): Int {
            if (displayWidth <= 0 || displayHeight <= 0) {
                return 2340
            }
            return even(
                java.lang.Math.round(
                    width * (displayHeight / displayWidth.toFloat()),
                ),
            )
        }

        @JvmStatic
        private fun even(value: Int): Int {
            return if (value % 2 == 0) value else value + 1
        }
    }
}
