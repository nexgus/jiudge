package io.github.nexgus.jiudge.core.paths

/** 路線檔案的副檔名. */
internal const val PATH_SUFFIX = ".jsonl"

private const val SLUG_LENGTH = 40

/** 加上 14 位元組的暫存名稱後, 仍不超過檔案系統的 255 位元組. */
private const val MAX_NAME_BYTES = 241

private val SLUG_SEPARATOR = Regex("[^\\p{L}\\p{N}_-]+")
private const val FORBIDDEN = "\\/:*?\"<>|"

/** 路線檔案的檔名去除副檔名的部分 (PIS §3.2). */
internal fun pathBaseName(
    name: String,
    createdAt: Long,
): String {
    val slug = name.replace(SLUG_SEPARATOR, "_").take(SLUG_LENGTH)
    // 截斷處落在代理對之中時, 單獨的一半不能寫成檔名.
    return "${if (slug.lastOrNull()?.isHighSurrogate() == true) slug.dropLast(1) else slug}-$createdAt"
}

/** [base] 加上 [suffix], 其後依序為加上 `-2`, `-3` 等編號者, 供檔名重複時使用. */
internal fun numberedNames(
    base: String,
    suffix: String,
): Sequence<String> = sequenceOf(base + suffix) + generateSequence(2) { it + 1 }.map { "$base-$it$suffix" }

/** 匯出或分享的檔名 (PIS §3.2). [suffix] 為含句點的副檔名. */
fun exportFileName(
    name: String,
    suffix: String,
): String = exportFileName(name, "", suffix)

/** 自動編號的匯出檔名, 編號自 2 起, 取第一個不為 [isTaken] 者. 編號寫成 `名稱 (2)`. */
fun numberedExportFileName(
    name: String,
    suffix: String,
    isTaken: (String) -> Boolean,
): String = generateSequence(2) { it + 1 }.map { exportFileName(name, " ($it)", suffix) }.first { !isTaken(it) }

private fun exportFileName(
    name: String,
    number: String,
    suffix: String,
): String {
    var base = cleanEnd(name.map { if (it in FORBIDDEN || it.isISOControl()) '-' else it }.joinToString(""))
    // 以句點開頭的檔案為隱藏檔.
    if (base.startsWith('.')) base = "-" + base.drop(1)
    while ((base + number + suffix).toByteArray().size > MAX_NAME_BYTES) base = cleanEnd(PathName.take(base, PathName.length(base) - 1))
    return base.ifEmpty { "-" } + number + suffix
}

private fun cleanEnd(name: String): String = name.trimEnd { it == '.' || it.isWhitespace() }
