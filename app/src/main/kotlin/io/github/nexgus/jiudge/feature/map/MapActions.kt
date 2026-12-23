package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.map.SymbolCandidate

/** 使用者在地圖畫面上的操作. */
internal interface MapActions {
    fun openMenu()

    fun closeMenu()

    fun openPreflight()

    fun openMapUpdate()

    fun openDialog(dialog: MapDialog)

    fun onIdentifyKey()

    fun openSearch()

    fun onDirectionKey()

    fun onLocationKey()

    /** 查詢準心所在之處的符號. */
    fun identify()

    fun selectCandidate(candidate: SymbolCandidate)

    fun closeSymbol()

    fun closeCard()

    fun backToResults()

    fun copyCoordinate(text: String)

    /** 點選整條 banner. */
    fun onBanner(kind: MapBannerKind)

    fun cancelUpdate()
}
