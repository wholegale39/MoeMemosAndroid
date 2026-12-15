package me.mudkip.moememos.ui.page.memos

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** 一次洞察结果，也是「历史洞察」列表里的一行。 */
internal data class InsightRecord(
    val title: String,
    val body: String,
    val rangeLabel: String,
    val memoCount: Int,
    val createdAt: Instant,
)

/** 闪念洞察中心的 6 个 tab（截图上的一行）：精选 / 回顾 / 决策 / 觉察 / 灵感 / 我的。 */
private enum class InsightTab(val label: String) {
    FEATURED("精选"),
    REVIEW("回顾"),
    DECISION("决策"),
    AWARENESS("觉察"),
    INSPIRATION("灵感"),
    MINE("我的"),
}

/**
 * 一张视角卡。卡片上的标题/副标题照 flomo 新版截图；[focus] 是真正发给模型的视角要求，
 * [days] 决定读最近多少天的笔记，[tint] 同时决定图标颜色和卡片左上角的淡色晕染。
 */
private data class InsightPerspective(
    val id: String,
    val title: String,
    val subtitle: String,
    val focus: String,
    val tab: InsightTab,
    val days: Int,
    val tint: Color,
    val iconRes: Int,
    val isNew: Boolean = false,
)

private val Violet = Color(0xFF7472E6)
private val Leaf = Color(0xFF43C17F)
private val Apricot = Color(0xFFE98456)
private val Sky = Color(0xFF5D8EF0)
private val Indigo = Color(0xFF5D7FE8)
private val Lime = Color(0xFF57C46B)
private val Teal = Color(0xFF3FC18E)

