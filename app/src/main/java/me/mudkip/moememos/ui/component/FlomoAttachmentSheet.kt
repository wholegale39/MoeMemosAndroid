package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.string

/** 「+」能加的东西。顺序和 flomo 的资源一致：相机 → 相册 → 视频（+ 本站有的文件）。 */
enum class ComposerAttachmentKind { CAMERA, PHOTOS, VIDEOS, FILE }

/**
 * flomo 首页「+」拉起的添加面板。
 *
 * 资源里这一层用的就是 `ic_camera_grey_c_24dp / ic_photos_grey_c_24dp /
 * ic_videos_grey_c_24dp` 这三枚灰色图标，说明「+」不是「新建笔记」，
 * 而是「拍照 / 选照片 / 选视频」。本站多一个「文件」，因为 memos 有通用附件。
 */
@Composable
fun FlomoAttachmentSheet(
    onPick: (ComposerAttachmentKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 6.dp)
    ) {
        AttachmentRow(
            icon = R.drawable.flomo_ic_camera_24,
            label = R.string.attach_camera.string,
            onClick = { onPick(ComposerAttachmentKind.CAMERA) }
        )
        AttachmentRow(
            icon = R.drawable.flomo_ic_photos_24,
            label = R.string.attach_photos.string,
            onClick = { onPick(ComposerAttachmentKind.PHOTOS) }
        )
        AttachmentRow(
            icon = R.drawable.flomo_ic_videos_24,
            label = R.string.attach_videos.string,
            onClick = { onPick(ComposerAttachmentKind.VIDEOS) }
        )
        AttachmentRow(
            icon = R.drawable.flomo_ic_symbol_file,
            label = R.string.attach_file.string,
            onClick = { onPick(ComposerAttachmentKind.FILE) }
        )
    }
}

@Composable
private fun AttachmentRow(
    icon: Int,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFFF4F4F4)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = Color(0xFF323232)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            color = Color(0xFF323232)
        )
    }
}
