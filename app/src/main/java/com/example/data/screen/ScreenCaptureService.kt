package com.example.data.screen

import android.app.Activity
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer

private const val TAG = "ScreenCaptureService"
private const val CHANNEL_ID = "nexis_screen_share_channel"
private const val NOTIFICATION_ID = 7042
private const val ACTION_START = "com.example.nexis.ACTION_START_SCREEN_SHARE"
private const val ACTION_STOP = "com.example.nexis.ACTION_STOP_SCREEN_SHARE"
private const val EXTRA_RESULT_CODE = "extra_result_code"
private const val EXTRA_RESULT_DATA = "extra_result_data"
private const val MAX_CAPTURE_WIDTH = 720
private const val FRAME_THROTTLE_MS = 900L

data class ScreenShareState(
    val isSharing: Boolean = false,
    val isStarting: Boolean = false,
    val latestFrame: Bitmap? = null,
    val statusText: String = "",
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L,
)

/**
 * Pure geometry and RGBA stride math helpers so scaling and Samsung/MediaTek
 * row-padding edge cases can be verified in JVM unit tests.
 */
object ScreenFrameMath {
    fun computeScaledEvenSize(
        origWidth: Int,
        origHeight: Int,
        maxWidth: Int = MAX_CAPTURE_WIDTH,
    ): Pair<Int, Int> {
        val safeW = origWidth.coerceAtLeast(320)
        val safeH = origHeight.coerceAtLeast(320)
        val scale = if (safeW > maxWidth) maxWidth.toFloat() / safeW else 1f
        val targetW = ((safeW * scale).toInt().coerceAtLeast(320)) and 1.inv()
        val targetH = ((safeH * scale).toInt().coerceAtLeast(320)) and 1.inv()
        return targetW.coerceAtLeast(320) to targetH.coerceAtLeast(320)
    }

    /**
     * Copies an RGBA_8888 Image.Plane buffer into a tightly packed RGBA byte array,
     * safely handling devices (notably Samsung/MediaTek) that omit trailing row padding
     * bytes on the final row.
     */
    fun packRgbaRows(
        src: ByteBuffer,
        width: Int,
        height: Int,
        pixelStride: Int,
        rowStride: Int,
    ): ByteArray {
        val out = ByteArray(width * height * 4)
        val srcLimit = src.limit()
        val safePixelStride = pixelStride.coerceAtLeast(4)
        val tightRowBytes = width * 4

        if (safePixelStride == 4 && rowStride == tightRowBytes && srcLimit >= out.size) {
            src.position(0)
            src.get(out, 0, out.size)
            return out
        }

        val rowBytesToRead = ((width - 1) * safePixelStride + 4).coerceAtLeast(tightRowBytes)
        val rowScratch = ByteArray(rowBytesToRead)
        var dstOffset = 0
        for (y in 0 until height) {
            val rowStart = y * rowStride
            if (rowStart >= srcLimit) break
            val available = (srcLimit - rowStart).coerceAtLeast(0)
            val copyLen = minOf(rowBytesToRead, available)
            src.position(rowStart)
            src.get(rowScratch, 0, copyLen)
            if (safePixelStride == 4) {
                val safeCopy = minOf(tightRowBytes, copyLen)
                System.arraycopy(rowScratch, 0, out, dstOffset, safeCopy)
            } else {
                var srcX = 0
                for (x in 0 until width) {
                    if (srcX + 3 >= copyLen) break
                    val o = dstOffset + x * 4
                    out[o] = rowScratch[srcX]
                    out[o + 1] = rowScratch[srcX + 1]
                    out[o + 2] = rowScratch[srcX + 2]
                    out[o + 3] = rowScratch[srcX + 3]
                    srcX += safePixelStride
                }
            }
            dstOffset += tightRowBytes
        }
        return out
    }
}

/**
 * Pure frame-signature and pacing helper so automatic live screen commentary
 * reacts immediately on the first frame and on meaningful screen changes
 * without spamming repeated remarks on a frozen screen.
 */
