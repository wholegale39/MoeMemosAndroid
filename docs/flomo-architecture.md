# flomo 5.7.0 功能与架构拆解（含 MoeMemos + 自建 memos 的映射）

> 目的：不抄页面，抄**结构**。flomo 哪里值得学、哪里不值得学，以及"服务端换成自己的 memos"这一步到底要改什么。
>
> 证据来源：`flomo-5.7.0.apk`（2026-12 抓取）。代码层被 360 加固（`assets/libjiagu*.so` + 壳 `classes.dex`），jadx 只能解出壳，**所以本文没有一行反编译业务代码**，结论全部来自四类实证：
> 1. `AndroidManifest.xml` 组件表（1204 行 xmltree）
> 2. `assets/sentry-external-modules.txt` —— Sentry 自动记录的**全部依赖坐标+版本**（241 条，等于一份 build.gradle）
> 3. `res/layout/*` 布局名（595 个）+ 已提取的 XML
> 4. `zh.txt` 中文文案（4263 条）
>
> 标注「推断」的是从证据推出的结论，不是直接读到的实现。

---

## 一、技术栈（硬证据）

| 层 | flomo 用的 | 说明 |
|---|---|---|
| UI | **纯 View + ViewBinding + DataBinding**，`material 1.12`、`recyclerview`、`viewpager2`、`smartrefresh`、`constraintlayout` | 依赖清单里**没有任何 androidx.compose**。flomo 至今不是 Compose 应用 |
| 本地库 | **ObjectBox 4.3.1**（`io.objectbox` 全家桶）+ **MMKV 1.3.14** + Hawk | 主数据不是 SQLite/Room；同时引入了 `androidx.room 2.8.4`（推断：新模块迁移中或给内部库使用） |
| 网络 | **Retrofit 2.3.0 + Gson**、**OkHttp 4.9.0**、**okhttp-sse 4.9.0** | Retrofit 版本很旧；SSE 说明 AI 输出是**流式**的 |
| 图片 | **Fresco 3.6.0**（含 gif/webp/vito）+ Glide 4.16 + subsampling-scale-image-view + GPUImage + Conceal(`libconceal.so`) | 大图分块解码 + 本地图片加密 |
| 音视频 | **media3 1.6.0**（exoplayer / transformer / effect / muxer） | 不只是播放，还有**转码**（语音、实况照片） |
| Markdown | **commonmark 0.24.0**（tables、strikethrough）+ jsoup + tagsoup + **jlatexmath** | 公式渲染是单独的库，说明支持数学公式 |
| 存储上传 | **阿里云 OSS SDK 2.9.21** + okdownload | 图片/文件直传对象存储，不经过业务后端 |
| 推送 | 华为 HMS + 荣耀 + 小米 + OPPO + vivo，统一封装在 `com.flomo.push.*` | 国内四大家全接，`RECEIVE_BOOT_COMPLETED` + `SCHEDULE_EXACT_ALARM` |
| 崩溃/监控 | **Sentry 8.40**（NDK + replay）+ 友盟 | replay 说明会录屏回放用户操作 |
| 支付 | 支付宝 SDK + Google Play Billing 8.0.0 | 双通道 |
| 其他 | EventBus、guava、xlog、zxing、konfetti（撒花动效）、Walle（渠道包）、BlurView、XXPermissions | — |

**结论一：flomo 是"老派但扎实"的原生 Android 工程**——XML 布局、ObjectBox、Retrofit、四家推送。它没有用 Compose、没有用 Kotlin Flow 全家桶（EventBus 还在用）。
**这意味着它的"架构"不值得照抄**，值得抄的是它的**能力拆分方式**（下节）。MoeMemos 的 Compose + Room + Hilt + Flow 已经比它新，别退回去。

---

## 二、模块划分（包名即分层）

