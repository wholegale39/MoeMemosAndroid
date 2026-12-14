package me.mudkip.moememos.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * 无涟漪点击。flomo 的入口几乎都没有 Material 水波纹（它用的是自己那套
 * 很轻的按压反馈），这套复刻里凡是「看起来应该安静」的控件都用这个。
 */
@Composable
fun Modifier.noRippleClick(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this.clickable(
        interactionSource = interaction,
        indication = null,
        onClick = onClick
    )
}
