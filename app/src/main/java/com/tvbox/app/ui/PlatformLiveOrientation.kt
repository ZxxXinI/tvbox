package com.tvbox.app.ui

import android.content.pm.ActivityInfo

internal enum class PlatformLiveOrientation(val requested: Int) {
    Portrait(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    Landscape(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);

    fun opposite(): PlatformLiveOrientation = if (this == Portrait) Landscape else Portrait
}

internal fun platformLiveDisplayAspect(width: Int, height: Int, pixelRatio: Float): Float? {
    if (width <= 0 || height <= 0 || !pixelRatio.isFinite() || pixelRatio <= 0f) return null
    return (width * pixelRatio / height).takeIf { it.isFinite() && it > 0f }
}

internal fun platformLiveOrientationForAspect(aspect: Float): PlatformLiveOrientation =
    if (aspect > 1f) PlatformLiveOrientation.Landscape else PlatformLiveOrientation.Portrait

internal fun platformLiveOrientation(
    mobile: Boolean,
    detected: PlatformLiveOrientation?,
    manual: PlatformLiveOrientation?,
): PlatformLiveOrientation =
    if (!mobile) PlatformLiveOrientation.Landscape
    else manual ?: detected ?: PlatformLiveOrientation.Portrait
