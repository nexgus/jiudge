package io.github.nexgus.jiudge.core.storage

import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import java.io.File

/** Jiudge 資料夾與其子資料夾的位置 (PIS §3.1). 取得位置時不建立資料夾. */
object JiudgeDirs {
    private const val DISPLAY_ROOT = "文件／Jiudge"
    private const val DISPLAY_SEPARATOR = "／"

    @Volatile
    private var testRoot: File? = null

    fun root(): File =
        testRoot ?: File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            "Jiudge",
        )

    fun plans(): File = plansIn(root())

    fun tracks(): File = tracksIn(root())

    /** 先前版本放置兩種路線檔案的資料夾, 只供搬移其中的檔案使用. */
    fun paths(): File = pathsIn(root())

    fun photos(): File = photosIn(root())

    fun exports(): File = exportsIn(root())

    /** 建立 [dir] 與其上層的資料夾, 已存在時沒有作用. 失敗時拋出 DIR_CREATE_FAILED. */
    fun ensure(dir: File) {
        // 其他執行緒同時建立時 mkdirs 為 false, 因此以資料夾是否存在為準.
        if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
            throw JiudgeException(ErrorCode.DIR_CREATE_FAILED)
        }
    }

    /** 畫面上顯示的位置. [file] 為 null 時是 Jiudge 資料夾本身. */
    fun displayPath(file: File?): String {
        val relative = file?.relativeToOrNull(root())?.invariantSeparatorsPath.orEmpty()
        return if (relative.isEmpty()) DISPLAY_ROOT else "$DISPLAY_ROOT/$relative".replace("/", DISPLAY_SEPARATOR)
    }

    /** 是否可以讀寫 Jiudge 資料夾, 即所有檔案存取權, Android 10 以下為儲存權限 (PIS §9.1). */
    fun hasAccess(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            context.checkSelfPermission(WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }

    internal fun plansIn(root: File): File = File(root, "plans")

    internal fun tracksIn(root: File): File = File(root, "tracks")

    internal fun pathsIn(root: File): File = File(root, "paths")

    internal fun photosIn(root: File): File = File(root, "photos")

    internal fun exportsIn(root: File): File = File(root, "exports")

    /** 供測試指定根目錄, null 恢復為實際的位置. */
    internal fun setRoot(dir: File?) {
        testRoot = dir
    }
}
