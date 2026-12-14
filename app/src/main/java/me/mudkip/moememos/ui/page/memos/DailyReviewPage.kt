package me.mudkip.moememos.ui.page.memos

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.entity.MemoEntity
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.Markdown
import me.mudkip.moememos.ui.component.noRippleClick
import me.mudkip.moememos.ui.page.common.LocalRootNavController
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalMemos
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** flomo 每日回顾一次给几张：取一个不累人的数。 */
private const val REVIEW_BATCH = 8

/** 太新的笔记没有「回顾」的价值，至少隔一天。 */
private const val REVIEW_MIN_AGE_DAYS = 1L

/**
 * flomo 的「每日回顾」。
 *
 * 结构按三份布局拼：
 * - `fragment_review` 的顶栏：48dp、`icon_back` + 17sp 粗体标题（`dimen/fontBig`）
 * - `view_memo_card_for_review`：`card_container` 外边距 `dimen/hPaddingNarrow` = **12dp**
 * - `view_review_finish`：`bg_card` + `elevation=1dp` 卡片，里面是
 *   ✨ 36sp、标题 20sp、副文 14sp `textSubtle`、40dp 高 20dp 圆角的「再看一次」胶囊
 * - `view_empty_review`：🥺 48sp、24sp 标题、14sp 提示
 *
 * 交互是一屏一张、左右翻；翻到末尾是完成卡。原来的「随机漫步 / 回声」两个 tab
 * 被拆出去了 —— 随机漫步现在有自己的整页（`RandomWalkPage`），回声不是 flomo 的功能。
 */
@Composable
fun DailyReviewPage(
    drawerState: DrawerState? = null,
    navController: NavHostController? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val memosViewModel = LocalMemos.current
    // 详情页只存在于根图里，这里必须用根 controller；用页面自己的嵌套 controller
    // 会抛「destination not found」。
    val rootNavController = LocalRootNavController.current
    var batchKey by remember { mutableIntStateOf(0) }

    val reviewMemos = remember(batchKey, memosViewModel.memos.size) {
        pickReviewMemos(memosViewModel.memos)
    }
    val oldestDaysAgo = remember(reviewMemos) {
        reviewMemos.maxOfOrNull {
            ChronoUnit.DAYS.between(it.date, Instant.now()).coerceAtLeast(0)
        } ?: 0L
    }

    val pageCount = if (reviewMemos.isEmpty()) 1 else reviewMemos.size + 1
    val pagerState = rememberPagerState(pageCount = { pageCount })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 48dp 顶栏：返回 + 17sp 粗体标题
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .width(48.dp)
                    .noRippleClick {
                        if (drawerState != null) {
                            scope.launch { drawerState.open() }
                        } else {
                            navController?.popBackStackIfLifecycleIsResumed(lifecycleOwner)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_common_title_back),
                    contentDescription = R.string.back.string,
                    modifier = Modifier.height(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = R.string.daily_review.string,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        if (reviewMemos.isEmpty()) {
            EmptyReviewCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                if (page < reviewMemos.size) {
                    ReviewMemoCard(
                        memo = reviewMemos[page],
                        onClick = { memo ->
                            rootNavController.navigate(
                                "${RouteName.MEMO_DETAIL}?memoId=${Uri.encode(memo.identifier)}"
                            ) { launchSingleTop = true }
                        }
                    )
                } else {
                    ReviewFinishCard(
                        memoCount = reviewMemos.size,
                        oldestDaysAgo = oldestDaysAgo,
                        onAgain = {
                            batchKey++
                            scope.launch { pagerState.scrollToPage(0) }
                        }
                    )
                }
            }

            // 底部一枚很轻的进度，帮你知道还剩几张
            Text(
                text = R.string.review_progress.string.format(
                    (pagerState.currentPage + 1).coerceAtMost(pageCount),
                    pageCount
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 16.dp)
            )
        }
    }
}

/**
 * 优先挑「往年今天」，不足再用更早的随机笔记补齐 —— 这才是「回顾」的味道。
 */
private fun pickReviewMemos(all: List<MemoEntity>): List<MemoEntity> {
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val eligible = all.filter {
        !it.archived && ChronoUnit.DAYS.between(it.date, now) >= REVIEW_MIN_AGE_DAYS
    }
    if (eligible.isEmpty()) return emptyList()

    val sameDay = eligible.filter {
        val d = it.date.atZone(zone).toLocalDate()
        d.monthValue == today.monthValue && d.dayOfMonth == today.dayOfMonth
    }
    val sameDayIds = sameDay.map { it.identifier }.toSet()
    val rest = eligible.filter { it.identifier !in sameDayIds }.sortedByDescending { it.date }

    return (sameDay.sortedByDescending { it.date } + rest.shuffled())
        .distinctBy { it.identifier }
        .take(REVIEW_BATCH)
}

@Composable
private fun ReviewMemoCard(
    memo: MemoEntity,
    onClick: (MemoEntity) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .noRippleClick { onClick(memo) }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = REVIEW_DATE_FORMAT.format(memo.date.atZone(ZoneId.systemDefault())),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Markdown(
                text = memo.content,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ReviewFinishCard(
    memoCount: Int,
    oldestDaysAgo: Long,
    onAgain: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 32.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "✨", fontSize = 36.sp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = R.string.review_finish_headline.string.format(memoCount),
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = R.string.review_finish_caption.string.format(oldestDaysAgo),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = R.string.review_finish_tip.string,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
            // 40dp 高、20dp 圆角的主色胶囊（`drawable/bg_review_again_pill`）
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .noRippleClick(onAgain)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = R.string.review_again.string,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun EmptyReviewCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 30.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = "🥺", fontSize = 48.sp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = R.string.review_empty_title.string,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = R.string.review_empty_hint.string,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private val REVIEW_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")
