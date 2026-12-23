package com.yimi.ledger.models

import java.io.InputStream

interface BundledAssetSource {
    fun exists(assetPath: String): Boolean
    fun size(assetPath: String): Long
    fun open(assetPath: String): InputStream
}
