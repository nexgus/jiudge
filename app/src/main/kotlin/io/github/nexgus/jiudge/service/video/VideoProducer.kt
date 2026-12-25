package io.github.nexgus.jiudge.service.video

import android.opengl.GLES30
import android.os.Process
import android.os.SystemClock
import android.util.Log
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.places.PlaceIndex
import io.github.nexgus.jiudge.core.storage.SafeWrite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.time.ZoneId
import java.util.concurrent.Executors

/** 各步驟的耗時的紀錄. */
internal fun interface StepLog {
    fun write(
        step: String,
        ms: Long,
    )
}

internal inline fun <T> StepLog.measure(
    step: String,
    block: () -> T,
): T {
    val from = System.nanoTime()
    return block().also { write(step, (System.nanoTime() - from) / 1_000_000) }
}

/**
 * 製作一部影片 (AD-15).
 *
 * OpenGL ES 的環境與編碼器由一個專用的執行緒持有, 貼圖的繪製與視角的決定同時在其他執行緒進行.
 * 全部的執行緒皆為背景的優先順序, 使製作不拖慢畫面與錄製 (PIS §7.4).
 *
 * @param album 尋找選取的照片.
 * @param dir 這次製作專用的暫存資料夾, 由呼叫者刪除.
 * @param onPercent 進度改變時呼叫, 執行緒不固定.
 */