```
com.flomo.app
├── ui.activity.*           入口 Activity，按业务域再分包：
│   ├── memo.*              MemoDetail / MemoHistoryVersion / MemoHistoryRestore / MemoRelated
│   ├── insight.*           AIInsight / AIInsight2 / InsightHistory / InsightHistoryDetail / InsightTemplate
│   ├── randomwalk.*        RandomWalk / RandomWalkRecapShare
│   ├── cognitivemap.*      CognitiveMap / CognitiveMapShare
│   ├── aiagent.*           AiAgentActivity、find.AIFindActivity
│   ├── setting.*           含 setting.ai.*（AISetting / AIPersonalization / WeeklyInsightSetting）、setting.preference.*（字号、行高、显示、记录入口）、setting.widget.*
│   ├── review.*            ReviewPushManager
│   ├── tag.*               RenameTag / TagSort / EditNameAndIcon
│   ├── floatt.*            FloatMemo（浮窗）
│   ├── lab.*               实验特性：AliAsrHotword / LivePhotoParse / NewLab / PushCheck
│   ├── pay.*               ProActivityNew / UpgradeNudge / MaxCommunityImage
│   └── login.* / register.* 登录注册与问卷
├── agent.ui.*              Agent 独立域：chat / manage / manage.cron（定时任务）/ history
├── widget.*                12 个桌面小部件（见 §四）
├── service.*               RecordingService（录音前台服务）、QsTileService（下拉磁贴）、LocalNotificationService
├── push.*                  四家推送适配
└── wxapi.WXEntryActivity    微信回调
```

**结论二：flomo 的功能域是「记录 → 组织 → 回顾 → 洞察」四段式**，每段都有独立分包，且**回顾/洞察的页面数量远超记录页**（insight 5 个 Activity、widget 12 个）。它的护城河不在编辑器，在"把旧笔记重新喂给你"。

---

## 三、记录入口矩阵（flomo 真正的产品力）

| 入口 | 证据 | 备注 |
|---|---|---|
| 主输入页 | `ui.activity.InputActivity` + `activity_input.xml` | 工具条：`#` 标签、图片、`│`、粗体、列表、`│`、`…` |
| 底部弹层 | `FlomoComposerSheet`（本站已复刻） | 一句纯文本直发 |
| **浮窗** | `FloatMemoActivity` + `SYSTEM_ALERT_WINDOW` 权限 + 文案「加入浮窗 / 添加到浮窗 / 从浮窗移除 / 已清空浮窗中的 %1$d 条笔记」 | 悬浮球常驻，随手记 |
| **下拉磁贴** | `service.QsTileService` | 状态栏快捷开关 |
| **桌面快捷方式** | `activity.shortcut.MainBridge` / `BridgeAdd` | 长按图标直接进「文字 / 语音 / 图片」 |
| **12 个桌面小部件** | `Day/Week/Month` × `Bar/Grid`、`DaySearch`、`NightSearch`、`QuickAdd`、`QuickEntry`、`QuickVoice`、`TopBig/TopSmall` + 5 个 Config Activity | 回顾类 widget 是主力（日/周/月视图） |
| 语音 | `RecordingService` + `FOREGROUND_SERVICE_MICROPHONE` + 「AI 语音输入」「语音暂不可用」+ lab 里的 `AliAsrHotword` | 阿里 ASR + 热词 |
| 微信 | `wxapi.WXEntryActivity` + `BindWechatActivity` | 公众号/小程序带入 |
| 分享进入 | `text/plain` SEND（本站已接） | — |

**结论三：flomo 的留存靠"降低记录摩擦"**——浮窗、磁贴、快捷方式、小部件、语音，五个入口都不进 App 主页。这块我们目前只有主页输入条 + 语音页，**缺口最大的就是「不进 App 也能记」**。

---

## 四、回顾 / 洞察 / AI 体系

