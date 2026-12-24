package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.geo.CoordinateReading
import io.github.nexgus.jiudge.core.map.SymbolCandidate
import io.github.nexgus.jiudge.core.places.Place
import io.github.nexgus.jiudge.feature.planning.PlanMode
import io.github.nexgus.jiudge.feature.transfer.MapMode
import org.mapsforge.core.model.LatLong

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

/** 地圖狀態中的卡片與面板 (PES 表 11-4). 同一時間只有一個. */
sealed interface MapCard {
    /** 說明地圖上一處的卡片, 該處以圖釘標示. */
    sealed interface Pinned : MapCard {
        val at: LatLong
    }

    data class PlaceCard(
        val picked: PickedPlace,
    ) : Pinned {
        override val at: LatLong get() = picked.at
    }

    data class CoordinateCard(
        override val at: LatLong,
    ) : Pinned

    /** 路線卡. [id] 為 [OpenedPath.id]. [isFromList] 為由路線清單開啟, 收起時回到清單. */
    data class RouteCard(
        val id: Long,
        val isFromList: Boolean = false,
    ) : MapCard

    /** 路線清單. */
    data object RouteList : MapCard

    /** 錄製面板. */
    data object RecordingPanel : MapCard
}

/** 只屬於地圖畫面的對話框. */
enum class MapDialog { LOCATION_INFO, SETTINGS, ABOUT }

/** 單擊地圖狀態中的地圖時, 該處的內容. */
sealed interface MapHit {
    data object Marker : MapHit

    /** [ids] 為已開啟的路線, 由上而下排列, 至少一條. */
    data class Routes(
        val ids: List<Long>,
    ) : MapHit

    data object Blank : MapHit
}

/**
 * 地圖畫面中隨使用者的操作改變的內容, 不含編輯與量測的內容. 各函數為 PES 表 11-5 的一個事件, 回傳事件之後的內容.
 *
 * @property isIdentifying 符號說明模式.
 * @property symbol 符號卡顯示的符號.
 * @property candidates 候選清單, 沒有清單時為空.
 * @property choices "選擇路線" 對話框列出的路線, 沒有對話框時為空.
 * @property pin 編輯與量測中, 由搜尋選擇的地點.
 */
data class MapUi(
    val isIdentifying: Boolean = false,
    val card: MapCard? = null,
    val dialog: MapDialog? = null,
    val isMenuOpen: Boolean = false,
    val isSearchOpen: Boolean = false,
    val isHidden: Boolean = false,
    val symbol: SymbolCandidate? = null,
    val candidates: List<SymbolCandidate> = emptyList(),
    val choices: List<Long> = emptyList(),
    val pin: PickedPlace? = null,
) {
    val hasDialog: Boolean get() = dialog != null || candidates.isNotEmpty() || choices.isNotEmpty()

    /** 地圖畫面的狀態. [plan] 為編輯或量測, 皆不在其中時為 null. */
    internal fun mode(plan: PlanMode?): MapMode =
        when (plan) {
            PlanMode.EDITING -> MapMode.EDITING
            PlanMode.MEASURE -> MapMode.MEASURE
            null -> if (isIdentifying) MapMode.SYMBOL else MapMode.MAP
        }

    /** 地圖狀態中單擊地圖. */
    fun tapped(hit: MapHit): MapUi =
        when {
            isHidden -> copy(isHidden = false)
            hit is MapHit.Marker -> copy(dialog = MapDialog.LOCATION_INFO)
            hit is MapHit.Routes && hit.ids.size > 1 -> copy(choices = hit.ids)
            hit is MapHit.Routes -> routeSelected(hit.ids.single())
            card != null -> copy(card = null)
            else -> copy(isHidden = true)
        }

    /** 地圖狀態中長按地圖. */
    fun longPressed(
        at: LatLong,
        onMarker: Boolean,
    ): MapUi = if (onMarker) this else copy(card = MapCard.CoordinateCard(at), isHidden = false)

    /** 選擇一條已開啟的路線, 顯示它的路線卡. */
    fun routeSelected(
        id: Long,
        isFromList: Boolean = false,
    ): MapUi = copy(card = MapCard.RouteCard(id, isFromList), isHidden = false, isSearchOpen = false, choices = emptyList())

    fun routesKeyPressed(): MapUi = copy(card = if (card == MapCard.RouteList) null else MapCard.RouteList)

    fun recordingBarPressed(): MapUi = copy(card = if (card == MapCard.RecordingPanel) null else MapCard.RecordingPanel)

    /** 錄製結束, 錄製面板隨之收起. */
    fun recordingEnded(): MapUi = if (card == MapCard.RecordingPanel) copy(card = null) else this

    /** 已開啟的路線改變為 [ids]. 路線卡所說明的路線已關閉時收起, 由清單開啟者回到清單, 清單沒有路線時一併收起. */
    fun routesChanged(ids: Set<Long>): MapUi {
        val shown = card
        val kept =
            when {
                shown is MapCard.RouteCard && shown.id !in ids -> MapCard.RouteList.takeIf { shown.isFromList && ids.isNotEmpty() }
                shown == MapCard.RouteList && ids.isEmpty() -> null
                else -> shown
            }
        return copy(card = kept, choices = choices.filter { it in ids })
    }

    /** 進入或離開編輯與量測. 先前狀態的卡片, 搜尋與圖釘皆移除, 按鍵恢復顯示. */
    fun planningChanged(): MapUi = MapUi()

    fun identifyKeyPressed(): MapUi = if (isIdentifying) leftIdentify() else copy(isIdentifying = true, card = null, isHidden = false)

    fun identified(found: List<SymbolCandidate>): MapUi =
        when {
            !isIdentifying -> this
            found.size == 1 -> copy(symbol = found.single(), candidates = emptyList())
            else -> copy(symbol = null, candidates = found)
        }

    /** 地圖狀態中選擇搜尋的結果. */
    fun picked(place: PickedPlace): MapUi = copy(card = MapCard.PlaceCard(place), isSearchOpen = false, isHidden = false)

    /** 編輯或量測中選擇搜尋的結果. 不顯示地點卡 (PES §4.5). */
    fun pickedWhilePlanning(place: PickedPlace): MapUi = copy(pin = place, isSearchOpen = false)

    fun backToResults(): MapUi = copy(card = null, isSearchOpen = true)

    /**
     * 按返回鍵. 選單, 對話框與候選清單自行處理返回鍵, 編輯與量測由 `PlanEditor` 處理, 不在此列.
     * 沒有可以收起或離開者時為 null, 這時離開 Jiudge.
     */
    fun back(): MapUi? =
        when {
            isSearchOpen -> copy(isSearchOpen = false)
            isIdentifying && symbol != null -> copy(symbol = null)
            isIdentifying -> leftIdentify()
            card is MapCard.RouteCard && card.isFromList -> copy(card = MapCard.RouteList)
            card != null -> copy(card = null)
            isHidden -> copy(isHidden = false)
            else -> null
        }

    private fun leftIdentify() = copy(isIdentifying = false, symbol = null, candidates = emptyList())
}