object ScreenCommentTracker {
    fun computeLuminanceGrid(argbPixels: IntArray): IntArray {
        val out = IntArray(argbPixels.size)
        for (i in argbPixels.indices) {
            val c = argbPixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            out[i] = (r * 3 + g * 6 + b) / 10
        }
        return out
    }

    fun hasMeaningfulChange(
        previous: IntArray?,
        current: IntArray,
        avgThreshold: Int = 14,
    ): Boolean {
        if (previous == null || previous.size != current.size || current.isEmpty()) return true
        var totalDiff = 0L
        var strongCells = 0
        for (i in current.indices) {
            val d = kotlin.math.abs(current[i] - previous[i])
            totalDiff += d
            if (d >= 26) strongCells++
        }
        val avgDiff = totalDiff / current.size
        return avgDiff >= avgThreshold || strongCells >= (current.size / 6).coerceAtLeast(4)
    }

    fun shouldAutoComment(
        isFirstComment: Boolean,
        elapsedSinceLastFinishMs: Long,
        minIntervalMs: Long,
        minChangeIntervalMs: Long,
        screenChanged: Boolean,
    ): Boolean {
        if (isFirstComment) return true
        if (screenChanged && elapsedSinceLastFinishMs >= minChangeIntervalMs) return true
        return !screenChanged && elapsedSinceLastFinishMs >= (minIntervalMs * 2L)
    }
}

/**
 * Shared state holder for live MediaProjection frames so Voice Mode can preview and send
 * the latest screen snapshot directly to Gemini Vision.
 */
object ScreenShareHolder {
    private val _state = MutableStateFlow(ScreenShareState())
    val state: StateFlow<ScreenShareState> = _state.asStateFlow()

    fun updateStarting() {
        _state.value = _state.value.copy(
            isSharing = false,
            isStarting = true,
            statusText = "Starting screen share...",
            errorMessage = null,
            latestFrame = null,
        )
    }

    fun updateSharing(active: Boolean, status: String = "", error: String? = null) {
        _state.value = _state.value.copy(
            isSharing = active,
            isStarting = false,
            statusText = status,
            errorMessage = error,
            latestFrame = if (!active) null else _state.value.latestFrame,
        )
    }

    fun updateError(error: String) {
        _state.value = _state.value.copy(
            isSharing = false,
            isStarting = false,
            statusText = "",
            errorMessage = error,
            latestFrame = null,
        )
    }

    fun updateFrame(bitmap: Bitmap) {
        _state.value = _state.value.copy(
            isSharing = true,
            isStarting = false,
            latestFrame = bitmap,
            errorMessage = null,
            lastUpdatedMs = System.currentTimeMillis(),
            statusText = "Sharing screen with Mii AI",
        )
    }
}

/**
 * Android 14+ (API 34–37) compliant foreground service with foregroundServiceType="mediaProjection".
 * - Starts foreground with a monochrome vector notification icon BEFORE getMediaProjection().
 * - Registers MediaProjection.Callback (including onCapturedContentResize) BEFORE createVirtualDisplay().
 * - Reads frames on a dedicated HandlerThread with row-stride-safe packing for Samsung/MediaTek devices.
 * - Preserves failure messages in ScreenShareHolder so errors are never silently wiped out.
 */
