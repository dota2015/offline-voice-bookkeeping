package com.yimi.ledger.ocr

import java.io.File

interface OcrEngine {
    suspend fun recognize(imageFile: File): String
}