internal class VideoProducer(
    private val album: PhotoAlbum,
    private val reader: PhotoReader,
    private val dir: File,
    private val onPercent: (Int) -> Unit,
) {
    private val log = StepLog { step, ms -> Log.i(TAG, "$step: $ms ms") }

    /**
     * 製作影片並複製到匯出子資料夾, 以暫存名稱存放. 呼叫者以 [SafeWrite.publish] 使它成為 [target].
     *
     * @param photos 選取的照片.
     */
    suspend fun produce(
        file: String,
        lengthSec: Int,
        photos: Set<PhotoKey>,
        target: File,
    ): File {
        val from = SystemClock.elapsedRealtime()
        val gl = backgroundThreads("video-gl", 1)
        val workers = backgroundThreads("video-worker", Runtime.getRuntime().availableProcessors().coerceIn(MIN_WORKERS, MAX_WORKERS))
        var temp: File? = null
        try {
            val video = File(dir, "video.mp4")
            val snapshot = withContext(workers) { log.measure("snapshot") { VideoSnapshot.take(file, photos, dir, album, reader) } }
            val progress = encode(snapshot, lengthSec, video, gl, workers)
            withContext(workers) {
                val context = currentCoroutineContext()
                temp = log.measure("publish") { SafeWrite.writeTemp(target) { out -> video.copyTo(out) { context.ensureActive() } } }
            }
            progress.advance(VideoStep.PUBLISH)
            Log.i(TAG, "total: ${SystemClock.elapsedRealtime() - from} ms, video ${video.length()} bytes")
            return temp!!
        } catch (e: CancellationException) {
            temp?.delete()
            throw e
        } finally {
            gl.close()
            workers.close()
        }
    }

    private suspend fun encode(
        snapshot: VideoSnapshot,
        lengthSec: Int,
        video: File,
        gl: CoroutineDispatcher,
        workers: CoroutineDispatcher,
    ): VideoProgress =
        coroutineScope {
            val parts = snapshot.path.parts()
            val bounds = boundsOf(parts)
            val samples = RouteSamples.of(parts, LocalPlane(bounds.centerPoint))
            val builder = TerrainMeshBuilder(bounds, chaseDistance(samples))
            val positions = snapshot.photos.map { photoFraction(snapshot.path.sections, samples, it.takenAt) }
            // 推進的次序為位置的先後, 同一位置者依拍攝的先後.
            val order = positions.indices.sortedBy { positions[it] }
            val ordered = VideoSnapshot(snapshot.path, order.map { snapshot.photos[it] })
            val fractions = order.map { positions[it] }
            val timeline = VideoTimeline(lengthSec, fractions, ordered.photos.map { VideoTimeline.photoSeconds(it.description) })
            val progress = VideoProgress(timeline.frames.toDouble() / VideoFrame.FPS, onPercent)
            Log.i(
                TAG,
                "route ${samples.totalM.toInt()} m, distance ${builder.distanceM.toInt()} m, grid ${builder.spacing()} m, ${timeline.frames} frames",
            )
            val scene =
                async(workers) {
                    VideoScene
                        .prepare(
                            ordered,
                            timeline,
                            samples,
                            fractions,
                            builder,
                            DemElevation(),
                            PlaceIndex.places().orEmpty(),
                            ZoneId.systemDefault(),
                            workers,
                            log,
                            reader::load,
                        ).also { progress.advance(VideoStep.SCENE) }
                }
            withContext(gl) {
                val encoder = log.measure("encoder") { VideoEncoder(video) }
                try {
                    draw(encoder, builder, scene, progress, workers)
                } finally {
                    encoder.release()
                }
            }
            progress
        }

    private suspend fun draw(
        encoder: VideoEncoder,
        builder: TerrainMeshBuilder,
        prepared: Deferred<VideoScene>,
        progress: VideoProgress,
        workers: CoroutineDispatcher,
    ) {
        val renderer = log.measure("renderer") { VideoRenderer(builder.plane, builder.distanceM, builder.radiusM) }
        builder.textures(renderer.maxTextureSide).forEachIndexed { i, spec ->
            // 記憶體中同時只有一張貼圖的圖片.
            val texture =
                withContext(workers) { log.measure("texture $i ${spec.width}x${spec.height} z${spec.zoom}") { builder.draw(spec) } }
            try {
                log.measure("upload $i") {
                    renderer.terrain.setTexture(i, texture.spec, texture.bitmap)
                    GLES30.glFinish()
                }
            } finally {
                texture.bitmap.recycle()
            }
            progress.advance(TEXTURE_STEPS[i])
        }
        val scene = log.measure("wait for scene") { prepared.await() }
        log.measure("mesh ${scene.mesh.columns}x${scene.mesh.rows}") {
            renderer.terrain.setMesh(scene.mesh)
            renderer.setRoute(scene.route, maxOf(scene.cameras.intro.distance, scene.cameras.outro.distance))
            GLES30.glFinish()
        }
        progress.advance(VideoStep.TERRAIN)
        val frames = scene.timeline.frames
        log.measure("$frames frames") {
            for (frame in 0 until frames) {
                currentCoroutineContext().ensureActive()
                val shot = scene.shot(frame)
                renderer.draw(shot, scene.items(shot))
                if (frame % FRAMES_PER_CHECK == 0) checkGl("frame $frame")
                encoder.submit(frame)
                progress.advance(VideoStep.FRAMES, (frame + 1.0) / frames)
            }
        }
        log.measure("finish") { encoder.finish() }
    }

    private fun backgroundThreads(
        name: String,
        count: Int,
    ): ExecutorCoroutineDispatcher =
        Executors
            .newFixedThreadPool(count) { task ->
                Thread({
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                    task.run()
                }, name)
            }.asCoroutineDispatcher()

    private fun File.copyTo(
        out: OutputStream,
        beforeEach: () -> Unit,
    ) = inputStream().use { from ->
        val buffer = ByteArray(COPY_BYTES)
        while (true) {
            beforeEach()
            val count = from.read(buffer)
            if (count < 0) break
            out.write(buffer, 0, count)
        }
    }

    private companion object {
        const val TAG = "VideoProducer"
        const val MIN_WORKERS = 2
        const val MAX_WORKERS = 6
        const val FRAMES_PER_CHECK = 150
        const val COPY_BYTES = 1 shl 20
        val TEXTURE_STEPS = listOf(VideoStep.NEAR_TEXTURE, VideoStep.MIDDLE_TEXTURE, VideoStep.FAR_TEXTURE)
    }
}
