package me.mudkip.moememos.ui.page.memos

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.service.AiSettingsStorage
import me.mudkip.moememos.data.service.MemoAiService
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ui.component.noRippleClick
import me.mudkip.moememos.viewmodel.LocalMemos
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * flomo 的洞察视角。文案与顺序取自 `activity_ai_insight` 的 `InsightFilterView`：
 * 今天 / 昨天 / 上周 / 上月 / 最近 30 天。
 */
private enum class InsightRange(
    val labelRes: Int,
) {
    TODAY(R.string.insight_range_today),
    YESTERDAY(R.string.insight_range_yesterday),
    LAST_WEEK(R.string.insight_range_last_week),
    LAST_MONTH(R.string.insight_range_last_month),
    RECENT_30(R.string.insight_range_recent_30);

    fun spans(): Pair<Instant, Instant> {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val today = LocalDate.now(zone)
        return when (this) {
            TODAY -> today.atStartOfDay(zone).toInstant() to now
            YESTERDAY -> today.minusDays(1).atStartOfDay(zone).toInstant() to
                today.atStartOfDay(zone).toInstant()
            LAST_WEEK -> {
                val thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                thisWeek.minusWeeks(1).atStartOfDay(zone).toInstant() to
                    thisWeek.atStartOfDay(zone).toInstant()
            }
            LAST_MONTH -> {
                val firstOfThisMonth = today.withDayOfMonth(1)
                firstOfThisMonth.minusMonths(1).atStartOfDay(zone).toInstant() to
                    firstOfThisMonth.atStartOfDay(zone).toInstant()
            }
            RECENT_30 -> now.minus(30, ChronoUnit.DAYS) to now
        }
    }
}

/** 一次洞察结果，也是「历史洞察」列表里的一行。 */
internal data class InsightRecord(
    val title: String,
    val body: String,
    val rangeLabel: String,
    val memoCount: Int,
    val createdAt: Instant,
)

/**
 * flomo 的「AI 洞察」页。
 *
 * 布局照 `activity_ai_insight.xml`：
 *
 * | 元素 | 实测值 |
 * |---|---|
 * | 页面底 | `backgroundsGroupedPrimary` = gray99 #F9F9F9 |
 * | 顶栏 | 60dp，左右 12dp，左 `ic_xmark_16`（36dp 点击区 + 10dp padding），右「历史洞察」（`ic_clock_16` 16dp + 15sp `textSubtle`） |
 * | 主视觉 | `ic_insight_symbol_2`（蓝绿球体，xxhdpi 位图） |
 * | 标题 | 21sp `DinBoldTextView`、`textRegular` = gray20 |
 * | 视角区 | `InsightFilterView`，`marginTop=36dp` |
 * | 主按钮 | 48dp 高、左右 24dp、`marginBottom=30dp`、16sp 白字「开始洞察」 |
 *
 * 与 flomo 的差异：flomo 用会员额度限制次数，这里直接用你在「设置 → AI 设置」
 * 里配的 OpenAI 兼容端点，没有额度概念。
 */
