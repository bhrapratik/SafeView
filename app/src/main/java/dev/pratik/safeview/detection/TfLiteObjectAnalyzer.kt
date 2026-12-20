package dev.pratik.safeview.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetectorResult
import java.io.Closeable

/**
 * CameraX analyzer running EfficientDet-Lite0 (TFLite) via MediaPipe.
 * Create OFF the main thread when using GPU (delegate init compiles shaders).
 */
class TfLiteObjectAnalyzer(
    context: Context,
    requestedDelegate: Delegate = Delegate.CPU,
    private val onResult: (DetectionFrame) -> Unit
) : ImageAnalysis.Analyzer, Closeable {

    /** What is ACTUALLY running (GPU may fall back to CPU). */
    val activeDelegate: Delegate

    private val detector: ObjectDetector

    init {
        var used = requestedDelegate
        detector = try {
            create(context, requestedDelegate)
        } catch (e: Exception) {
            if (requestedDelegate == Delegate.GPU) {
                Log.w(TAG, "GPU delegate failed, falling back to CPU", e)
                used = Delegate.CPU
                create(context, Delegate.CPU)
            } else throw e
        }
        activeDelegate = used
        Log.d(TAG, "Detector ready on $activeDelegate")
    }

    private fun create(context: Context, delegate: Delegate): ObjectDetector =
        ObjectDetector.createFromOptions(
            context,
            ObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(
                    BaseOptions.builder()
                        .setModelAssetPath(MODEL)
                        .setDelegate(delegate)
                        .build()
                )
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setScoreThreshold(0.4f)
                .setMaxResults(5)
                .setResultListener { result, input -> onDetections(result, input) }
                .setErrorListener { e -> Log.e(TAG, "Detection failed", e) }
                .build()
        )

    override fun analyze(imageProxy: ImageProxy) {
        val frameTimeMs = SystemClock.uptimeMillis()
        val rotation = imageProxy.imageInfo.rotationDegrees
        val bitmap = imageProxy.use { it.toBitmap() }          // copy out, release camera buffer now
        val upright = if (rotation == 0) bitmap else bitmap.rotate(rotation)
        detector.detectAsync(BitmapImageBuilder(upright).build(), frameTimeMs)
    }

    private fun onDetections(result: ObjectDetectorResult, input: MPImage) {
        val objects = result.detections().map { d ->
            val best = d.categories().maxByOrNull { it.score() }
            val r = d.boundingBox()
            Detection(
                box = BoundingBox(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt()),
                label = best?.categoryName(),
                confidence = best?.score()
            )
        }
        onResult(
            DetectionFrame(
                objects = objects,
                imageWidth = input.width,
                imageHeight = input.height,
                latencyMs = SystemClock.uptimeMillis() - result.timestampMs(),
                timestampMs = result.timestampMs()
            )
        )
    }

    override fun close() = detector.close()

    private fun Bitmap.rotate(degrees: Int): Bitmap =
        Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(degrees.toFloat()) }, true)

    private companion object {
        const val TAG = "TfLiteObjectAnalyzer"
        const val MODEL = "efficientdet_lite0.tflite"
    }
}