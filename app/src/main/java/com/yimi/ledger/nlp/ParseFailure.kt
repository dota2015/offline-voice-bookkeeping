package com.yimi.ledger.nlp

object ParseFailure {
    fun message(reason: String?, detail: String? = null): String {
        val base = when (reason) {
            "empty" -> "没有识别到文字"
            "llm-missing" -> "请先下载端侧大模型"
            "gguf-invalid" -> "本地大模型文件损坏，请到模型页重新下载"
            "native-missing" -> "当前安装包未包含本地大模型推理引擎，请安装 v1.0.4 或更新版本"
            "llm-load-failed" -> "本地大模型加载失败"
            "llm-empty" -> "本地大模型没有解析出账单，请改一句话再试或手动确认"
            "llm-error" -> "本地大模型解析失败"
            "cloud-unavailable" -> "云端模型不可用"
            "cloud-error" -> "云端模型请求失败"
            "cloud-empty" -> "云端模型没有解析出账单，请改一句话再试或手动确认"
            "ocr-unavailable" -> "本地图片文字识别引擎不可用"
            "ocr-empty" -> "图片中未识别到有效文字，请换一张清晰的小票或截图重试"
            "ocr-error" -> "本地图片识别失败"
            else -> "解析失败"
        }
        val extra = detail?.trim().orEmpty()
        return if (extra.isBlank() || extra == base) base else "$base：$extra"
    }
}
