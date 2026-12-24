package io.github.nexgus.jiudge.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.R

/** 圖示的尺寸, 同時決定光學尺寸 (UX §3.8). */
enum class IconSize(
    val dp: Dp,
) {
    SMALL(20.dp),
    STANDARD(24.dp),
}

/** 一個圖示檔的條件. [dark] 為深色畫面使用的等級 -25. */
data class IconVariant(
    val filled: Boolean,
    val size: IconSize,
    val dark: Boolean,
)

/**
 * UX 表 3-6 的圖示. 只登記畫面實際用到的變體; 新增時把檔案放入 res/drawable 後在此登記.
 */
enum class JiudgeIcons(
    internal val files: Map<IconVariant, Int>,
) {
    ERROR(
        outlined(R.drawable.ms_error, R.drawable.ms_error_dark) + filled(R.drawable.ms_error_fill1, R.drawable.ms_error_fill1_dark) +
            small(R.drawable.ms_error_20, R.drawable.ms_error_20_dark),
    ),
    WARNING(
        outlined(R.drawable.ms_warning, R.drawable.ms_warning_dark) +
            filled(R.drawable.ms_warning_fill1, R.drawable.ms_warning_fill1_dark) +
            small(R.drawable.ms_warning_20, R.drawable.ms_warning_20_dark),
    ),
    INFO(outlined(R.drawable.ms_info, R.drawable.ms_info_dark)),
    CHEVRON_RIGHT(outlined(R.drawable.ms_chevron_right, R.drawable.ms_chevron_right_dark)),
    MENU(outlined(R.drawable.ms_menu, R.drawable.ms_menu_dark)),
    HELP(
        outlined(R.drawable.ms_help, R.drawable.ms_help_dark) + filled(R.drawable.ms_help_fill1, R.drawable.ms_help_fill1_dark),
    ),
    SEARCH(outlined(R.drawable.ms_search, R.drawable.ms_search_dark) + small(R.drawable.ms_search_20, R.drawable.ms_search_20_dark)),
    NAVIGATION(
        outlined(R.drawable.ms_navigation, R.drawable.ms_navigation_dark) +
            filled(R.drawable.ms_navigation_fill1, R.drawable.ms_navigation_fill1_dark),
    ),
    MY_LOCATION(outlined(R.drawable.ms_my_location, R.drawable.ms_my_location_dark)),
    LOCATION_SEARCHING(outlined(R.drawable.ms_location_searching, R.drawable.ms_location_searching_dark)),
    LOCATION_DISABLED(outlined(R.drawable.ms_location_disabled, R.drawable.ms_location_disabled_dark)),
    IMAGE(
        outlined(R.drawable.ms_image, R.drawable.ms_image_dark) +
            small(R.drawable.ms_image_20, R.drawable.ms_image_20_dark),
    ),
    LINEAR_SCALE(
        outlined(R.drawable.ms_linear_scale, R.drawable.ms_linear_scale_dark) +
            filled(R.drawable.ms_linear_scale_fill1, R.drawable.ms_linear_scale_fill1_dark),
    ),
    FIBER_MANUAL_RECORD(
        outlined(R.drawable.ms_fiber_manual_record, R.drawable.ms_fiber_manual_record_dark) +
            filled(R.drawable.ms_fiber_manual_record_fill1, R.drawable.ms_fiber_manual_record_fill1_dark) +
            small(R.drawable.ms_fiber_manual_record_20, R.drawable.ms_fiber_manual_record_20_dark) +
            smallFilled(R.drawable.ms_fiber_manual_record_fill1_20, R.drawable.ms_fiber_manual_record_fill1_20_dark),
    ),
    PAUSE(
        outlined(R.drawable.ms_pause, R.drawable.ms_pause_dark) +
            small(R.drawable.ms_pause_20, R.drawable.ms_pause_20_dark),
    ),
    STOP(
        outlined(R.drawable.ms_stop, R.drawable.ms_stop_dark) +
            small(R.drawable.ms_stop_20, R.drawable.ms_stop_20_dark),
    ),
    ROUTE(
        outlined(R.drawable.ms_route, R.drawable.ms_route_dark) +
            small(R.drawable.ms_route_20, R.drawable.ms_route_20_dark),
    ),
    SPORTS_SCORE(
        outlined(R.drawable.ms_sports_score, R.drawable.ms_sports_score_dark) +
            small(R.drawable.ms_sports_score_20, R.drawable.ms_sports_score_20_dark),
    ),
    EDIT_ROAD(
        outlined(R.drawable.ms_edit_road, R.drawable.ms_edit_road_dark) +
            small(R.drawable.ms_edit_road_20, R.drawable.ms_edit_road_20_dark),
    ),
    STRAIGHTEN(
        outlined(R.drawable.ms_straighten, R.drawable.ms_straighten_dark) +
            small(R.drawable.ms_straighten_20, R.drawable.ms_straighten_20_dark),
    ),
    FOLDER(
        outlined(R.drawable.ms_folder, R.drawable.ms_folder_dark) +
            small(R.drawable.ms_folder_20, R.drawable.ms_folder_20_dark),
    ),
    LAYERS(outlined(R.drawable.ms_layers, R.drawable.ms_layers_dark)),
    CLOSE(outlined(R.drawable.ms_close, R.drawable.ms_close_dark) + small(R.drawable.ms_close_20, R.drawable.ms_close_20_dark)),
    DOWNLOAD(outlined(R.drawable.ms_download, R.drawable.ms_download_dark)),
    PLAYLIST_ADD_CHECK(outlined(R.drawable.ms_playlist_add_check, R.drawable.ms_playlist_add_check_dark)),
    SETTINGS(outlined(R.drawable.ms_settings, R.drawable.ms_settings_dark)),
    UPDATE(outlined(R.drawable.ms_update, R.drawable.ms_update_dark)),
    CHECK_CIRCLE(
        filled(R.drawable.ms_check_circle_fill1, R.drawable.ms_check_circle_fill1_dark) +
            small(R.drawable.ms_check_circle_20, R.drawable.ms_check_circle_20_dark),
    ),
    NEW_RELEASES(
        filled(R.drawable.ms_new_releases_fill1, R.drawable.ms_new_releases_fill1_dark) +
            small(R.drawable.ms_new_releases_20, R.drawable.ms_new_releases_20_dark),
    ),
    SIGNAL_GOOD(small(R.drawable.ms_signal_cellular_alt_20, R.drawable.ms_signal_cellular_alt_20_dark)),
    SIGNAL_FAIR(small(R.drawable.ms_signal_cellular_alt_2_bar_20, R.drawable.ms_signal_cellular_alt_2_bar_20_dark)),
    SIGNAL_WEAK(small(R.drawable.ms_signal_cellular_alt_1_bar_20, R.drawable.ms_signal_cellular_alt_1_bar_20_dark)),
    ELEVATION(
        outlined(R.drawable.ms_elevation, R.drawable.ms_elevation_dark) +
            small(R.drawable.ms_elevation_20, R.drawable.ms_elevation_20_dark),
    ),
    SWAP_VERT(small(R.drawable.ms_swap_vert_20, R.drawable.ms_swap_vert_20_dark)),
    ADD_LOCATION(outlined(R.drawable.ms_add_location, R.drawable.ms_add_location_dark)),
    UNDO(outlined(R.drawable.ms_undo, R.drawable.ms_undo_dark)),
    SAVE(outlined(R.drawable.ms_save, R.drawable.ms_save_dark)),
    MORE_VERT(outlined(R.drawable.ms_more_vert, R.drawable.ms_more_vert_dark)),
    FILE_OPEN(small(R.drawable.ms_file_open_20, R.drawable.ms_file_open_20_dark)),
    SHARE(outlined(R.drawable.ms_share, R.drawable.ms_share_dark)),
    MOVIE(outlined(R.drawable.ms_movie, R.drawable.ms_movie_dark)),
    RENAME(outlined(R.drawable.ms_drive_file_rename_outline, R.drawable.ms_drive_file_rename_outline_dark)),
    DELETE(outlined(R.drawable.ms_delete, R.drawable.ms_delete_dark)),
    SORT(outlined(R.drawable.ms_sort, R.drawable.ms_sort_dark)),
    ARROW_UPWARD(small(R.drawable.ms_arrow_upward_20, R.drawable.ms_arrow_upward_20_dark)),
    ARROW_DOWNWARD(small(R.drawable.ms_arrow_downward_20, R.drawable.ms_arrow_downward_20_dark)),

    // 以下兩者自行繪製, 空心與實心, 淺色與深色皆為同一個圖形 (UX §3.8).
    SLOPE(outlined(R.drawable.ic_slope, R.drawable.ic_slope) + filled(R.drawable.ic_slope, R.drawable.ic_slope)),
    TRAILS_ON_TOP(
        outlined(R.drawable.ic_trails_on_top, R.drawable.ic_trails_on_top) +
            filled(R.drawable.ic_trails_on_top, R.drawable.ic_trails_on_top),
    ),
    ;

    /** 未登記的變體直接失敗, 不以其他填充或等級代替. */
    @DrawableRes
    fun resId(variant: IconVariant): Int = requireNotNull(files[variant]) { "圖示 $name 未登記 $variant 的檔案" }
}

