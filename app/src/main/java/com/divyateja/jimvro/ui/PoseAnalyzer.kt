package com.divyateja.jimvro.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.core.content.ContextCompat
import com.divyateja.jimvro.domain.Joint
import com.divyateja.jimvro.domain.Movement
import com.divyateja.jimvro.domain.RepTracker
import com.divyateja.jimvro.domain.TrackingState
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import java.io.Closeable
import java.util.concurrent.Executors

// CameraX keeps only the latest frame. VIDEO mode keeps inference and cleanup on one worker.
internal class PoseAnalyzer(
    private val context: Context,
    movement: Movement,
    private val analysis: ImageAnalysis,
    private val onFrame: (List<Joint>, TrackingState) -> Unit,
    private val onFailure: () -> Unit,
) : ImageAnalysis.Analyzer, Closeable {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = ContextCompat.getMainExecutor(context)
    private val tracker = RepTracker(movement)
    private var nextFrameMs = 0L
    private var detector: PoseLandmarker? = null
    @Volatile private var closed = false

    fun start() = analysis.setAnalyzer(worker, this)

    private fun openDetector(): PoseLandmarker {
        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumPoses(2)
            .build()
        return PoseLandmarker.createFromOptions(context, options)
    }

    override fun analyze(image: ImageProxy) {
        try {
            if (closed) return
            val model = detector ?: openDetector().also { detector = it }
            val time = image.imageInfo.timestamp / 1_000_000L
            if (time < nextFrameMs) return
            val crop = image.cropRect
            val source = image.toBitmap()
            // Preview and analyzer share the same CameraX viewport. Mirror only the overlay.
            val matrix = Matrix().apply { postRotate(image.imageInfo.rotationDegrees.toFloat()) }
            val upright = Bitmap.createBitmap(source, crop.left, crop.top, crop.width(), crop.height(), matrix, false)
            if (source !== upright) source.recycle()
            val aspect = upright.width.toFloat() / upright.height
            val points = BitmapImageBuilder(upright).build().use { input ->
                model.detectForVideo(input, time).landmarks().singleOrNull()?.map {
                    Joint(it.x(), it.y(), minOf(it.visibility().orElse(0f), it.presence().orElse(0f)))
                }.orEmpty()
            }
            // Slow down while waiting for someone to enter the frame.
            nextFrameMs = time + if (points.isEmpty()) 200 else 45
            val state = tracker.frame(points, aspect, time)
            main.execute { if (!closed) onFrame(points, state) }
        } catch (_: Exception) {
            main.execute { if (!closed) onFailure() }
        } catch (_: LinkageError) {
            main.execute { if (!closed) onFailure() }
        } finally {
            image.close()
        }
    }

    override fun close() {
        closed = true
        analysis.clearAnalyzer()
        worker.execute { detector?.close() }
        worker.shutdown()
    }
}
