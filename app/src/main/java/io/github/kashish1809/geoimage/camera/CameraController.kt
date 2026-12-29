package io.github.kashish1809.geoimage.camera

import androidx.camera.core.CameraState
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.graphics.RectF
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.effects.Frame
import androidx.camera.effects.OverlayEffect
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.OutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import io.github.kashish1809.geoimage.data.AspectOption
import io.github.kashish1809.geoimage.stamp.StampAlign
import io.github.kashish1809.geoimage.stamp.StampRenderer
import io.github.kashish1809.geoimage.data.FlashOption
import io.github.kashish1809.geoimage.data.VideoQuality
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Wraps CameraX: preview, still capture, video recording with the stamp burned into each
 * video frame (through an [OverlayEffect]), zoom, flash and tap to focus.
 */
class CameraController(private val context: Context) {

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var livePreview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var overlayEffect: OverlayEffect? = null
    private var activeRecording: Recording? = null
    private var flash: FlashOption = FlashOption.OFF

    /** Which way up the phone is held now. */
    @Volatile
    private var targetRotation: Int = Surface.ROTATION_0

    /** Which way up the video is saved. It stays put while recording, even if the phone is turned. */
    @Volatile
    private var videoRotation: Int = Surface.ROTATION_0

    /** Chosen exposure step. The camera forgets it, and the light, whenever the app is left. */
    private var exposure: Int = 0

    // Reused for every video frame (all drawn on the effect thread), so recording makes no garbage.
    private val framePoints = FloatArray(4)
    private val frameMatrix = Matrix()
    private val frameBounds = RectF()

    /** Supplies the stamp bitmap for a given stamp width, frame short side and frame height. */
    @Volatile
    var stampProvider: ((width: Int, scaleReference: Int, frameHeight: Int) -> Bitmap?)? = null

    /** Draw the video stamp along the top of the frame instead of the bottom. */
    @Volatile
    var stampAtTop: Boolean = false

    /** Left, center or right, when the stamp is narrower than the frame. */
    @Volatile
    var stampAlign: StampAlign = StampAlign.LEFT

    /** False when this device refused the video overlay; videos are then saved without a stamp. */
    var videoStampActive: Boolean = false
        private set

    val isRecording: Boolean get() = activeRecording != null

    /** Called on the main thread with (min, max, current) zoom whenever the camera's zoom changes. */
    var onZoomChanged: ((min: Float, max: Float, ratio: Float) -> Unit)? = null

    /** Called on the main thread with a CameraState error code when the camera can't open or fails. */
    var onCameraError: ((Int) -> Unit)? = null

    // The last error passed on, so the same one is only reported once.
    private var lastErrorCode: Int? = null

    suspend fun bind(
        owner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int,
        aspect: AspectOption,
        videoMode: Boolean,
        flashOption: FlashOption,
        videoQuality: VideoQuality = VideoQuality.FHD,
    ) {
        val cameraProvider = provider ?: ProcessCameraProvider.getInstance(context).await().also { provider = it }
        camera?.cameraInfo?.zoomState?.removeObservers(owner)
        camera?.cameraInfo?.cameraState?.removeObservers(owner)
        exposure = 0
        cameraProvider.unbindAll()
        overlayEffect?.close()
        overlayEffect = null
        imageCapture = null
        videoCapture = null
        flash = flashOption

        val ratioStrategy = if (aspect == AspectOption.RATIO_16_9) {
            AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
        } else {
            AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
        }
        val resolution = ResolutionSelector.Builder().setAspectRatioStrategy(ratioStrategy).build()

        var selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
        if (!cameraProvider.hasCamera(selector)) selector = CameraSelector.DEFAULT_BACK_CAMERA

        val preview = Preview.Builder().setResolutionSelector(resolution).build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        livePreview = preview

        if (!videoMode) {
            val capture = ImageCapture.Builder()
                .setResolutionSelector(resolution)
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(flashOption.toImageCaptureFlash())
                .setTargetRotation(targetRotation)
                .build()
            imageCapture = capture
            camera = cameraProvider.bindToLifecycle(owner, selector, preview, capture)
            videoStampActive = false
            observeCamera(owner)
            return
        }

        // Not every camera has a video size in the chosen shape and quality, so simpler ones are tried
        // next. The stamp comes first: a video without it is the last resort.
        val chosen = videoQuality.toCameraQuality()
        val shape = if (aspect == AspectOption.RATIO_16_9) AspectRatio.RATIO_16_9 else AspectRatio.RATIO_4_3
        val tries = listOf(true, false).flatMap { stamp ->
            listOf(VideoTry(chosen, shape, stamp), VideoTry(chosen, null, stamp), VideoTry(Quality.LOWEST, null, stamp))
        }
        var problem: Exception? = null
        for (t in tries) {
            try {
                bindVideo(cameraProvider, owner, selector, preview, t)
                observeCamera(owner)
                return
            } catch (e: Exception) {
                Log.w(TAG, "Video settings not supported: $t", e)
                if (problem == null) problem = e
                cameraProvider.unbindAll()
                overlayEffect?.close()
                overlayEffect = null
                // Left empty, so the record button says the camera isn't ready instead of doing nothing.
                videoCapture = null
                videoStampActive = false
            }
        }
        throw problem ?: IllegalStateException("no video settings to try")
    }

