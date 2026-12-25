package io.github.nexgus.jiudge.app

import io.github.nexgus.jiudge.core.paths.PhotoKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 統計的對象. */
sealed interface StatsTarget {
    /** 路線子資料夾中的路線檔案. */
    data class Saved(
        val file: String,
    ) : StatsTarget

    /** 本次錄製. */
    data object Recording : StatsTarget

    /** 編輯中的規劃路線. */
    data object Editing : StatsTarget
}

/** 畫面堆疊的一個項目. */
sealed interface Screen {
    data object Download : Screen

    data object Map : Screen

    data object Files : Screen

    data class Stats(
        val target: StatsTarget,
    ) : Screen

    /**
     * 照片檢視畫面. [file] 為路線檔案的指稱, 本次錄製時為 null. [photos] 為所點選的標記代表的照片,
     * [current] 為目前顯示的照片.
     */
    data class Photos(
        val file: String?,
        val photos: List<PhotoKey>,
        val current: PhotoKey,
    ) : Screen

    data object Preflight : Screen
}

/**
 * 畫面堆疊 (PIS §6.3). 只在負責畫面的執行緒上呼叫.
 *
 * 堆疊的底為下載畫面或地圖畫面. 第一個畫面決定之前, 堆疊為空.
 */
class ScreenNavigator {
    private val _stack = MutableStateFlow<List<Screen>>(emptyList())
    val stack: StateFlow<List<Screen>> = _stack.asStateFlow()

    val current: Screen? get() = _stack.value.lastOrNull()

    /** 以 [root] 取代整個堆疊. */
    fun reset(root: Screen) {
        require(root == Screen.Download || root == Screen.Map) { "堆疊的底只能是下載畫面或地圖畫面" }
        _stack.value = listOf(root)
    }

    /** 開啟畫面. 與最上層相同時不重複推入, 使連續點選兩次不會開啟兩層. */
    fun open(screen: Screen) {
        if (_stack.value.isEmpty() || current == screen) return
        _stack.value += screen
    }

    /** 關閉最上層的畫面. 只剩堆疊的底時沒有作用, 並回傳 false. */
    fun close(): Boolean {
        if (_stack.value.size <= 1) return false
        _stack.value = _stack.value.dropLast(1)
        return true
    }

    /** 關閉地圖畫面之上的全部畫面. 在下載畫面時沒有作用. */
    fun closeToMap() {
        if (_stack.value.firstOrNull() == Screen.Map) _stack.value = listOf(Screen.Map)
    }

    /** 地圖資料下載完成. [showPreflight] 為 true 時接著開啟狀態檢查畫面. */
    fun downloadCompleted(showPreflight: Boolean) {
        _stack.value = if (showPreflight) listOf(Screen.Map, Screen.Preflight) else listOf(Screen.Map)
    }

    /** 照片檢視畫面切換到 [photo]. */
    fun showPhoto(photo: PhotoKey) {
        val top = current as? Screen.Photos ?: return
        if (photo in top.photos) replaceTop(top.copy(current = photo))
    }

    /** 自照片檢視畫面移除 [photo], 改為顯示下一張, 沒有下一張時為上一張. 全部移除時關閉該畫面. */
    fun photoRemoved(photo: PhotoKey) {
        val top = current as? Screen.Photos ?: return
        val index = top.photos.indexOf(photo)
        if (index < 0) return
        val rest = top.photos - photo
        if (rest.isEmpty()) {
            close()
            return
        }
        val shown = if (top.current == photo) rest[index.coerceAtMost(rest.lastIndex)] else top.current
        replaceTop(top.copy(photos = rest, current = shown))
    }

    /** 路線檔案的指稱由 [old] 改為 [new]. 堆疊中沒有它時沒有作用. */
    fun renamed(
        old: String,
        new: String,
    ) {
        _stack.value =
            _stack.value.map { screen ->
                when {
                    screen is Screen.Photos && screen.file == old -> screen.copy(file = new)
                    screen is Screen.Stats && screen.target == StatsTarget.Saved(old) -> Screen.Stats(StatsTarget.Saved(new))
                    else -> screen
                }
            }
    }

    private fun replaceTop(screen: Screen) {
        _stack.value = _stack.value.dropLast(1) + screen
    }
}
