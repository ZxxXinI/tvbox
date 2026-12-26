package com.tvbox.app.domain

internal enum class DeviceLiveRecovery { NextCandidate, RefreshOnce, Stop }

internal fun nextDeviceLiveRecovery(
    candidateIndex: Int,
    candidateCount: Int,
    alreadyRefreshed: Boolean,
): DeviceLiveRecovery = when {
    candidateIndex in 0 until (candidateCount - 1) -> DeviceLiveRecovery.NextCandidate
    !alreadyRefreshed -> DeviceLiveRecovery.RefreshOnce
    else -> DeviceLiveRecovery.Stop
}