    /** One way to set the camera up for video. A null [shape] takes whatever the camera offers. */
    private data class VideoTry(val quality: Quality, val shape: Int?, val stamp: Boolean)

    private fun bindVideo(
        cameraProvider: ProcessCameraProvider,
        owner: LifecycleOwner,
        selector: CameraSelector,
        preview: Preview,
        t: VideoTry,
    ) {
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(t.quality, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
            .apply { if (t.shape != null) setAspectRatio(t.shape) }
            .build()
        videoRotation = targetRotation
        val video = VideoCapture.Builder(recorder).setTargetRotation(targetRotation).build()
        val group = UseCaseGroup.Builder().addUseCase(preview).addUseCase(video)
        if (t.stamp) {
            val effect = OverlayEffect(
                CameraEffect.VIDEO_CAPTURE,
                0,
                overlayHandler
            ) { error -> Log.w(TAG, "Video stamp overlay error", error) }
            effect.setOnDrawListener { frame -> drawVideoStamp(frame) }
            overlayEffect = effect
            group.addEffect(effect)
        }
        camera = cameraProvider.bindToLifecycle(owner, selector, group.build())
        videoCapture = video
        videoStampActive = t.stamp
    }

    private fun observeCamera(owner: LifecycleOwner) {
        // Also runs when the app comes back to the screen, since the camera is opened again then.
        camera?.cameraInfo?.cameraState?.observe(owner) { state ->
            val code = state.error?.code
            if (code != lastErrorCode) {
                lastErrorCode = code
                // CameraX retries this one by itself, so it isn't worth a message.
                if (code != null && code != CameraState.ERROR_OTHER_RECOVERABLE_ERROR) onCameraError?.invoke(code)
            }
            if (state.type != CameraState.Type.OPEN) return@observe
            if (videoCapture != null && flash == FlashOption.ON) camera?.cameraControl?.enableTorch(true)
            if (exposure != 0) setExposure(exposure)
        }
        camera?.cameraInfo?.zoomState?.observe(owner) { state ->
            onZoomChanged?.invoke(state.minZoomRatio, state.maxZoomRatio, state.zoomRatio)
        }
    }

    /** Draws the current stamp on a video frame, rotated so it is upright in the saved video. */
    private fun drawVideoStamp(frame: Frame): Boolean {
        val canvas = frame.overlayCanvas
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        val info = camera?.cameraInfo ?: return true
        val bufferW = frame.size.width
        val bufferH = frame.size.height

        // How the effect buffer is rotated relative to the sensor.
        val pts = framePoints
        pts[0] = 0f; pts[1] = 0f; pts[2] = 1f; pts[3] = 0f
        frame.sensorToBufferTransform.mapPoints(pts)
        val angle = Math.toDegrees(atan2((pts[3] - pts[1]).toDouble(), (pts[2] - pts[0]).toDouble()))
        val bufferRotation = (((angle / 90.0).roundToInt() * 90) % 360 + 360) % 360
        val sensorRotation = info.getSensorRotationDegrees(videoRotation)
        val rotation = ((sensorRotation - bufferRotation) % 360 + 360) % 360

        val uprightW = if (rotation % 180 == 0) bufferW else bufferH
        val uprightH = if (rotation % 180 == 0) bufferH else bufferW
        val stamp = stampProvider?.invoke(StampRenderer.stampWidth(uprightW, uprightH), minOf(uprightW, uprightH), uprightH) ?: return true

        val m = frameMatrix
        m.setRotate(-rotation.toFloat())
        val bounds = frameBounds
        bounds.set(0f, 0f, uprightW.toFloat(), uprightH.toFloat())
        m.mapRect(bounds)
        m.postTranslate(-bounds.left, -bounds.top)
        canvas.save()
        canvas.concat(m)
        canvas.drawBitmap(
            stamp,
            stampAlign.leftOf(uprightW, stamp.width),
            if (stampAtTop) 0f else (uprightH - stamp.height).toFloat(),
            null,
        )
        canvas.restore()
        return true
    }

    /** Takes a photo and returns it upright. */
    suspend fun takePhoto(): Bitmap = suspendCancellableCoroutine { cont ->
        val capture = imageCapture
        if (capture == null) {
            cont.resumeWithException(IllegalStateException("Camera is not ready yet"))
            return@suspendCancellableCoroutine
        }
        capture.takePicture(captureExecutor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val bitmap = image.toBitmap()
                    val rotation = image.imageInfo.rotationDegrees
                    image.close()
                    if (cont.isActive) cont.resume(rotate(bitmap, rotation))
                } catch (t: Throwable) {
                    image.close()
                    if (cont.isActive) cont.resumeWithException(t)
                }
            }

            override fun onError(exception: ImageCaptureException) {
                if (cont.isActive) cont.resumeWithException(exception)
            }
        })
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    @SuppressLint("MissingPermission")
    fun startRecording(output: OutputOptions, withAudio: Boolean, onEvent: (VideoRecordEvent) -> Unit): Boolean {
        val video = videoCapture ?: return false
        if (activeRecording != null) return false
        val pending = when (output) {
            is MediaStoreOutputOptions -> video.output.prepareRecording(context, output)
            is FileOutputOptions -> video.output.prepareRecording(context, output)
            else -> return false
        }
        turnVideo(video)
        val prepared = if (withAudio) pending.withAudioEnabled() else pending
        activeRecording = prepared.start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                activeRecording = null
                // The phone may have been turned while recording.
                videoCapture?.let(::turnVideo)
            }
            onEvent(event)
        }
        return true
    }

    private fun turnVideo(video: VideoCapture<Recorder>) {
        videoRotation = targetRotation
        video.targetRotation = targetRotation
    }

    fun stopRecording() {
        activeRecording?.stop()
    }

    fun setFlash(option: FlashOption) {
        flash = option
        imageCapture?.flashMode = option.toImageCaptureFlash()
        if (videoCapture != null) camera?.cameraControl?.enableTorch(option == FlashOption.ON)
    }

    fun setTargetRotation(rotation: Int) {
        if (rotation == targetRotation) return
        targetRotation = rotation
        imageCapture?.targetRotation = rotation
        // Rotation for a running recording is fixed when it starts.
        if (activeRecording == null) videoCapture?.let(::turnVideo)
    }

    /** Sets zoom and returns the ratio actually applied. */
    fun setZoom(ratio: Float): Float {
        val state = camera?.cameraInfo?.zoomState?.value ?: return 1f
        val clamped = ratio.coerceIn(state.minZoomRatio, state.maxZoomRatio)
        camera?.cameraControl?.setZoomRatio(clamped)
        return clamped
    }

    /** The exposure steps this camera allows, or null when it has no exposure control. */
    fun exposureRange(): ExposureRange? {
        val state = camera?.cameraInfo?.exposureState ?: return null
        if (!state.isExposureCompensationSupported) return null
        val range = state.exposureCompensationRange
        return ExposureRange(range.lower, range.upper, state.exposureCompensationStep.toFloat())
    }

    /** Sets exposure compensation in camera steps (see [ExposureRange.stepEv]). */
    fun setExposure(index: Int) {
        val range = exposureRange() ?: return
        exposure = index.coerceIn(range.min, range.max)
        camera?.cameraControl?.setExposureCompensationIndex(exposure)
    }

    /** False on most front cameras. */
    fun hasFlash(): Boolean = camera?.cameraInfo?.hasFlashUnit() ?: false

    fun maxZoom(): Float = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f

    fun minZoom(): Float = camera?.cameraInfo?.zoomState?.value?.minZoomRatio ?: 1f

    /** Current zoom ratio as the camera reports it. */
    fun currentZoom(): Float = camera?.cameraInfo?.zoomState?.value?.zoomRatio ?: 1f

    fun focusAt(previewView: PreviewView, x: Float, y: Float) {
        val point = previewView.meteringPointFactory.createPoint(x, y)
        camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
    }

    fun release() {
        activeRecording?.stop()
        activeRecording = null
        // Only what this screen uses. The app may be open again already, with the camera on its new screen.
        provider?.unbind(*listOfNotNull(livePreview, imageCapture, videoCapture).toTypedArray())
        overlayEffect?.close()
        overlayEffect = null
    }

    private fun FlashOption.toImageCaptureFlash(): Int = when (this) {
        FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
        FlashOption.ON -> ImageCapture.FLASH_MODE_ON
        FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
    }

    private companion object {
        const val TAG = "GeoImageCamera"

        // Shared by every camera screen and never stopped. The camera can still hand over a result after its
        // screen has closed, and a stopped thread would crash the app then. Waiting costs nothing.
        val captureExecutor: ExecutorService by lazy { Executors.newSingleThreadExecutor() }
        val overlayHandler by lazy { Handler(HandlerThread("geoimage-stamp-overlay").apply { start() }.looper) }
    }
}

/** True when there is a video to keep, including one cut short by leaving the app or running out of space. */
fun VideoRecordEvent.Finalize.hasUsableVideo(): Boolean = when (error) {
    VideoRecordEvent.Finalize.ERROR_NONE,
    VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE,
    VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE,
    VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED,
    VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED -> outputResults.outputUri != Uri.EMPTY
    else -> false
}

/** Why there is no video, in words. */
fun VideoRecordEvent.Finalize.problem(): String = when (error) {
    VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> "the recording was too short"
    VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> "your phone is out of storage"
    else -> "camera error $error"
}

/** Exposure compensation limits in camera steps; one step is [stepEv] EV. */
data class ExposureRange(val min: Int, val max: Int, val stepEv: Float)

private fun VideoQuality.toCameraQuality(): Quality = when (this) {
    VideoQuality.HD -> Quality.HD
    VideoQuality.FHD -> Quality.FHD
    VideoQuality.UHD -> Quality.UHD
}