private val InsightPerspectives: List<InsightPerspective> = listOf(
    // ── 精选（12，按 flomo 5.7.0 实测顺序） ──
    InsightPerspective(
        id = "daily_news", title = "每日新知", subtitle = "从你的一条笔记出发，讲一个你还没记过的新知识点。",
        focus = "从最近的笔记里挑出一条最值得展开的，顺着它延伸出今天值得想的新知，温和、具体、有落点",
        tab = InsightTab.FEATURED, days = 2, tint = Violet, iconRes = R.drawable.flomo_ic_hub_pinwheel, isNew = true
    ),
    InsightPerspective(
        id = "echo", title = "幸福回响", subtitle = "从笔记里，看见你最清楚的那一个幸福来源，它怎样悄悄滋养你，以及怎样再次发生。",
        focus = "从笔记里找出让作者真正感到幸福、满足的瞬间和反复出现的来源，说清楚它们为什么重要",
        tab = InsightTab.FEATURED, days = 30, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_flower, isNew = true
    ),
    InsightPerspective(
        id = "default", title = "默认洞察", subtitle = "找出笔记里反复出现的主题和没意识到的联系，凝练成一句你能带走的话",
        focus = "找出这段时间笔记里反复出现的主题、情绪和没说出口的在意，凝练成一句能带走的话",
        tab = InsightTab.FEATURED, days = 30, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_diamond
    ),
    InsightPerspective(
        id = "mbti", title = "MBTI 分析", subtitle = "从笔记里推断你的 MBTI 类型，每一维都给出依据",
        focus = "根据笔记里的表达方式、关注点和决策习惯，谨慎推断作者的 MBTI 倾向与依据，并注明这只是倾向而非定论",
        tab = InsightTab.FEATURED, days = 90, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_grid
    ),
    InsightPerspective(
        id = "values", title = "价值澄清", subtitle = "从笔记里找出你真正看重的东西，从混乱回到核心",
        focus = "从笔记里找出作者真正看重、反复为之投入时间和情绪的价值，并指出哪些价值之间在互相拉扯",
        tab = InsightTab.FEATURED, days = 90, tint = Sky, iconRes = R.drawable.flomo_ic_hub_plus
    ),
    InsightPerspective(
        id = "willing", title = "愿与不愿", subtitle = "从笔记里，看见你不想继续的生活，以及当下真正靠近的方向",
        focus = "从笔记里，看见作者不愿继续什么样的生活、不愿成为什么样的人，以及作者当下真正想靠近的方向",
        tab = InsightTab.FEATURED, days = 30, tint = Indigo, iconRes = R.drawable.flomo_ic_hub_infinity, isNew = true
    ),
    InsightPerspective(
        id = "five_wealth", title = "五种财富", subtitle = "看你在时间、关系、内心、身体和金钱上各自是否富足",
        focus = "从笔记里观察作者在时间、关系、内心、身体、金钱五个维度上的投入与富足程度，各用一句话说清楚",
        tab = InsightTab.FEATURED, days = 90, tint = Lime, iconRes = R.drawable.flomo_ic_hub_star, isNew = true
    ),
    InsightPerspective(
        id = "cbt", title = "CBT 疗法", subtitle = "找出笔记里最突出的一个思维陷阱，给你马上能试的小练习",
        focus = "用认知行为疗法(CBT)的视角，找出笔记里最突出的自动化思维或思维陷阱，并给出温和、马上能试的小练习",
        tab = InsightTab.FEATURED, days = 30, tint = Teal, iconRes = R.drawable.flomo_ic_hub_pinwheel
    ),
    InsightPerspective(
        id = "reverse", title = "逆向思考", subtitle = "通过芒格的逆向思维来考察笔记中的关键目标",
        focus = "用芒格的逆向思维，先想清楚什么会让作者的目标彻底失败，再反推笔记中现在就该避免的事",
        tab = InsightTab.FEATURED, days = 90, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_target
    ),
    InsightPerspective(
        id = "second_order", title = "二阶思考", subtitle = "顺着笔记里的做法往下推一步，看见被忽略的后果",
        focus = "顺着笔记里的做法或判断往下多推一步，指出可能被忽略的二阶后果与连锁反应",
        tab = InsightTab.FEATURED, days = 60, tint = Sky, iconRes = R.drawable.flomo_ic_hub_infinity
    ),
    InsightPerspective(
        id = "life_dashboard", title = "人生仪表盘", subtitle = "给健康、工作、娱乐、爱各打一分，分清哪些卡点能改、哪些只能接受",
        focus = "从笔记里给健康、工作、娱乐、爱四个维度各打一分并说明依据，分清哪些卡点能改、哪些只能接受",
        tab = InsightTab.FEATURED, days = 30, tint = Lime, iconRes = R.drawable.flomo_ic_hub_grid
    ),
    InsightPerspective(
        id = "action_guide", title = "行动指南", subtitle = "将笔记中的困惑与纠结转化为具体的行动建议",
        focus = "把笔记中的困惑与纠结转化为具体、可执行的行动建议，最多三条，每条都能今天开始",
        tab = InsightTab.FEATURED, days = 30, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_star
    ),

    // ── 回顾（6） ──
    InsightPerspective(
        id = "friend_trace", title = "友情有迹", subtitle = "从笔记中，看见你当下靠近朋友的方式",
        focus = "从笔记里看见作者当下靠近朋友、维系友情的方式，以及哪些关系在滋养作者",
        tab = InsightTab.REVIEW, days = 90, tint = Violet, iconRes = R.drawable.flomo_ic_hub_flower
    ),
    InsightPerspective(
        id = "review_default", title = "默认洞察", subtitle = "找出笔记里反复出现的主题和没意识到的联系，凝练成一句你能带走的话",
        focus = "找出这段时间笔记里反复出现的主题、情绪和没说出口的在意，凝练成一句能带走的话",
        tab = InsightTab.REVIEW, days = 30, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_diamond
    ),
    InsightPerspective(
        id = "daily_affirm", title = "每日肯定", subtitle = "发现日记中值得骄傲的小事，温暖鼓励并启发成长",
        focus = "从最近的日记里发现值得骄傲的小事，给出温暖的肯定，并启发下一步成长",
        tab = InsightTab.REVIEW, days = 2, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_star
    ),
    InsightPerspective(
        id = "weekly_review", title = "每周复盘", subtitle = "让未来的你读完一周笔记，写回一封见证成长的信",
        focus = "以未来自己的口吻读完这一周的笔记，写回一封见证成长的信",
        tab = InsightTab.REVIEW, days = 7, tint = Violet, iconRes = R.drawable.flomo_ic_hub_pinwheel
    ),
    InsightPerspective(
        id = "resource", title = "资源挖掘", subtitle = "画出你的依靠地图：内在、关系和外在，哪些在撑着你",
        focus = "从笔记里画出作者的依靠地图：内在力量、人际关系、外部资源，各自哪些在撑着作者",
        tab = InsightTab.REVIEW, days = 90, tint = Sky, iconRes = R.drawable.flomo_ic_hub_plus
    ),
    InsightPerspective(
        id = "key_people", title = "关键人物", subtitle = "发现笔记中反复出现的名字，理解 TA 对你的影响",
        focus = "找出笔记里反复出现的人名，理解这个人对作者意味着什么、带来了怎样的影响",
        tab = InsightTab.REVIEW, days = 90, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_flower
    ),

    // ── 决策（8） ──
    InsightPerspective(
        id = "dec_willing", title = "愿与不愿", subtitle = "从笔记里，看见你不想继续的生活，以及当下真正靠近的方向",
        focus = "从笔记里，看见作者不愿继续什么样的生活、不愿成为什么样的人，以及作者当下真正想靠近的方向",
        tab = InsightTab.DECISION, days = 30, tint = Indigo, iconRes = R.drawable.flomo_ic_hub_infinity
    ),
    InsightPerspective(
        id = "dec_values", title = "价值澄清", subtitle = "从笔记里找出你真正看重的东西，从混乱回到核心",
        focus = "从笔记里找出作者真正看重、反复为之投入时间和情绪的价值，并指出哪些价值之间在互相拉扯",
        tab = InsightTab.DECISION, days = 90, tint = Sky, iconRes = R.drawable.flomo_ic_hub_plus
    ),
    InsightPerspective(
        id = "dec_reverse", title = "逆向思考", subtitle = "通过芒格的逆向思维来考察笔记中的关键目标",
        focus = "用芒格的逆向思维，先想清楚什么会让作者的目标彻底失败，再反推笔记中现在就该避免的事",
        tab = InsightTab.DECISION, days = 90, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_target
    ),
    InsightPerspective(
        id = "dec_second_order", title = "二阶思考", subtitle = "顺着笔记里的做法往下推一步，看见被忽略的后果",
        focus = "顺着笔记里的做法或判断往下多推一步，指出可能被忽略的二阶后果与连锁反应",
        tab = InsightTab.DECISION, days = 60, tint = Teal, iconRes = R.drawable.flomo_ic_hub_infinity
    ),
    InsightPerspective(
        id = "dec_action", title = "行动指南", subtitle = "将笔记中的困惑与纠结转化为具体的行动建议",
        focus = "把笔记中的困惑与纠结转化为具体、可执行的行动建议，最多三条，每条都能今天开始",
        tab = InsightTab.DECISION, days = 30, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_star
    ),
    InsightPerspective(
        id = "multi_model", title = "多元思维", subtitle = "借芒格的决策方法，权衡机会成本与复利，多角度看笔记里的选择",
        focus = "借芒格的多元思维模型，从机会成本、复利和多个学科角度权衡笔记里的选择",
        tab = InsightTab.DECISION, days = 90, tint = Violet, iconRes = R.drawable.flomo_ic_hub_grid
    ),
    InsightPerspective(
        id = "first_principles", title = "追问本质", subtitle = "借亚里士多德的第一性原理，追问笔记背后的假设",
        focus = "借第一性原理，追问笔记里的判断背后有哪些未说出口的假设，并把它们拆开检验",
        tab = InsightTab.DECISION, days = 60, tint = Sky, iconRes = R.drawable.flomo_ic_hub_diamond
    ),
    InsightPerspective(
        id = "main_contradiction", title = "主要矛盾", subtitle = "源自《矛盾论》，帮你识别笔记中的对立面，找到核心的矛盾",
        focus = "源自《矛盾论》，识别笔记里相互对立的力量与需求，找出当下最核心的矛盾",
        tab = InsightTab.DECISION, days = 30, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_pinwheel
    ),

    // ── 觉察（13） ──
    InsightPerspective(
        id = "awa_echo", title = "幸福回响", subtitle = "从笔记里，看见你最清楚的那一个幸福来源，它怎样悄悄滋养你，以及怎样再次发生。",
        focus = "从笔记里找出让作者真正感到幸福、满足的瞬间和反复出现的来源，说清楚它们为什么重要",
        tab = InsightTab.AWARENESS, days = 30, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_flower
    ),
    InsightPerspective(
        id = "awa_wealth", title = "五种财富", subtitle = "看你在时间、关系、内心、身体和金钱上各自是否富足",
        focus = "从笔记里观察作者在时间、关系、内心、身体、金钱五个维度上的投入与富足程度，各用一句话说清楚",
        tab = InsightTab.AWARENESS, days = 90, tint = Lime, iconRes = R.drawable.flomo_ic_hub_star
    ),
    InsightPerspective(
        id = "awa_mbti", title = "MBTI 分析", subtitle = "从笔记里推断你的 MBTI 类型，每一维都给出依据",
        focus = "根据笔记里的表达方式、关注点和决策习惯，谨慎推断作者的 MBTI 倾向与依据，并注明这只是倾向而非定论",
        tab = InsightTab.AWARENESS, days = 90, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_grid
    ),
    InsightPerspective(
        id = "awa_cbt", title = "CBT 疗法", subtitle = "找出笔记里最突出的一个思维陷阱，给你马上能试的小练习",
        focus = "用认知行为疗法(CBT)的视角，找出笔记里最突出的自动化思维或思维陷阱，并给出温和、马上能试的小练习",
        tab = InsightTab.AWARENESS, days = 30, tint = Teal, iconRes = R.drawable.flomo_ic_hub_pinwheel
    ),
    InsightPerspective(
        id = "awa_dashboard", title = "人生仪表盘", subtitle = "给健康、工作、娱乐、爱各打一分，分清哪些卡点能改、哪些只能接受",
        focus = "从笔记里给健康、工作、娱乐、爱四个维度各打一分并说明依据，分清哪些卡点能改、哪些只能接受",
        tab = InsightTab.AWARENESS, days = 30, tint = Lime, iconRes = R.drawable.flomo_ic_hub_target
    ),
    InsightPerspective(
        id = "heart_question", title = "心底之问", subtitle = "发现你反复问自己的问题，找到内心真正的困惑",
        focus = "发现作者在笔记里反复问自己的问题，找到内心真正的困惑并试着回应它",
        tab = InsightTab.AWARENESS, days = 90, tint = Indigo, iconRes = R.drawable.flomo_ic_hub_infinity
    ),
    InsightPerspective(
        id = "seven_selves", title = "自我七面", subtitle = "从价值观、热情、抱负等七个方面，看清笔记里的你",
        focus = "从价值观、热情、抱负、关系、习惯等七个方面，勾勒出笔记里的作者",
        tab = InsightTab.AWARENESS, days = 90, tint = Violet, iconRes = R.drawable.flomo_ic_hub_pinwheel
    ),
    InsightPerspective(
        id = "portrait", title = "个人画像", subtitle = "把笔记整理成一份完整的个人画像，最后给你一个定义",
        focus = "把作者的笔记整理成一份完整的个人画像，最后用一个词或一句话给出定义",
        tab = InsightTab.AWARENESS, days = 180, tint = Sky, iconRes = R.drawable.flomo_ic_hub_diamond
    ),
    InsightPerspective(
        id = "blind_spot", title = "盲区探索", subtitle = "从笔记挖出三个你看不见却能改变你的真相",
        focus = "从笔记里挖出三个作者自己看不见、却可能改变作者的真相，语气温和但坦诚",
        tab = InsightTab.AWARENESS, days = 90, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_flower
    ),
    InsightPerspective(
        id = "soul_question", title = "灵魂拷问", subtitle = "找出笔记中的思维盲点并用尖锐问题推动反思",
        focus = "找出笔记中的思维盲点，用两三个尖锐但不冒犯的问题推动作者反思",
        tab = InsightTab.AWARENESS, days = 60, tint = Teal, iconRes = R.drawable.flomo_ic_hub_target
    ),
    InsightPerspective(
        id = "meaning_radar", title = "意义雷达", subtitle = "解析笔记中的意义来源与缺口，定位你的动力核心",
        focus = "解析笔记里意义的来源与缺口，定位作者真正的动力核心",
        tab = InsightTab.AWARENESS, days = 90, tint = Leaf, iconRes = R.drawable.flomo_ic_hub_star
    ),
    InsightPerspective(
        id = "act", title = "ACT 疗法", subtitle = "看你在和哪些情绪较劲，学着与它共处，找到下一步",
        focus = "用接纳承诺疗法(ACT)的视角，看作者在和哪些情绪较劲，如何与它共处并迈出下一步",
        tab = InsightTab.AWARENESS, days = 60, tint = Sky, iconRes = R.drawable.flomo_ic_hub_plus
    ),
    InsightPerspective(
        id = "control", title = "可控之事", subtitle = "用斯多葛的控制二分法，分清哪些事值得你操心",
        focus = "用斯多葛的控制二分法，帮作者分清哪些事可控、哪些不可控，把精力放回可控之处",
        tab = InsightTab.AWARENESS, days = 30, tint = Indigo, iconRes = R.drawable.flomo_ic_hub_grid
    ),

    // ── 灵感（5） ──
    InsightPerspective(
        id = "insp_news", title = "每日新知", subtitle = "从你的一条笔记出发，讲一个你还没记过的新知识点。",
        focus = "从最近的笔记里挑出一条最值得展开的，顺着它延伸出今天值得想的新知，温和、具体、有落点",
        tab = InsightTab.INSPIRATION, days = 2, tint = Violet, iconRes = R.drawable.flomo_ic_hub_pinwheel
    ),
    InsightPerspective(
        id = "compound_flywheel", title = "复利飞轮", subtitle = "从笔记中找出自己的需求与优势，将其组织成复用的复利飞轮",
        focus = "从笔记里找出作者的需求与优势，把它们组织成一个可以反复复用的复利飞轮",
        tab = InsightTab.INSPIRATION, days = 90, tint = Lime, iconRes = R.drawable.flomo_ic_hub_infinity
    ),
    InsightPerspective(
        id = "counter_intuition", title = "反直觉洞见", subtitle = "从笔记中挖掘反直觉的洞见，用案例和行动说透道理",
        focus = "从笔记里挖掘反直觉的洞见，用案例和可执行的行动把道理说透",
        tab = InsightTab.INSPIRATION, days = 90, tint = Apricot, iconRes = R.drawable.flomo_ic_hub_diamond
    ),
    InsightPerspective(
        id = "director", title = "导演视角", subtitle = "用导演视角分析笔记，看如何改写人生剧本",
        focus = "用导演的视角分析笔记里的人生片段，看作者可以怎样改写接下来的剧本",
        tab = InsightTab.INSPIRATION, days = 90, tint = Violet, iconRes = R.drawable.flomo_ic_hub_star
    ),
    InsightPerspective(
        id = "topic_extension", title = "主题延伸", subtitle = "以写书的视角，探索笔记中的主题并找到延伸方向",
        focus = "以写一本书的视角，梳理笔记里的主题，并找到值得继续延伸的方向",
        tab = InsightTab.INSPIRATION, days = 90, tint = Sky, iconRes = R.drawable.flomo_ic_hub_target
    ),
)

