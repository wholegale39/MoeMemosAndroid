package me.mudkip.moememos.data.constant

import android.content.Context
import me.mudkip.moememos.R
import net.swiftzer.semver.SemVer

object MemosVersionSupport {
    const val MEMOS_CANARY_VERSION_NAME = "canary"
    const val MEMOS_V0_MIN_VERSION_NAME = "0.21.0"

    /**
     * Memos 26.0.0 dropped the `/api/v1` prefix and the `memos.api.v1` proto
     * package, so this client speaks only the unversioned API. Older 0.2x/0.3x
     * servers are rejected by the version check instead of failing at runtime.
     */
    const val MEMOS_V1_MIN_VERSION_NAME = "26.0.0"

    val MEMOS_V0_MIN_VERSION = SemVer(0, 21, 0)
    val MEMOS_V1_MIN_VERSION = SemVer(26, 0, 0)

    fun supportedVersionsMessage(context: Context): String {
        return context.getString(
            R.string.memos_supported_versions,
            MEMOS_V0_MIN_VERSION_NAME,
            MEMOS_V1_MIN_VERSION_NAME,
        )
    }
}
