package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.places.Place
import org.mapsforge.core.model.LatLong

/** 地圖畫面的狀態 (PES 表 11-3). */
enum class MapMode { MAP, IDENTIFY }

/** 由地點搜尋選擇的地點或座標. */
sealed interface PickedPlace {
    val at: LatLong

    data class Named(
        val place: Place,
    ) : PickedPlace {
        override val at: LatLong get() = place.at
    }

    data class Typed(
        val reading: CoordinateReading,
    ) : PickedPlace {
        override val at: LatLong get() = reading.point
    }
}

/** 地圖狀態中的卡片 (PES 表 11-4). 同一時間只有一個. */
sealed interface MapCard {
    val at: LatLong

    data class PlaceCard(
        val picked: PickedPlace,
    ) : MapCard {
        override val at: LatLong get() = picked.at
    }

    data class CoordinateCard(
        override val at: LatLong,
    ) : MapCard
}

/** 只屬於地圖畫面的對話框. */
enum class MapDialog { LOCATION_INFO, SETTINGS, ABOUT }

/**
 * 地圖畫面中隨使用者的操作改變的內容. 各函數為 PES 表 11-5 的一個事件, 回傳事件之後的內容.
 *
 * @property symbol 符號卡顯示的符號.
 * @property candidates 候選清單, 沒有清單時為空.
 */
data class MapUi(
    val mode: MapMode = MapMode.MAP,
    val card: MapCard? = null,
    val dialog: MapDialog? = null,
    val isMenuOpen: Boolean = false,
    val isSearchOpen: Boolean = false,
    val isHidden: Boolean = false,
    val symbol: SymbolCandidate? = null,
    val candidates: List<SymbolCandidate> = emptyList(),
) {
    /** 地圖狀態中單擊地圖. */
    fun tapped(onMarker: Boolean): MapUi =
        when {
            isHidden -> copy(isHidden = false)
            onMarker -> copy(dialog = MapDialog.LOCATION_INFO)
            card != null -> copy(card = null)
            else -> copy(isHidden = true)
        }

    fun longPressed(
        at: LatLong,
        onMarker: Boolean,
    ): MapUi = if (mode != MapMode.MAP || onMarker) this else copy(card = MapCard.CoordinateCard(at), isHidden = false)

    fun identifyKeyPressed(): MapUi =
        when (mode) {
            MapMode.MAP -> copy(mode = MapMode.IDENTIFY, card = null, isHidden = false)
            MapMode.IDENTIFY -> leftIdentify()
        }

    fun identified(found: List<SymbolCandidate>): MapUi =
        when {
            mode != MapMode.IDENTIFY -> this
            found.size == 1 -> copy(symbol = found.single(), candidates = emptyList())
            else -> copy(symbol = null, candidates = found)
        }

    fun picked(place: PickedPlace): MapUi = copy(card = MapCard.PlaceCard(place), isSearchOpen = false, isHidden = false)

    fun backToResults(): MapUi = copy(card = null, isSearchOpen = true)

    /** 按返回鍵. 選單, 對話框與候選清單自行處理返回鍵, 不在此列. 沒有可以收起或離開者時為 null, 這時離開 Jiudge. */
    fun back(): MapUi? =
        when {
            isSearchOpen -> copy(isSearchOpen = false)
            mode == MapMode.IDENTIFY && symbol != null -> copy(symbol = null)
            mode == MapMode.IDENTIFY -> leftIdentify()
            card != null -> copy(card = null)
            isHidden -> copy(isHidden = false)
            else -> null
        }

    private fun leftIdentify() = copy(mode = MapMode.MAP, symbol = null, candidates = emptyList())
}
