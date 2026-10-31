package me.mudkip.moememos.data.constant

import android.content.Context
import me.mudkip.moememos.R
import net.swiftzer.semver.SemVer

object MemosVersionSupport {
    const val MEMOS_CANARY_VERSION_NAME = "canary"
    const val MEMOS_V0_MIN_VERSION_NAME = "0.21.0"

    /**
     * Memos 0.27.0 introduced the v1 API. Memos 26.10.0 then switched to calendar
     * versioning (YY.MM.N) and moved `/api/v1/...` to `/api/...`. Both eras are
     * served by the same client: MemosApiPathInterceptor probes each server once
     * and rewrites the paths, so the version policy only needs a lower bound.
     */
    const val MEMOS_V1_MIN_VERSION_NAME = "0.27.0"

    val MEMOS_V0_MIN_VERSION = SemVer(0, 21, 0)
    val MEMOS_V1_MIN_VERSION = SemVer(0, 27, 0)

    // First calendar-versioned release; kept for reference and diagnostics.
    val MEMOS_CALVER_MIN_VERSION = SemVer(26, 10, 0)

    fun supportedVersionsMessage(context: Context): String {
        return context.getString(
            R.string.memos_supported_versions,
            MEMOS_V0_MIN_VERSION_NAME,
            MEMOS_V1_MIN_VERSION_NAME,
        )
    }
}
