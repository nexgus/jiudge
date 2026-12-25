package io.github.nexgus.jiudge.service.video

import android.graphics.Bitmap
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.places.Place
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File
import java.time.ZoneId

/** 一部影片中, 繪製之前決定的全部內容. */
internal class VideoScene private constructor(
    val mesh: TerrainMesh,
    val route: VideoRoute,
    val timeline: VideoTimeline,
    val cameras: VideoCameras,
    private val overlay: VideoOverlay,
) {
    init {
        overlay.prepare(shot(0))
    }

    /** 第 [frame] 格的時刻與視角. */
    fun shot(frame: Int): VideoShot {
        val moment = timeline.moment(frame)
        val camera = cameras.at(moment)
        val fraction = moment.advanced / timeline.advanceS
        val whole =
            if (moment.phase ==
                VideoPhase.INTRO
            ) {
                smoothStep((VideoTimeline.INTRO_S - moment.elapsed) / VideoTimeline.CLEAR_S)
            } else {
                0.0
            }
        return VideoShot(moment, camera, fraction, camera.project(route.positionAt(fraction)), whole)
    }

    /** 疊在地形上的圖片, 由下而上排列. 須依格的順序呼叫. */
    fun items(shot: VideoShot): List<OverlayItem> = overlay.items(shot)

    companion object {
        private const val OVERVIEW_LEFT = 110.0
        private const val OVERVIEW_RIGHT = 970.0
        private const val INTRO_BOTTOM = 1_500.0
        private const val OUTRO_TOP = 410.0

        /** 片頭與片尾中, 軌跡與文字方塊的間距. */
        private const val TITLE_GAP = 130.0
        private const val CARD_GAP = 50.0

        /**
         * 讀取高程資料, 決定視角與文字. 不可在主執行緒呼叫.
         *
         * @param places 全部的地點, 地點索引未備妥時為空.
         * @param loadPhoto 見 [VideoOverlay].
         */
        suspend fun prepare(
            snapshot: VideoSnapshot,
            timeline: VideoTimeline,
            samples: RouteSamples,
            photoPositions: List<Double>,
            builder: TerrainMeshBuilder,
            dem: DemElevation,
            places: List<Place>,
            zone: ZoneId,
            dispatcher: CoroutineDispatcher,
            log: StepLog,
            loadPhoto: (File, Int) -> Bitmap,
        ): VideoScene {
            val path = snapshot.path
            val terrain = log.measure("elevation") { builder.terrain(dem) }
            val grid = terrain.grid
            val content =
                log.measure("statistics") {
                    val times = shownTimes(path)
                    val stats = TraceStatsCalculator.compute(path.parts(), times, times?.let { path.sections.map { it.endedAt } }, dem)
                    val elevations =
                        if (terrain.isReadable) {
                            samples.points.map { (dem.elevationAt(it.latitude, it.longitude) as? Elevation.Value)?.meters }
                        } else {
                            null
                        }
                    VideoContent.of(path, stats, samples, elevations, zone)
                }
            val text = VideoText()
            val cards = VideoCards(content, text)
            val route = VideoRoute(samples, grid)
            val cameras =
                log.measure("camera") {
                    VideoCameraPlanner(route, grid, builder.distanceM, timeline.advanceS).plan(
                        introArea = Area(OVERVIEW_LEFT, cards.titleArea.bottom + TITLE_GAP, OVERVIEW_RIGHT, INTRO_BOTTOM),
                        outroArea = Area(OVERVIEW_LEFT, OUTRO_TOP, OVERVIEW_RIGHT, cards.cardArea.top - CARD_GAP),
                        dispatcher = dispatcher,
                    )
                }
            return log.measure("overlay") {
                val peaks =
                    PeakLabels(
                        Peak.of(places, builder.plane, grid),
                        grid,
                        builder.distanceM,
                    ) { label, size -> text.width(label, VideoMarks.peakStyle(size)) }
                val overlay =
                    VideoOverlay(
                        route,
                        grid,
                        cameras,
                        content,
                        cards,
                        text,
                        peaks,
                        snapshot.photos,
                        photoPositions,
                        loadPhoto,
                    )
                VideoScene(TerrainMesh(grid), route, timeline, cameras, overlay)
            }
        }
    }
}
