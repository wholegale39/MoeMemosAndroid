package me.mudkip.moememos.ext

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStore
import me.mudkip.moememos.data.model.Settings
import me.mudkip.moememos.util.SettingsSerializer

val Context.settingsDataStore: DataStore<Settings> by dataStore(
    fileName = "settings_v3.json",
    serializer = SettingsSerializer
)


/** 本地记下某条笔记是在哪进来的（flomo 的「笔记来源」），最多留最近 3000 条。 */
suspend fun Context.recordMemoSource(identifier: String, source: String) {
    settingsDataStore.updateData { s ->
        val map = LinkedHashMap(s.memoSources)
        map[identifier] = source
        while (map.size > 3000) {
            val it = map.keys.iterator()
            it.next()
            it.remove()
        }
        s.copy(memoSources = map)
    }
}

/** 来源代码 -> 文案资源；同步下来、本机没记录过的算「其他设备」。 */
fun memoSourceLabelRes(source: String): Int = when (source) {
    "composer" -> me.mudkip.moememos.R.string.source_composer
    "voice" -> me.mudkip.moememos.R.string.source_voice
    "editor" -> me.mudkip.moememos.R.string.source_editor
    "quick" -> me.mudkip.moememos.R.string.source_quick
    "ai" -> me.mudkip.moememos.R.string.source_ai
    "share" -> me.mudkip.moememos.R.string.source_share
    else -> me.mudkip.moememos.R.string.source_remote
}
