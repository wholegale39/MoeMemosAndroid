package me.mudkip.moememos.ui.page.memos

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.noRippleClick
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.random.Random

/** 一屏铺多少个节点。flomo 是渐进加载的，这里一次给一批。 */
private const val WALK_NODE_COUNT = 16

/** 节点的世界坐标与它承载的笔记。坐标单位是 dp。 */
private data class WalkNode(
    val memo: MemoEntity,
    val x: Float,
    val y: Float,
    val rotation: Float,
)

/**
 * flomo 的「随机漫步」。
 *
 * 布局照 `activity_random_walk.xml`：
 *
 * | 元素 | 实测值 |
 * |---|---|
 * | 页面底 | `backgroundsGroupedPrimary` = gray99 #F9F9F9 |
 * | 节点 | `view_random_walk_node`：左右 16dp / 上 16dp / 下 14dp，日期 12sp `textSubtle`，正文 15sp `textRegular` |
 * | 底部浮动条 | `bg_floating_control` = 白 + **20dp 圆角**，`ic_lucide_x` + 17sp `textEmphasize` 标题 + `icon_random_walk_shuffle` |
 * | 缩放控件 | 同一张白底，40dp×40dp 的「居中 / − / +」三个 40dp 方块，中间 1dp 竖线 |
 * | 状态卡 | `bg_random_walk_state` = 白 + **26dp 圆角** + 1dp `lineLight` 描边，宽 **292dp**，标题 17sp、消息 13sp、重试胶囊 38dp 高 17dp 圆角 |
 * | 底部渐隐 | `bg_random_walk_bottom_fade`，高 132dp |
 *
 * 交互：单指拖动 = 平移，双指 = 缩放，点节点进笔记详情，右下「换一批」重新撒点。
 */
@Composable
fun RandomWalkPage(navController: NavHostController) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val memosViewModel = LocalMemos.current
    // 详情页注册在根图，节点点击必须走根 controller
    val rootNavController = LocalRootNavController.current
    var seed by remember { mutableIntStateOf(0) }

    val allMemos = memosViewModel.memos.filter { !it.archived }
    val nodes = remember(seed, allMemos.size) {
        layoutNodes(allMemos, seed)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val worldW = 1800f
        val worldH = 2200f

        var scale by remember { mutableFloatStateOf(0.62f) }
        var translation by remember { mutableStateOf(Offset.Zero) }
        var initialized by remember { mutableStateOf(false) }

        // 初始把世界中心对到屏幕中心
        LaunchedEffect(nodes, maxWidth, maxHeight) {
            if (!initialized && nodes.isNotEmpty()) {
                val screenW = with(density) { maxWidth.toPx() }
                val screenH = with(density) { maxHeight.toPx() }
                val worldWPx = with(density) { worldW.dp.toPx() }
                val worldHPx = with(density) { worldH.dp.toPx() }
                translation = Offset(
                    (screenW - worldWPx * scale) / 2f,
                    (screenH - worldHPx * scale) / 2f
                )
                initialized = true
            }
        }

        if (nodes.isEmpty()) {
            WalkStateCard(
                title = R.string.random_walk_no_memos_title.string,
                message = R.string.random_walk_no_memos_message.string,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.35f, 1.8f)
                            translation += pan
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .size(worldW.dp, worldH.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = translation.x
                            translationY = translation.y
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    // 节点之间的细线：随机漫步的「路径感」，flomo 用相关度连线，这里按撒点顺序连
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val px = density
                        val lineColor = Color(0xFF2E2E2E).copy(alpha = 0.06f)
                        nodes.zipWithNext { a, b ->
                            if (abs(a.x - b.x) + abs(a.y - b.y) < 700f) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(
                                        with(px) { a.x.dp.toPx() } + with(px) { 100.dp.toPx() },
                                        with(px) { a.y.dp.toPx() } + with(px) { 40.dp.toPx() }
                                    ),
                                    end = Offset(
                                        with(px) { b.x.dp.toPx() } + with(px) { 100.dp.toPx() },
                                        with(px) { b.y.dp.toPx() } + with(px) { 40.dp.toPx() }
                                    ),
                                    strokeWidth = 1.5f
                                )
                            }
                        }
                    }

                    nodes.forEach { node ->
                        WalkNodeCard(
                            node = node,
                            modifier = Modifier
                                .offset(x = node.x.dp, y = node.y.dp)
                                .graphicsLayer { rotationZ = node.rotation },
                            onClick = {
                                rootNavController.navigate(
                                    "${RouteName.MEMO_DETAIL}?memoId=${Uri.encode(node.memo.identifier)}"
                                ) { launchSingleTop = true }
                            }
                        )
                    }
                }

                // 底部渐隐，压住滚出屏幕的节点
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(132.dp)
                        .background(
                            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )

                // 缩放控件：居中 / − / +
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .height(40.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WalkControlButton(
                        iconRes = R.drawable.flomo_icon_random_walk_center,
                        contentDescription = R.string.random_walk_center.string,
                        size = 40.dp,
                        iconSize = 18.dp,
                        onClick = {
                            scale = 0.62f
                            initialized = false
                        }
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    )
                    WalkControlText(text = "−", onClick = { scale = (scale / 1.2f).coerceAtLeast(0.35f) })
                    WalkControlText(text = "+", onClick = { scale = (scale * 1.2f).coerceAtMost(1.8f) })
                }

                // 底部浮动控制条：X + 标题 + 换一批
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .height(44.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .noRippleClick {
                                navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_lucide_x),
                            contentDescription = R.string.close.string,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = R.string.random_walk.string,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .noRippleClick {
                                seed++
                                initialized = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.flomo_icon_random_walk_shuffle),
                            contentDescription = R.string.random_walk_shuffle.string,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WalkControlButton(
    iconRes: Int,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .noRippleClick(onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
            tint = Color(0xFF2E2E2E)
        )
    }
}

