package me.mudkip.moememos.data.constant

import me.mudkip.moememos.R
import me.mudkip.moememos.ext.string

class MoeMemosException(string: String) : Exception(string) {
    companion object {
        val notLogin = MoeMemosException("NOT_LOGIN")
        val invalidAccessToken = MoeMemosException("INVALID_ACCESS_TOKEN")
        val accessTokenInvalid = MoeMemosException("ACCESS_TOKEN_INVALID")
        val invalidParameter = MoeMemosException("INVALID_PARAMETER")
        val invalidServer = MoeMemosException("INVALID_SERVER")

        /**
         * 远端返回 0 条笔记，但本地还有没删的笔记。
         *
         * 同步的对齐逻辑把「远端没有这条」当成「已在别处删除」，会永久删除本地记录。
         * 一旦 API 路径探测错、token 权限变化或服务端返回了空数组，
         * 用户的全部笔记就会在无提示的情况下被清空。这里直接中止本轮同步。
         */
        val remoteEmptyAborted = MoeMemosException("REMOTE_EMPTY_ABORTED")

        /**
         * 远端返回了笔记，但没有一条能和本地 remoteId 对上（标识格式变化）。
         * 与 [remoteEmptyAborted] 同理，继续同步会把本地整份永久删除。
         */
        val remoteIdMismatchAborted = MoeMemosException("REMOTE_ID_MISMATCH_ABORTED")
    }

    override fun getLocalizedMessage(): String? {
        return when (this) {
            invalidAccessToken -> R.string.invalid_access_token.string
            accessTokenInvalid -> R.string.access_token_invalid_relogin.string
            invalidServer -> R.string.invalid_server.string
            remoteEmptyAborted -> R.string.sync_remote_empty_aborted.string
            remoteIdMismatchAborted -> R.string.sync_remote_id_mismatch_aborted.string
            else -> {
                super.getLocalizedMessage()
            }
        }
    }
}