@Composable
fun AiInsightPage(navController: NavHostController) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memosViewModel = LocalMemos.current
    val aiStorage = remember { AiSettingsStorage(context) }
    val aiService = remember { MemoAiService() }

    var rangeName by rememberSaveable { mutableStateOf(InsightRange.RECENT_30.name) }
    val range = InsightRange.valueOf(rangeName)

    var result by remember { mutableStateOf<InsightRecord?>(null) }
    var history by remember { mutableStateOf(InsightStore.load(context)) }
    var showHistory by remember { mutableStateOf(false) }
    var loadingStep by remember { mutableStateOf<InsightStep?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var hint by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val notConfigured = R.string.ai_not_configured.string
    val failedText = R.string.ai_failed.string

    fun start() {
        val (from, to) = range.spans()
        val scoped = memosViewModel.memos
            .filter { !it.archived && it.date >= from && it.date <= to }
            .sortedBy { it.date }
        if (scoped.isEmpty()) {
            error = R.string.insight_memo_not_enough.string
            result = null
            return
        }
        error = null
        result = null
        loadingStep = InsightStep.Collecting
        scope.launch {
            val settings = aiStorage.get()
            if (!settings.isEnabled) {
                loadingStep = null
                error = notConfigured
                return@launch
            }
            loadingStep = InsightStep.Thinking
            runCatching {
                aiService.insightForRange(settings, scoped, range.labelRes.string)
            }.onSuccess { raw ->
                val record = parseInsight(raw, range.labelRes.string, scoped.size)
                result = record
                history = InsightStore.prepend(context, record)
            }.onFailure {
                error = it.message ?: failedText
            }
            loadingStep = null
        }
    }

    fun saveAsMemo() {
        val record = result ?: return
        if (saving) return
        saving = true
        scope.launch {
            val content = "# ${record.title}\n\n${record.body}"
            val response = memosViewModel.createMemo(content)
            saving = false
            hint = if (response is com.skydoves.sandwich.ApiResponse.Success) {
                R.string.insight_save_note.string
            } else {
                R.string.ai_failed.string
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 60dp 顶栏：左关闭、右历史洞察。flomo 把它放在页面顶部而不是底部。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(60.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .noRippleClick {
                        navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_xmark_16),
                    contentDescription = R.string.insight_close.string,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .noRippleClick {
                        history = InsightStore.load(context)
                        showHistory = true
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.flomo_ic_clock_16),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = R.string.insight_history.string,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when {
            loadingStep != null -> LoadingState(step = loadingStep!!)
            result != null -> InsightResult(
                record = result!!,
                saving = saving,
                onSave = { saveAsMemo() },
                onCopy = {
                    copyToClipboard(context, "${result!!.title}\n\n${result!!.body}")
                    hint = R.string.insight_copied.string
                },
                onAgain = { start() },
                modifier = Modifier.weight(1f)
            )
            else -> IdleState(
                range = range,
                error = error,
                hint = hint,
                onRangeChange = { rangeName = it.name },
                onStart = { start() },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text(R.string.insight_history.string) },
            text = {
                if (history.isEmpty()) {
                    Text(
                        text = R.string.insight_history_empty.string,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        history.forEach { record ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .noRippleClick {
                                        result = record
                                        error = null
                                        showHistory = false
                                    }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = record.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${record.rangeLabel} · ${record.memoCount} 条 · " +
                                        INSIGHT_TIME_FORMAT.format(
                                            record.createdAt.atZone(ZoneId.systemDefault())
                                        ),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistory = false }) {
                    Text(R.string.close.string)
                }
            }
        )
    }
}

private enum class InsightStep { Collecting, Thinking }

@Composable
private fun LoadingState(step: InsightStep) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = if (step == InsightStep.Collecting) {
                R.string.insight_collecting.string
            } else {
                R.string.insight_thinking.string
            },
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun IdleState(
    range: InsightRange,
    error: String?,
    hint: String?,
    onRangeChange: (InsightRange) -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(40.dp))

        // ic_insight_symbol_2：flomo 的蓝绿球体，直接用 APK 里的原图，不重绘
        Image(
            painter = painterResource(R.drawable.flomo_ic_insight_symbol_2),
            contentDescription = null,
            modifier = Modifier.size(100.dp)
        )

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = R.string.insight_title.string,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = R.string.insight_pick_scope.string,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(36.dp))
        InsightRangeChips(selected = range, onSelect = onRangeChange)

        if (error != null) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = error,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
        if (hint != null) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = hint,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        // 主按钮：48dp、左右 24dp、16sp 白字
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary)
                .noRippleClick(onStart),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = R.string.insight_start.string,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
private fun InsightRangeChips(
    selected: InsightRange,
    onSelect: (InsightRange) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        InsightRange.values().forEach { entry ->
            val active = entry == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                        else Color.Transparent
                    )
                    .border(
                        width = 1.dp,
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .noRippleClick { onSelect(entry) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.labelRes.string,
                    fontSize = 13.sp,
                    color = if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InsightResult(
    record: InsightRecord,
    saving: Boolean,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = "${record.rangeLabel} · ${record.memoCount} 条笔记",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = record.title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))
        record.body.split("\n\n").filter { it.isNotBlank() }.forEach { paragraph ->
            Text(
                text = paragraph.trim(),
                fontSize = 15.sp,
                lineHeight = 26.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillAction(
                label = R.string.insight_save_note,
                onClick = onSave
            )
            Spacer(modifier = Modifier.width(10.dp))
            PillAction(label = R.string.copy, onClick = onCopy, subtle = true)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun PillAction(
    label: Int,
    onClick: () -> Unit,
    subtle: Boolean = false,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (subtle) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
                else MaterialTheme.colorScheme.primary
            )
            .noRippleClick(onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.string,
            fontSize = 14.sp,
            color = if (subtle) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onPrimary
        )
    }
}

/** 把模型返回的「短标题 + 空行 + 正文」拆成可展示的两段。 */
private fun parseInsight(raw: String, rangeLabel: String, memoCount: Int): InsightRecord {
    val text = raw.trim()
    val lines = text.lines()
    val first = lines.firstOrNull()?.trim().orEmpty()
    val rest = lines.drop(1).joinToString("\n").trim()
    val looksLikeTitle = first.isNotBlank() &&
        first.length <= 20 &&
        !first.endsWith("。") &&
        !first.endsWith("，") &&
        rest.isNotBlank()
    return InsightRecord(
        title = if (looksLikeTitle) first.trim('【', '】', '#', ' ') else rangeLabel + "的洞察",
        body = if (looksLikeTitle) rest else text,
        rangeLabel = rangeLabel,
        memoCount = memoCount,
        createdAt = Instant.now()
    )
}

/** 历史洞察存在本地，最多留 20 条。 */
internal object InsightStore {
    private const val PREFS = "flomo_insight_history"
    private const val KEY = "records"
    private const val MAX = 20
    private const val SEP = "\u0001"

    fun load(context: Context): List<InsightRecord> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        return raw.split("\u0002").mapNotNull { row ->
            val parts = row.split(SEP)
            if (parts.size < 5) return@mapNotNull null
            runCatching {
                InsightRecord(
                    title = parts[0],
                    body = parts[1],
                    rangeLabel = parts[2],
                    memoCount = parts[3].toInt(),
                    createdAt = Instant.ofEpochMilli(parts[4].toLong())
                )
            }.getOrNull()
        }
    }

    fun prepend(context: Context, record: InsightRecord): List<InsightRecord> {
        val next = (listOf(record) + load(context)).take(MAX)
        val raw = next.joinToString("\u0002") { r ->
            listOf(
                r.title.replace(SEP, " "),
                r.body.replace(SEP, " "),
                r.rangeLabel,
                r.memoCount.toString(),
                r.createdAt.toEpochMilli().toString()
            ).joinToString(SEP)
        }
        prefs(context).edit().putString(KEY, raw).apply()
        return next
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("insight", text))
}

private val INSIGHT_TIME_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm")