@Composable
private fun WalkControlText(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .noRippleClick(onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 18.sp,
            color = Color(0xFF2E2E2E)
        )
    }
}

/**
 * 一个节点就是一张小卡片，对应 `view_random_walk_node`：
 * 日期 12sp + 正文 15sp / 行高 24dp，白底 12dp 圆角（卡片沿用 `drawable/bg_card`）。
 */
@Composable
private fun WalkNodeCard(
    node: WalkNode,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .width(200.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .noRippleClick(onClick)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 14.dp)
    ) {
        Text(
            text = relativeDay(node.memo.date),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = node.memo.content.replace(Regex("\\s+"), " ").trim(),
            fontSize = 15.sp,
            lineHeight = 24.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WalkStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .width(292.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF0D0D0D),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color(0xFFF2F2F2))
                    .noRippleClick(onRetry)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = R.string.random_walk_retry.string,
                    fontSize = 13.sp,
                    color = Color(0xFF0D0D0D)
                )
            }
        }
    }
}

/** `random_walk_time_today` / `_yesterday` / `_days_ago` 三种相对时间。 */
private fun relativeDay(date: Instant): String {
    val days = ChronoUnit.DAYS.between(date, Instant.now())
    return when {
        days <= 0 -> R.string.random_walk_time_today.string
        days == 1L -> R.string.random_walk_time_yesterday.string
        else -> R.string.random_walk_time_days_ago.string.format(days)
    }
}

/**
 * 撒点：把选中的笔记按一个带抖动的网格摊开，再给一点轻微旋转，
 * 看起来像被随手漫游过，而不是排好的列表。
 */
private fun layoutNodes(all: List<MemoEntity>, seed: Int): List<WalkNode> {
    if (all.isEmpty()) return emptyList()
    val random = Random(seed * 7919 + 13)
    val picked = all.shuffled(random).take(WALK_NODE_COUNT)
    if (picked.isEmpty()) return emptyList()

    val columns = 3
    val cellW = 480f
    val cellH = 300f
    return picked.mapIndexed { index, memo ->
        val row = index / columns
        val column = index % columns
        WalkNode(
            memo = memo,
            x = 120f + column * cellW + random.nextInt(-50, 50),
            y = 140f + row * cellH + random.nextInt(-40, 40),
            rotation = random.nextInt(-2, 3).toFloat()
        )
    }
}

/** 世界坐标里，节点宽度按 200dp 估算，用于校准点击热区（保留给后续扩展）。 */
private val WalkNodeWidth = 200.dp
private val WalkNodeHeight = 160.dp

@Suppress("unused")
private fun hitTest(nodes: List<WalkNode>, point: Offset, density: Float): WalkNode? =
    nodes.firstOrNull {
        point.x >= it.x * density &&
            point.x <= (it.x + WalkNodeWidth.value) * density &&
            point.y >= it.y * density &&
            point.y <= (it.y + WalkNodeHeight.value) * density
    }
