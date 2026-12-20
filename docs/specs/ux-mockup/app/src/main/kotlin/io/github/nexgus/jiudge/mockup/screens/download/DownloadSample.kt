package io.github.nexgus.jiudge.mockup.screens.download

/**
 * 下載畫面的範例數值: 四項地圖資料的大小與空間不足時的數字.
 * PES 的下載總量取自網站, 空殼以固定的範例值代入; 所需空間為下載總量的 3 倍 (PES §3.2).
 */
internal object DownloadSample {
    /** 與 Labels.MapData.ALL 同序: 底圖, 地圖樣式, 高程資料, 路網資料. */
    val itemSizes: List<String> = listOf("298 MB", "1 MB", "46 MB", "21 MB")

    const val TOTAL = "366 MB"
    const val NEED_SPACE = "1.1 GB"
    const val LEFT_SPACE = "820 MB"

    /** 網站回應錯誤時代入的錯誤代碼. */
    const val SERVER_ERROR_CODE = 503

    /** 下載中的進度每次推進的百分比與間隔, 供畫面內的計時模擬. */
    const val TICK_PERCENT = 5
    const val TICK_MS = 120L
}