/**
 * flomo 的「AI 洞察」页（新版视角中心）。
 *
 * 布局照截图量出来的值：
 *
 * | 元素 | 实测值 |
 * |---|---|
 * | 页面底 | `#F9F9F9` |
 * | 顶栏 | 圆形白底关闭钮（40dp，阴影）+ 居中标题「AI 洞察」19sp 粗体 + 右侧白胶囊（时钟 + 加号） |
 * | 主视觉 | 蓝绿渐变小环（48dp）+ 渐变标题「选择任意视角，开始洞察」22sp |
 * | 标签页 | 精选 / 回顾 / 决策 / 觉察 / 灵感 / 我的，选中 #30CF79 + 3dp 短下划线，未选 #7A7A7A |
 * | 卡片 | 双列、左右 10dp、间距 10dp、圆角 16dp、白底左上角带视角色淡晕；图标 22dp、NEW 徽章 #E47571 |
 *
 * 每张卡点下去就是拿对应视角去读最近 N 天的笔记，复用 [MemoAiService.insightForPerspective]。
 */
@Composable
fun AiInsightPage(navController: NavHostController) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memosViewModel = LocalMemos.current
    val aiStorage = remember { AiSettingsStorage(context) }
    val aiService = remember { MemoAiService() }

    var activeTab by rememberSaveable { mutableStateOf(InsightTab.FEATURED.name) }
    val tab = InsightTab.valueOf(activeTab)

    var result by remember { mutableStateOf<InsightRecord?>(null) }
    var history by remember { mutableStateOf(InsightStore.load(context)) }
    var showHistory by remember { mutableStateOf(false) }
    var loadingStep by remember { mutableStateOf<InsightStep?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }

    var hiddenIds by remember { mutableStateOf(InsightHubPrefs.hidden(context)) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    val notConfigured = stringResource(R.string.ai_not_configured)
    val failedText = stringResource(R.string.ai_failed)

    fun runPerspective(title: String, focus: String, days: Int) {
        val from = Instant.now().minus(days.toLong(), ChronoUnit.DAYS)
        val scoped = memosViewModel.memos
            .filter { !it.archived && it.date >= from }
            .sortedBy { it.date }
        if (scoped.isEmpty()) {
            message = "最近 $days 天还没有笔记，先记几条再试这个视角。"
            return
        }
        result = null
        loadingStep = InsightStep.Collecting
        scope.launch {
            val settings = aiStorage.get()
            if (!settings.isEnabled) {
                loadingStep = null
                message = notConfigured
                return@launch
            }
            loadingStep = InsightStep.Thinking
            runCatching {
                aiService.insightForPerspective(settings, scoped, title, focus)
            }.onSuccess { raw ->
                val label = when {
                    days <= 1 -> "今天"
                    days <= 2 -> "最近 2 天"
                    days >= 365 -> "最近一年"
                    else -> "最近 $days 天"
                }
                val record = parseInsight(raw, label, scoped.size, title)
                result = record
                history = InsightStore.prepend(context, record)
            }.onFailure {
                message = it.message ?: failedText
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
                failedText
            }
        }
    }

    fun hidePerspective(id: String) {
        val next = hiddenIds + id
        hiddenIds = next
        InsightHubPrefs.save(context, next)
    }

    fun restorePerspective(id: String) {
        val next = hiddenIds - id
        hiddenIds = next
        InsightHubPrefs.save(context, next)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9F9F9))
    ) {
        // ── 顶栏：左圆钮 / 居中标题 / 右侧白胶囊 ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(64.dp)
                .padding(horizontal = 12.dp)
        ) {
            // 左：有结果或在加载时当作返回，否则关闭整页
            val backToHub = result != null
            CircleHeaderButton(
                iconRes = if (backToHub) R.drawable.flomo_ic_lucide_chevron_left else R.drawable.flomo_ic_xmark_16,
                contentDescription = if (backToHub) "返回视角列表" else stringResource(R.string.insight_close),
                enabled = loadingStep == null,
                modifier = Modifier.align(Alignment.CenterStart),
                onClick = {
                    if (backToHub) {
                        result = null
                    } else {
                        navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
                    }
                }
            )
            Text(
                text = R.string.insight_title.string,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1F1F),
                modifier = Modifier.align(Alignment.Center)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .height(40.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(20.dp),
                        clip = false,
                        ambientColor = Color(0x14000000),
                        spotColor = Color(0x14000000)
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .noRippleClick {
                            history = InsightStore.load(context)
                            showHistory = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_clock_16),
                        contentDescription = R.string.insight_history.string,
                        modifier = Modifier.size(18.dp),
                        tint = Color(0xFF3C3C3C)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .noRippleClick { showCustomDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flomo_ic_common_title_add),
                        contentDescription = "自定义视角",
                        modifier = Modifier.size(18.dp),
                        tint = Color(0xFF3C3C3C)
                    )
                }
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
                onBackToHub = { result = null },
                modifier = Modifier.weight(1f)
            )
            else -> InsightHub(
                tab = tab,
                perspectives = InsightPerspectives.filter { it.tab == tab && it.id !in hiddenIds },
                hiddenCount = hiddenIds.size,
                history = history,
                hint = hint,
                onTabSelect = { activeTab = it.name },
                onPerspectiveClick = { runPerspective(it.title, it.focus, it.days) },
                onHide = { hidePerspective(it.id) },
                onOpenHistory = {
                    history = InsightStore.load(context)
                    showHistory = true
                },
                onOpenCustom = { showCustomDialog = true },
                onOpenRestore = { showRestoreDialog = true },
                onOpenRecord = { record ->
                    result = record
                    hint = null
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showHistory) {
        InsightHistoryDialog(
            history = history,
            onOpen = { record ->
                result = record
                showHistory = false
            },
            onDismiss = { showHistory = false }
        )
    }

    if (showCustomDialog) {
        InsightCustomDialog(
            onStart = { prompt ->
                showCustomDialog = false
                runPerspective("自定义视角", prompt, 30)
            },
            onDismiss = { showCustomDialog = false }
        )
    }

    if (showRestoreDialog) {
        val hidden = InsightPerspectives.filter { it.id in hiddenIds }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("恢复隐藏的视角") },
            text = {
                if (hidden.isEmpty()) {
                    Text("没有隐藏的视角", color = Color(0xFF9D9D9D))
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        hidden.forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clickable { restorePerspective(p.id) }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = p.title,
                                    fontSize = 15.sp,
                                    color = Color(0xFF323232),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(text = "恢复", fontSize = 14.sp, color = Color(0xFF30CF79))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showRestoreDialog = false
                    showCustomDialog = false
                }) { Text(R.string.close.string) }
            }
        )
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text(R.string.insight_title.string) },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = { message = null }) { Text(R.string.close.string) }
            }
        )
    }
}

