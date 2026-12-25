package io.github.nexgus.jiudge.core.photos

import io.github.nexgus.jiudge.core.paths.PathPhoto
import org.mapsforge.core.model.LatLong

/** 在相簿中找到的照片與它在路線上的位置 [at]. */
data class PhotoMark(
    val photo: PathPhoto,
    val album: AlbumPhoto,
    val at: LatLong,
)
