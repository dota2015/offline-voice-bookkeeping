package com.yimi.ledger.models

import android.content.res.AssetManager
import java.io.InputStream

class AndroidBundledAssetSource(
    private val assets: AssetManager,
) : BundledAssetSource {
    override fun exists(assetPath: String): Boolean {
        return runCatching { assets.open(assetPath).close(); true }.getOrDefault(false)
    }

    override fun size(assetPath: String): Long {
        runCatching { assets.openFd(assetPath).use { return it.length } }
        return assets.open(assetPath).use { stream ->
            var total = 0L
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = stream.read(buf)
                if (n <= 0) break
                total += n
            }
            total
        }
    }

    override fun open(assetPath: String): InputStream = assets.open(assetPath)
}