/** 顶栏左侧的白色圆形按钮（关闭 / 返回）。 */
@Composable
private fun CircleHeaderButton(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clickModifier = if (enabled) Modifier.noRippleClick(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .size(40.dp)
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color(0x14000000),
                spotColor = Color(0x14000000)
            )
            .clip(CircleShape)
            .background(Color.White)
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(16.dp),
            tint = if (enabled) Color(0xFF1F1F1F) else Color(0xFFBDBDBD)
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
        InsightRing(size = 56.dp)
        Spacer(modifier = Modifier.height(22.dp))
        CircularProgressIndicator(
            modifier = Modifier.size(26.dp),
            strokeWidth = 2.dp,
            color = Color(0xFF30CF79)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (step == InsightStep.Collecting) {
                R.string.insight_collecting.string
            } else {
                R.string.insight_thinking.string
            },
            fontSize = 15.sp,
            color = Color(0xFF9D9D9D)
        )
    }
}

/** 蓝绿渐变小环：外圈渐变圆环 + 中间一颗青绿圆点（对应 flomo 截图里的主视觉）。 */
@Composable
private fun InsightRing(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = this.size.minDimension * 0.115f
        val radius = (this.size.minDimension - strokeWidth) / 2f
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(
                    Color(0xFF4E8BF5),
                    Color(0xFF3FCB92),
                    Color(0xFF4FB0C9),
                    Color(0xFF5C7FEC),
                    Color(0xFF4E8BF5)
                )
            ),
            radius = radius,
            style = Stroke(width = strokeWidth)
        )
        drawCircle(
            color = Color(0xFF3BB9A4),
            radius = this.size.minDimension * 0.085f
        )
    }
}