| 能力 | 组件 | 文案证据 | 依赖 |
|---|---|---|---|
| 每日回顾 | `fragment_review`、`view_memo_card_for_review`、`ReviewPushManagerActivity`、日/周/月 widget | 「回顾昨天写的笔记，挑一处值得继续想的发给你」「本周回顾：你记了 12 条笔记」「最多 3 条回顾规则」 | 本地 + 推送 |
| AI 洞察 | `AIInsightActivity` / `AIInsightActivity2` / `InsightTemplateActivity` / `InsightHistory(Detail)` / `InsightShare` | 「你有 %d 份待查看的洞察报告」「该洞察报告已被删除，无法再次查看」「返回洞察列表」 | **okhttp-sse 流式** + 服务端算力；洞察历史**持久化** |
| 随机漫步 | `RandomWalkActivity` / `RandomWalkRecapShare` | — | 笔记向量/关联 + 动画 |
| 认知地图 | `CognitiveMapActivity` / `CognitiveMapShare` | 「让笔记构成你的认知地图」「正在整理笔记、聚合主题并绘制地图」「开通 PRO 会员，查看认知地图」 | **PRO 限定**，服务端生成，异步任务（"生成中"状态） |
| AI Agent | `agent.ui.chat` / `manage` / `manage.cron` / `history`、`AiAgentActivity`、`AIFindActivity` | 「新建定时任务」「开启定时任务通知」「Agent 已添加到浮窗」「开通 MAX 会员，解锁 Agent」 | MAX 会员；**定时任务 + 通知 + 浮窗常驻** |
| AI 个性化 | `AISetting` / `AIPersonalization` / `AiStyleActivity` / `CustomPrompt` | 「AI 语音输入」 | 自定义提示词、文风 |
| 笔记历史 | `MemoHistoryVersion` / `MemoHistoryRestore` | 「自动保存 30 天内编辑过的历史版本」「请联网后再恢复历史版本」 | 服务端版本表 |
| 批注 | 文案「批注 / 添加批注」 | — | 服务端 |
| 搜索 | `SearchActivity` + 文案「我换个词再找「{keywords}」」「我再上网看看」「网上看了一圈」 | 本地先搜，搜不到**联网兜底**（Agent 化搜索） | 本地索引 + 云端 |

**结论四：flomo 的 AI 不是"给一条笔记做总结"，而是"在你的全量笔记上做检索 + 聚合 + 定时复访"**。它的三类产物——洞察报告、认知地图、随机漫步——都是**异步长任务 + 历史留存 + 可分享**。我们现在的 AI 洞察是单条 memo 同步调用，差距在这里，不在配色。

---

## 五、会员边界（说明哪些能力天然依赖服务端）

- PRO：认知地图、数据导出（「导出为 PRO 限定功能」「要导出笔记为离线网页或通过 CSV，请在大屏设备上通过网页操作」）、30 天历史版本
- MAX：AI Agent（含定时任务、浮窗常驻）
- 免费：记录、标签、回顾、基础洞察

**结论五：值得抄的产品判断是「客户端能力免费、算力和存储增值收费」**。我们把服务端换成自己的 memos 后，**这条边界会整体消失**——所有"服务端算力"变成"你自己的服务器 + 自己的 LLM key"。

---

## 六、把服务端换成 memos：能力映射表

MoeMemos 已经是 `SyncingRepository`（本地 Room 镜像 + 远端 memos）模式，和 flomo 的"本地优先 + 后台同步"是同一套骨架。差异在**服务端能提供什么**：

