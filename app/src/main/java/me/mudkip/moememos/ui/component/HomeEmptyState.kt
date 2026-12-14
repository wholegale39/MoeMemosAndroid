package me.mudkip.moememos.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.string

/**
 * 首页空态。
 *
 * 原来的空态只有一句「记录此刻的想法…」——列表为空时它其实在撒谎：
 * 本地为空可能是「真的没写过」，也可能是「这次压根没同步下来」。用户看到
 * 「笔记全没了」时，界面必须有办法说出是哪一种，并且给出可点的下一步。
 *
 * 这里保持 flomo 那种克制的空态（白圆 + 一行灰字），只在需要时往下补一块
 * 说明和两枚按钮，不喧宾夺主。
 */
@Composable
fun HomeEmptyState(
    syncing: Boolean,
    syncError: String?,
    canRebuild: Boolean,
    onRetry: () -> Unit,
    onRebuild: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showRebuildConfirm by remember { mutableStateOf(false) }
    val failed = syncError != null

    Box(
        modifier = modifier.padding(bottom = 96.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = when {
                    syncing -> R.string.home_empty_syncing.string
                    failed -> R.string.home_empty_sync_failed_title.string
                    else -> R.string.any_thoughts_placeholder.string
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (failed) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = R.string.home_empty_sync_failed_hint.string,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                // 同步器返回的原文（服务器不可达 / 版本不支持 / 空远端保护…），
                // 让用户能一眼看出是网络、令牌还是账号的问题。
                Text(
                    text = syncError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .padding(top = 2.dp)
                )
            }

            // 云账号的空列表永远给出「重试 + 从服务器重建」：本地空了但同步没报错
            // 恰恰是最需要重建的情况（远端 filter 失效时同步会"成功"返回空）。
            if (canRebuild && !syncing) {
                Spacer(Modifier.height(20.dp))
                EmptyStateButton(
                    label = R.string.home_empty_retry.string,
                    onClick = onRetry,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = R.string.home_empty_rebuild.string,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showRebuildConfirm = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            } else if (syncing) {
                Spacer(Modifier.height(20.dp))
                EmptyStateButton(
                    label = R.string.home_empty_retry.string,
                    onClick = onRetry,
                    enabled = false,
                )
            }
        }
    }

    if (showRebuildConfirm) {
        AlertDialog(
            onDismissRequest = { showRebuildConfirm = false },
            title = { Text(R.string.home_empty_rebuild_confirm_title.string) },
            text = { Text(R.string.home_empty_rebuild_confirm_text.string) },
            confirmButton = {
                TextButton(onClick = {
                    showRebuildConfirm = false
                    onRebuild()
                }) { Text(R.string.home_empty_rebuild_confirm_action.string) }
            },
            dismissButton = {
                TextButton(onClick = { showRebuildConfirm = false }) {
                    Text(R.string.cancel.string)
                }
            }
        )
    }
}

@Composable
private fun EmptyStateButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline,
        )
    }
}