@Composable
private fun InsightHub(
    tab: InsightTab,
    perspectives: List<InsightPerspective>,
    hiddenCount: Int,
    history: List<InsightRecord>,
    hint: String?,
    onTabSelect: (InsightTab) -> Unit,
    onPerspectiveClick: (InsightPerspective) -> Unit,
    onHide: (InsightPerspective) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCustom: () -> Unit,
    onOpenRestore: () -> Unit,
    onOpenRecord: (InsightRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(18.dp))
        InsightRing(size = 48.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(modifier = Modifier.height(16.dp))

        // 渐变标题：直接给文字上横向蓝→绿渐变画刷（Compose 1.10 的 TextStyle(brush=...)）
        Text(
            text = R.string.insight_pick_scope.string,
            style = TextStyle(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF5B8BF0), Color(0xFF3FC98F))
                ),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(26.dp))

        // ── 标签页 ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InsightTab.values().forEach { entry ->
                val active = entry == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .noRippleClick { onTabSelect(entry) }
                        .padding(top = 6.dp, bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = entry.label,
                        fontSize = 16.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) Color(0xFF30CF79) else Color(0xFF7A7A7A)
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (active) Color(0xFF30CF79) else Color.Transparent)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (hint != null) {
            Text(
                text = hint,
                fontSize = 13.sp,
                color = Color(0xFF30CF79),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 8.dp)
            )
        }

        if (tab == InsightTab.MINE) {
            // 我的：三个动作入口 + 最近的历史洞察
            val mineCards = listOf(
                Triple(
                    "历史洞察",
                    if (history.isEmpty()) "还没有洞察记录" else "共 ${history.size} 条，点开看最近一次",
                    Violet
                ) to { onOpenHistory() },
                Triple(
                    "自定义视角",
                    "写一个问题，让 AI 只从这个角度看你的笔记",
                    Sky
                ) to { onOpenCustom() },
                Triple(
                    if (hiddenCount > 0) "恢复隐藏的视角" else "隐藏的视角",
                    if (hiddenCount > 0) "已隐藏 $hiddenCount 个，点这里恢复" else "目前在「精选」里没有隐藏任何视角",
                    Apricot
                ) to { onOpenRestore() },
            )
            mineCards.forEach { (info, action) ->
                val (title, subtitle, tint) = info
                InsightWideCard(
                    title = title,
                    subtitle = subtitle,
                    tint = tint,
                    onClick = action,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            if (history.isNotEmpty()) {
                Text(
                    text = "最近的洞察",
                    fontSize = 13.sp,
                    color = Color(0xFF9D9D9D),
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp)
                )
                history.take(6).forEach { record ->
                    InsightWideCard(
                        title = record.title,
                        subtitle = "${record.rangeLabel} · ${record.memoCount} 条 · " +
                            INSIGHT_TIME_FORMAT.format(record.createdAt.atZone(ZoneId.systemDefault())),
                        tint = Leaf,
                        onClick = { onOpenRecord(record) },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            return@Column
        }

        if (perspectives.isEmpty()) {
            Text(
                text = "这个分类里的视角都被隐藏了，去「我的」里恢复",
                fontSize = 14.sp,
                color = Color(0xFF9D9D9D),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 40.dp)
            )
        }

        // ── 双列视角卡片 ──
        Column(modifier = Modifier.padding(horizontal = 10.dp)) {
            perspectives.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { perspective ->
                        PerspectiveCard(
                            perspective = perspective,
                            onClick = { onPerspectiveClick(perspective) },
                            onHide = { onHide(perspective) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun PerspectiveCard(
    perspective: InsightPerspective,
    onClick: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .shadow(
                elevation = 3.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x0F000000),
                spotColor = Color(0x0F000000)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        perspective.tint.copy(alpha = 0.14f),
                        Color.White,
                        Color.White
                    ),
                    start = Offset.Zero,
                    end = Offset(520f, 460f)
                )
            )
            .noRippleClick(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 13.dp)
                .heightIn(min = 126.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(perspective.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = perspective.tint
                )
                Spacer(modifier = Modifier.weight(1f))
                if (perspective.isNew) {
                    NewTag()
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Box {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { menuOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_ellipsis_16),
                            contentDescription = R.string.more.string,
                            modifier = Modifier.size(14.dp),
                            tint = Color(0xFF9D9D9D)
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("开始洞察") },
                            onClick = {
                                menuOpen = false
                                onClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("隐藏该视角") },
                            onClick = {
                                menuOpen = false
                                onHide()
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = perspective.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1F1F),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = perspective.subtitle,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Color(0xFF9D9D9D),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 「我的」页与历史列表用的整行卡。 */
@Composable
private fun InsightWideCard(
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .noRippleClick(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(tint)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F1F1F),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = Color(0xFF9D9D9D),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 卡片右上角的 NEW 徽章（截图里约 27×19dp、圆角 4dp、#E47571 底）。 */
@Composable
private fun NewTag() {
    Box(
        modifier = Modifier
            .height(19.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFE47571))
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "NEW",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun InsightCustomDialog(
    onStart: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var prompt by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义视角") },
        text = {
            Column {
                Text(
                    text = "告诉 AI 你想从哪个角度看最近 30 天的笔记。",
                    fontSize = 13.sp,
                    color = Color(0xFF9D9D9D)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    minLines = 3,
                    maxLines = 6,
                    placeholder = { Text("例如：分析我最近反复拖延的事情") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onStart(prompt.trim()) },
                enabled = prompt.isNotBlank()
            ) { Text(R.string.insight_start.string) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(R.string.cancel.string) }
        }
    )
}

@Composable
private fun InsightHistoryDialog(
    history: List<InsightRecord>,
    onOpen: (InsightRecord) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(R.string.insight_history.string) },
        text = {
            if (history.isEmpty()) {
                Text(
                    text = R.string.insight_history_empty.string,
                    color = Color(0xFF9D9D9D)
                )
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    history.forEach { record ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .noRippleClick { onOpen(record) }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = record.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF323232)
                            )
                            Text(
                                text = "${record.rangeLabel} · ${record.memoCount} 条 · " +
                                    INSIGHT_TIME_FORMAT.format(
                                        record.createdAt.atZone(ZoneId.systemDefault())
                                    ),
                                fontSize = 12.sp,
                                color = Color(0xFF9D9D9D)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(R.string.close.string)
            }
        }
    )
}

@Composable
private fun InsightResult(
    record: InsightRecord,
    saving: Boolean,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onBackToHub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "${record.rangeLabel} · ${record.memoCount} 条笔记",
            fontSize = 12.sp,
            color = Color(0xFF9D9D9D)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = record.title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F1F1F)
        )
        Spacer(modifier = Modifier.height(14.dp))
        record.body.split("\n\n").filter { it.isNotBlank() }.forEach { paragraph ->
            Text(
                text = paragraph.trim(),
                fontSize = 15.sp,
                lineHeight = 26.sp,
                color = Color(0xFF323232),
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillAction(
                label = R.string.insight_save_note.string,
                onClick = onSave
            )
            Spacer(modifier = Modifier.width(10.dp))
            PillAction(label = R.string.copy.string, onClick = onCopy, subtle = true)
            Spacer(modifier = Modifier.width(10.dp))
            PillAction(label = "换一个视角", onClick = onBackToHub, subtle = true)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun PillAction(
    label: String,
    onClick: () -> Unit,
    subtle: Boolean = false,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (subtle) Color(0xFFEDEDED) else Color(0xFF30CF79))
            .noRippleClick(onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = if (subtle) Color(0xFF5C5C5C) else Color.White
        )
    }
}

/** 把模型返回的「短标题 + 空行 + 正文」拆成可展示的两段。 */
private fun parseInsight(
    raw: String,
    rangeLabel: String,
    memoCount: Int,
    perspectiveTitle: String,
): InsightRecord {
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
        title = if (looksLikeTitle) first.trim('【', '】', '#', ' ') else "${perspectiveTitle} · 洞察",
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

/** 卡片「…」里隐藏掉的视角 id（只在本地记）。 */
private object InsightHubPrefs {
    private const val PREFS = "flomo_insight_hub"
    private const val KEY = "hidden_ids"

    fun hidden(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet())
            ?.toSet()
            ?: emptySet()

    fun save(context: Context, ids: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY, ids)
            .apply()
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("insight", text))
}

private val INSIGHT_TIME_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm")