/** 空心, 24 dp 的淺色與深色兩個檔案. */
private fun outlined(
    @DrawableRes light: Int,
    @DrawableRes dark: Int,
): Map<IconVariant, Int> =
    mapOf(
        IconVariant(filled = false, size = IconSize.STANDARD, dark = false) to light,
        IconVariant(filled = false, size = IconSize.STANDARD, dark = true) to dark,
    )

/** 空心, 20 dp 的淺色與深色兩個檔案. */
private fun small(
    @DrawableRes light: Int,
    @DrawableRes dark: Int,
): Map<IconVariant, Int> =
    mapOf(
        IconVariant(filled = false, size = IconSize.SMALL, dark = false) to light,
        IconVariant(filled = false, size = IconSize.SMALL, dark = true) to dark,
    )

/** 實心, 20 dp 的淺色與深色兩個檔案. */
private fun smallFilled(
    @DrawableRes light: Int,
    @DrawableRes dark: Int,
): Map<IconVariant, Int> =
    mapOf(
        IconVariant(filled = true, size = IconSize.SMALL, dark = false) to light,
        IconVariant(filled = true, size = IconSize.SMALL, dark = true) to dark,
    )

/** 實心, 24 dp 的淺色與深色兩個檔案. */
private fun filled(
    @DrawableRes light: Int,
    @DrawableRes dark: Int,
): Map<IconVariant, Int> =
    mapOf(
        IconVariant(filled = true, size = IconSize.STANDARD, dark = false) to light,
        IconVariant(filled = true, size = IconSize.STANDARD, dark = true) to dark,
    )

/**
 * @param contentDescription 無障礙名稱. 只有圖示的按鍵必須提供; 與文字並列時傳 null.
 * @param filled 開啟或選定時為實心.
 * @param dark 畫在不隨深淺色改變的底色上時由呼叫端指定.
 */
@Composable
fun JiudgeIcon(
    icon: JiudgeIcons,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    size: IconSize = IconSize.STANDARD,
    dark: Boolean = Jiudge.isDarkTheme,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(icon.resId(IconVariant(filled, size, dark))),
        contentDescription = contentDescription,
        modifier = modifier.size(size.dp),
        tint = tint,
    )
}

@LightDarkPreview
@Composable
private fun JiudgeIconPreview() {
    JiudgeTheme {
        Surface {
            Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JiudgeIcons.entries.forEach { icon ->
                    val variant = icon.files.keys.first()
                    JiudgeIcon(icon, contentDescription = null, filled = variant.filled, size = variant.size)
                }
            }
        }
    }
}
