package com.yimi.ledger.nlp

object ParseFailure {
    fun message(reason: String?, detail: String? = null): String {
        val base = when (reason) {
            "empty" -> "没有识别到文字"
            "llm-missing" -> "请先下载 MiniCPM5-2B"
            "gguf-invalid" -> "MiniCPM5-2B 模型文件损坏，请到设置页重新下载"
            "native-missing" -> "当前安装包未包含本地大模型推理引擎，请安装 v1.0.4 或更新版本"
            "llm-load-failed" -> "MiniCPM5-2B 加载失败"
            "llm-empty" -> "本地大模型没有解析出账单，请改一句话再试或手动确认"
            "llm-error" -> "本地大模型解析失败"
            else -> "本地解析失败"
        }
        val extra = detail?.trim().orEmpty()
        return if (extra.isBlank() || extra == base) base else "$base：$extra"
    }
}