| flomo 能力 | flomo 的实现依赖 | memos server 能做到吗 | 我们的做法 |
|---|---|---|---|
| 笔记 CRUD + 标签 | 自有 API | ✅ memos v1 API（`/api/v1/memos`、`tags`） | 已实现 |
| 离线编辑 / 冲突 | ObjectBox + 同步队列 | ✅ 本地镜像 + `needsSync` 标记 | 已实现（本轮又加了误删保护） |
| 图片/附件 | OSS 直传 | ✅ memos `resources` 上传 | 已实现 |
| 全文搜索 | 本地索引 + 云端兜底 | ⚠️ memos 有 `filter`/`content.contains`，无全文索引 | 本地过滤（现状）；后续可加 Room FTS |
| AI 洞察（单条） | 自有 LLM 网关 | ❌ memos 无 AI | **客户端直连 LLM**（已有 `MemoAiService`），key 存本地 |
| AI 洞察（全量聚合 / 报告历史） | 服务端异步任务 + 表 | ❌ 无 | 需要自建：本地生成 + 本地持久化（Room 表），或 memos 侧写插件 |
| 认知地图 | 服务端算 embedding + 聚类 | ❌ 无 | 本地 `[[memo]]` 关系图（现状）或本地算 embedding |
| 随机漫步 | 服务端关联推荐 | ❌ 无 | 现有环形布局；可改本地相似度 |
| 历史版本（30 天） | 服务端版本表 | ❌ memos 无版本接口 | **做不了**，只能本地存最近 N 版快照 |
| 批注 | 服务端 | ❌ | 不做 |
| 浮窗 / 磁贴 / 快捷方式 / widget | 纯客户端 | ✅ 与后端无关 | **可做，且是最高性价比** |
| 多端定时提醒 / 回顾推送 | 自有推送 + 定时任务 | ⚠️ 需要自建（或走 WorkManager 本地通知） | 本地 WorkManager 足够（单机自用场景） |
| 分享卡片 | 客户端绘制 | ✅ | 已有（`818640b`） |

**一句话：memos 只提供了 flomo 的"存储层"。flomo 的"计算层"（洞察、地图、漫步、Agent）我们必须自己在客户端补齐，因为它原本跑在 flomo 的服务端。**

---

## 七、给 MoeMemos 的落地顺序（按"信息密度 / 工作量"排）

**P0（数据安全，已完成）**
- 同步安全阀：远端空 / remoteId 全不匹配时中止，不再清空本地
- 「从服务器重建」救援入口 + 空态说真话

**P1（记录摩擦，工作量小、收益直接）**
1. 应用快捷方式（`shortcuts.xml`：文字 / 语音 / 图片）——纯 XML，半天
2. 下拉磁贴 `TileService` —— 一个类
3. 桌面小部件从"显示列表"改成"日/周视图回顾 + 一键记"（对应 flomo 的 Day/Week widget）
4. 浮窗悬浮球（`SYSTEM_ALERT_WINDOW` + 前台服务）——需要权限引导，1~2 天

**P2（回顾与洞察，架构级）**
5. 洞察结果**持久化**（Room 表：`insight(id, memoId, type, content, createdAt)`），做出"洞察历史"页 —— 这是把 AI 从"一次性弹窗"变成"资产"的关键一步
6. 洞察改为**流式**（okhttp-sse / 或 SSE 解析），首字延迟从秒级降到百毫秒
7. 回顾规则化（flomo「最多 3 条回顾规则」→ 本站做成"回顾设置"：时间范围、条数、提醒时间）

**P3（AI 深化，需要设计）**
8. 全量笔记的"周报 / 主题聚合"：本地先做候选召回（标签 + 时间 + 关键词），再交给 LLM 汇总，结果落库
9. 随机漫步从环形布局改为"基于标签共现 + 时间邻近"的加权采样

**明确不做**：历史版本、批注、认知地图的服务端生成、Agent 定时任务（单机自用收益低）。

---

## 八、附：flomo 值得偷的三个"非 UI"细节

1. **空态要说真话**：flomo 的空态永远区分「还没写」和「没加载出来」，且带下一步动作。我们本轮照这个改了首页空态。
2. **异步长任务要有"生成中 / 已完成 / 已删除"三态**（认知地图、洞察报告都是）。现在我们的 AI 页只有 loading + 结果，没有失败/历史态。
3. **记录入口不进主页**：flomo 有一半的入口在 App 外面。这是留存的结构性差异，不是视觉差异。
