package com.yimi.ledger.models

enum class ModelPhase {
    MISSING,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    FAILED,
    READY,
    BUNDLED_PENDING,
}

object ModelDownloadStatus {
    fun label(
        phase: ModelPhase,
        percent: Int = 0,
        bundledReady: Boolean = false,
    ): String = when {
        bundledReady -> "已内置就绪"
        phase == ModelPhase.READY -> "已就绪"
        phase == ModelPhase.DOWNLOADING -> "下载中 ${percent.coerceIn(0, 100)}%"
        phase == ModelPhase.VERIFYING -> "校验中"
        phase == ModelPhase.PAUSED -> "已暂停 ${percent.coerceIn(0, 100)}%"
        phase == ModelPhase.FAILED -> "下载失败"
        phase == ModelPhase.BUNDLED_PENDING -> "已内置，待解压"
        else -> "未下载"
    }

    fun isReady(phase: ModelPhase): Boolean = phase == ModelPhase.READY

    fun canResume(phase: ModelPhase): Boolean =
        phase == ModelPhase.PAUSED || phase == ModelPhase.FAILED || phase == ModelPhase.MISSING
}
