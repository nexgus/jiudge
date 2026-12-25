package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.feature.planning.PlanKey

/** 使用者在地圖畫面上的操作. */
internal interface MapActions {
    fun openMenu()

    fun closeMenu()

    fun openPreflight()

    fun openMapUpdate()

    fun openDialog(dialog: MapDialog)

    fun onIdentifyKey()

    fun openSearch()

    fun onPhotosKey()

    fun onMileageKey()

    fun onSlopeKey()

    fun onTrailsKey()

    fun onDirectionKey()

    fun onLocationKey()

    fun startRecording()

    /** 按錄製狀態列. */
    fun onRecordingBar()

    fun pauseRecording()

    fun resumeRecording()

    fun endRecording()

    fun openRecordingStats()

    fun startPlan()

    fun startMeasure()

    fun openFiles()

    fun onRoutesKey()

    /** 編輯與量測中的按鍵列. */
    fun onPlanKey(key: PlanKey)

    /** 查詢準心所在之處的符號. */
    fun identify()

    fun selectCandidate(candidate: SymbolCandidate)

    fun closeSymbol()

    fun closeCard()

    fun backToResults()

    fun openRouteStats()

    fun nextPass()

    /** 把路線卡所說明的路線存成圖片. */
    fun saveRouteImage()

    /** 把路線卡所說明的錄製軌跡製作成影片. */
    fun makeRouteVideo()

    fun editRoute()

    /** 接續路線卡所說明的錄製軌跡. */
    fun continueRoute()

    fun closeRoute()

    /** 點選路線清單的一列. */
    fun openRoute(id: Long)

    fun closeAllRoutes()

    fun copyCoordinate(text: String)

    /** 點選整條 banner. */
    fun onBanner(kind: MapBannerKind)

    fun cancelVideo()

    fun cancelUpdate()
}