class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentDensityDpi: Int = DisplayMetrics.DENSITY_DEFAULT
    private var currentWidth: Int = 720
    private var currentHeight: Int = 1280
    private var lastFrameTimestamp = 0L
    private var isStoppingSelf = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            if (!isStoppingSelf) {
                stopCaptureAndSelf(preserveError = false)
            }
        }

        override fun onCapturedContentResize(width: Int, height: Int) {
            if (width <= 0 || height <= 0) return
            mainHandler.post {
                resizeCaptureSurface(width, height)
            }
        }

        override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
            if (!isVisible && ScreenShareHolder.state.value.isSharing) {
                ScreenShareHolder.updateSharing(
                    active = true,
                    status = "Shared app is minimized — open it to update the preview.",
                    error = null,
                )
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCaptureAndSelf(preserveError = false)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                isStoppingSelf = false
                if (!startForegroundCompat()) {
                    stopCaptureAndSelf(preserveError = true)
                    return START_NOT_STICKY
                }
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    releaseResourcesOnly()
                    startProjection(resultCode, resultData)
                } else {
                    Log.w(TAG, "Missing or invalid MediaProjection result code=$resultCode data=$resultData")
                    ScreenShareHolder.updateError("Screen sharing permission wasn't completed. Tap Start Screen Sharing again.")
                    stopCaptureAndSelf(preserveError = true)
                }
            }
            else -> {
                stopCaptureAndSelf(preserveError = false)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(): Boolean {
        return try {
            createNotificationChannel()
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            val detail = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException ->
                    "Android blocked background screen sharing. Keep Mii AI open and tap Start Screen Sharing again."
                e is SecurityException ->
                    "Screen sharing permission was blocked by Android (${e.localizedMessage ?: "SecurityException"})."
                else ->
                    "Could not start screen sharing notification (${e.localizedMessage ?: e.javaClass.simpleName})."
            }
            ScreenShareHolder.updateError(detail)
            false
        }
    }

    private fun startProjection(resultCode: Int, data: Intent) {
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
            if (manager == null) {
                ScreenShareHolder.updateError("Screen sharing isn't supported on this device.")
                stopCaptureAndSelf(preserveError = true)
                return
            }

            val projection = manager.getMediaProjection(resultCode, data)
            if (projection == null) {
                ScreenShareHolder.updateError("Android couldn't create the screen share session. Try again.")
                stopCaptureAndSelf(preserveError = true)
                return
            }
            mediaProjection = projection
            // Mandatory on Android 14+ (API 34+): register callback BEFORE createVirtualDisplay()
            projection.registerCallback(projectionCallback, mainHandler)

            val (captureWidth, captureHeight, densityDpi) = resolveScaledMetrics()
            currentWidth = captureWidth
            currentHeight = captureHeight
            currentDensityDpi = densityDpi

            ensureCaptureThread()
            val reader = createImageReader(captureWidth, captureHeight)
            imageReader = reader

            val display = projection.createVirtualDisplay(
                "NexisScreenShare",
                captureWidth,
                captureHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                captureHandler ?: mainHandler,
            )
            if (display == null) {
                ScreenShareHolder.updateError("Could not attach the virtual screen display. Try choosing 'Entire screen'.")
                stopCaptureAndSelf(preserveError = true)
                return
            }
            virtualDisplay = display
            ScreenShareHolder.updateSharing(true, "Sharing screen with Mii AI")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaProjection", e)
            ScreenShareHolder.updateError(
                "Screen sharing couldn't start: ${e.localizedMessage ?: e.javaClass.simpleName}. Try picking 'Entire screen'.",
            )
            stopCaptureAndSelf(preserveError = true)
        }
    }

    private fun resizeCaptureSurface(rawWidth: Int, rawHeight: Int) {
        val display = virtualDisplay ?: return
        val (newW, newH) = ScreenFrameMath.computeScaledEvenSize(rawWidth, rawHeight, MAX_CAPTURE_WIDTH)
        if (newW == currentWidth && newH == currentHeight) return
        try {
            currentWidth = newW
            currentHeight = newH
            val oldReader = imageReader
            val newReader = createImageReader(newW, newH)
            imageReader = newReader
            display.resize(newW, newH, currentDensityDpi)
            display.setSurface(newReader.surface)
            oldReader?.setOnImageAvailableListener(null, null)
            oldReader?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resize virtual display to ${newW}x$newH", e)
        }
    }

    private fun ensureCaptureThread() {
        if (captureThread?.isAlive == true && captureHandler != null) return
        val thread = HandlerThread("MiiScreenCapture").apply { start() }
        captureThread = thread
        captureHandler = Handler(thread.looper)
    }

    private fun createImageReader(width: Int, height: Int): ImageReader {
        val reader = ImageReader.newInstance(
            width,
            height,
            PixelFormat.RGBA_8888,
            2,
        )
        reader.setOnImageAvailableListener({ ir ->
            val now = System.currentTimeMillis()
            val image = try {
                ir.acquireLatestImage()
            } catch (_: Exception) {
                null
            } ?: return@setOnImageAvailableListener

            try {
                if (now - lastFrameTimestamp < FRAME_THROTTLE_MS && ScreenShareHolder.state.value.latestFrame != null) {
                    return@setOnImageAvailableListener
                }
                val imgW = image.width
                val imgH = image.height
                if (imgW <= 0 || imgH <= 0) return@setOnImageAvailableListener

                val plane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                val buffer = plane.buffer ?: return@setOnImageAvailableListener
                val packed = ScreenFrameMath.packRgbaRows(
                    src = buffer,
                    width = imgW,
                    height = imgH,
                    pixelStride = plane.pixelStride,
                    rowStride = plane.rowStride,
                )
                val bitmap = Bitmap.createBitmap(imgW, imgH, Bitmap.Config.ARGB_8888)
                bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(packed))
                lastFrameTimestamp = now
                ScreenShareHolder.updateFrame(bitmap)
            } catch (e: Exception) {
                Log.w(TAG, "Frame capture failed", e)
            } finally {
                image.close()
            }
        }, captureHandler ?: mainHandler)
        return reader
    }

    private fun resolveScaledMetrics(): Triple<Int, Int, Int> {
        val dm = getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val densityDpi = resources.displayMetrics.densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_LOW)

        val (origW, origH) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(WindowManager::class.java)
            val bounds = wm?.currentWindowMetrics?.bounds
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                bounds.width() to bounds.height()
            } else {
                resources.displayMetrics.widthPixels to resources.displayMetrics.heightPixels
            }
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display?.getRealMetrics(metrics)
            if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
                metrics.widthPixels to metrics.heightPixels
            } else {
                resources.displayMetrics.widthPixels to resources.displayMetrics.heightPixels
            }
        }

        val (targetW, targetH) = ScreenFrameMath.computeScaledEvenSize(origW, origH, MAX_CAPTURE_WIDTH)
        return Triple(targetW, targetH, densityDpi)
    }

    private fun releaseResourcesOnly() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        try {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        mediaProjection = null

        try {
            captureThread?.quitSafely()
        } catch (_: Exception) {
        }
        captureThread = null
        captureHandler = null
        lastFrameTimestamp = 0L
    }

    private fun stopCaptureAndSelf(preserveError: Boolean) {
        if (isStoppingSelf) return
        isStoppingSelf = true
        releaseResourcesOnly()
        if (!preserveError) {
            ScreenShareHolder.updateSharing(false, "")
        }
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    override fun onDestroy() {
        val preserve = ScreenShareHolder.state.value.errorMessage != null
        stopCaptureAndSelf(preserveError = preserve)
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Mii AI Screen Sharing",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Active while sharing your screen with Mii AI in Voice Mode."
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenCaptureService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_screen_share_notif)
            .setContentTitle("Mii AI is viewing your screen")
            .setContentText("Tap Stop anytime to end screen sharing.")
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        fun start(context: Context, resultCode: Int, data: Intent) {
            ScreenShareHolder.updateStarting()
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start ScreenCaptureService", e)
                val msg = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException ->
                        "Android wouldn't start screen sharing in the background. Keep Mii AI open and try again."
                    else ->
                        "Couldn't launch screen sharing: ${e.localizedMessage ?: e.javaClass.simpleName}"
                }
                ScreenShareHolder.updateError(msg)
            }
        }

        fun stop(context: Context) {
            ScreenShareHolder.updateSharing(false, "")
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                try {
                    context.stopService(intent)
                } catch (_: Exception) {
                }
            }
        }
    }
}
