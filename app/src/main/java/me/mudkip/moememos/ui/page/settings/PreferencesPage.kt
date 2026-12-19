package me.mudkip.moememos.ui.page.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.MemoEditGesture
import me.mudkip.moememos.data.model.Settings
import me.mudkip.moememos.data.model.UserSettings
import me.mudkip.moememos.ext.memoSourceLabelRes
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.settingsDataStore
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.notification.DailyReviewNotifier
import me.mudkip.moememos.notification.DailyReviewReminderScheduler

// flomo 5.7.1 偏好设置页（PreferenceSettingActivity，魅族 21 实测）：
// 同一套白卡 / 底色 #F9F9F9 / 行高 48dp；但行里**没有前置图标**，文字直接从 16dp 起；
// 右侧取值是 15sp #949494（比总设置页的 12sp 版本号大一档）；开关轨道开 #30CF79、关 #EBEBEB。
private val PrefFontStandard = 1f
private val PrefFontLarge = 1.15f
private val PrefFontXLarge = 1.3f

private enum class FontSizeOption(val scale: Float, val labelRes: Int) {
    Standard(PrefFontStandard, R.string.pref_font_standard),
    Large(PrefFontLarge, R.string.pref_font_large),
    XLarge(PrefFontXLarge, R.string.pref_font_xlarge),
}

private enum class LineHeightOption(val scale: Float, val labelRes: Int) {
    Compact(0.88f, R.string.pref_line_compact),
    Classic(1f, R.string.pref_line_classic),
    Loose(1.16f, R.string.pref_line_loose),
}

@Composable
fun PreferencesPage(
    navController: NavHostController
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val settings by context.settingsDataStore.data.collectAsState(initial = Settings())

    val currentUserSettings = settings.usersList
        .firstOrNull { it.accountKey == settings.currentUser }
        ?.settings
    val currentEditGesture = currentUserSettings?.editGesture ?: MemoEditGesture.NONE
    val dailyReviewEnabled = currentUserSettings?.dailyReviewReminderEnabled ?: false
    val dailyReviewHour = currentUserSettings?.dailyReviewReminderHour ?: 21
    val dailyReviewMinute = currentUserSettings?.dailyReviewReminderMinute ?: 0

    var showEditGestureDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showLineHeightDialog by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showDailyReviewTimeDialog by remember { mutableStateOf(false) }

    fun updateCurrentUserSettings(transform: (UserSettings) -> UserSettings) {
        scope.launch(Dispatchers.IO) {
            context.settingsDataStore.updateData { existingSettings ->
                val userIndex = existingSettings.usersList.indexOfFirst { user ->
                    user.accountKey == existingSettings.currentUser
                }
                if (userIndex == -1) {
                    return@updateData existingSettings
                }
                val users = existingSettings.usersList.toMutableList()
                users[userIndex] = users[userIndex].copy(
                    settings = transform(users[userIndex].settings)
                )
                existingSettings.copy(usersList = users)
            }
        }
    }

    fun updateGlobalSettings(transform: (Settings) -> Settings) {
        scope.launch(Dispatchers.IO) {
            context.settingsDataStore.updateData(transform)
        }
    }

    fun setDailyReviewReminderEnabled(enabled: Boolean) {
        updateCurrentUserSettings { it.copy(dailyReviewReminderEnabled = enabled) }
        if (enabled) {
            DailyReviewNotifier.createChannel(context)
            DailyReviewReminderScheduler.scheduleNext(context, dailyReviewHour, dailyReviewMinute)
        } else {
            DailyReviewReminderScheduler.cancel(context)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            setDailyReviewReminderEnabled(true)
        }
    }

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = SettingGreen,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = Color(0xFFEBEBEB),
        uncheckedBorderColor = Color.Transparent,
    )

    val currentFontOption = FontSizeOption.entries.minByOrNull {
        kotlin.math.abs(it.scale - settings.memoFontScale)
    } ?: FontSizeOption.Standard
    val currentLineHeightOption = LineHeightOption.entries.minByOrNull {
        kotlin.math.abs(it.scale - settings.memoLineHeightScale)
    } ?: LineHeightOption.Classic

    Scaffold(
        containerColor = SettingBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PreferencesTopBar(onBack = {
                navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
            })
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 卡片 1：字体大小 / 编辑手势 / 每日回顾提醒（+提醒时间）
            item {
                SettingCard {
                    SettingRow(
                        title = R.string.pref_font_size.string,
                        trailingText = currentFontOption.labelRes.string,
                        trailingTextSize = 15.sp,
                        onClick = { showFontSizeDialog = true }
                    )
                    SettingRow(
                        title = R.string.pref_line_height.string,
                        trailingText = currentLineHeightOption.labelRes.string,
                        trailingTextSize = 15.sp,
                        onClick = { showLineHeightDialog = true }
                    )
                    SettingRow(
                        title = R.string.edit_gesture.string,
                        trailingText = currentEditGesture.titleResource.string,
                        trailingTextSize = 15.sp,
                        onClick = { showEditGestureDialog = true }
                    )
                    SettingRow(
                        title = R.string.daily_review_reminder.string,
                        trailingContent = {
                            Switch(
                                checked = dailyReviewEnabled,
                                onCheckedChange = null,
                                colors = switchColors
                            )
                        },
                        showChevron = false,
                        onClick = {
                            if (dailyReviewEnabled) {
                                setDailyReviewReminderEnabled(false)
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    setDailyReviewReminderEnabled(true)
                                }
                            }
                        }
                    )
                    if (dailyReviewEnabled) {
                        SettingRow(
                            title = R.string.daily_review_reminder_time.string,
                            trailingText = String.format(
                                java.util.Locale.getDefault(),
                                "%02d:%02d",
                                dailyReviewHour,
                                dailyReviewMinute
                            ),
                            trailingTextSize = 15.sp,
                            onClick = { showDailyReviewTimeDialog = true }
                        )
                    }
                }
            }

            // 卡片 2：首页相关显示开关
            item {
                SettingCard {
                    SettingRow(
                        title = R.string.pref_home_input_bar.string,
                        trailingContent = {
                            Switch(
                                checked = settings.homeShowInputBar,
                                onCheckedChange = null,
                                colors = switchColors
                            )
                        },
                        showChevron = false,
                        onClick = {
                            updateGlobalSettings { it.copy(homeShowInputBar = !it.homeShowInputBar) }
                        }
                    )
                    SettingRow(
                        title = R.string.pref_home_shortcuts.string,
                        trailingContent = {
                            Switch(
                                checked = settings.homeShowShortcuts,
                                onCheckedChange = null,
                                colors = switchColors
                            )
                        },
                        showChevron = false,
                        onClick = {
                            updateGlobalSettings { it.copy(homeShowShortcuts = !it.homeShowShortcuts) }
                        }
                    )
                    SettingRow(
                        title = R.string.pref_home_insight_entry.string,
                        trailingContent = {
                            Switch(
                                checked = settings.homeShowInsightEntry,
                                onCheckedChange = null,
                                colors = switchColors
                            )
                        },
                        showChevron = false,
                        onClick = {
                            updateGlobalSettings { it.copy(homeShowInsightEntry = !it.homeShowInsightEntry) }
                        }
                    )
                }
            }

            // 卡片 3：显示笔记来源（不显示 / 显示）
            item {
                SettingCard {
                    SettingRow(
                        title = R.string.pref_show_source.string,
                        trailingText = (if (settings.showMemoSource) R.string.pref_source_on else R.string.pref_source_off).string,
                        trailingTextSize = 15.sp,
                        onClick = { showSourceDialog = true }
                    )
                }
            }
        }
    }

    if (showEditGestureDialog) {
        AlertDialog(
            onDismissRequest = { showEditGestureDialog = false },
            containerColor = Color.White,
            title = { Text(R.string.edit_gesture.string) },
            text = {
                LazyColumn {
                    items(MemoEditGesture.entries.size) { index ->
                        val gesture = MemoEditGesture.entries[index]
                        TextButton(
                            onClick = {
                                showEditGestureDialog = false
                                updateCurrentUserSettings { it.copy(editGesture = gesture) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = gesture.titleResource.string,
                                color = if (gesture == currentEditGesture) SettingGreen else SettingInk,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEditGestureDialog = false }) {
                    Text(R.string.close.string)
                }
            }
        )
    }

    if (showFontSizeDialog) {
        AlertDialog(
            onDismissRequest = { showFontSizeDialog = false },
            containerColor = Color.White,
            title = { Text(R.string.pref_font_size.string) },
            text = {
                LazyColumn {
                    FontSizeOption.entries.forEach { option ->
                        item {
                            TextButton(
                                onClick = {
                                    showFontSizeDialog = false
                                    updateGlobalSettings { it.copy(memoFontScale = option.scale) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = option.labelRes.string,
                                    color = if (option == currentFontOption) SettingGreen else SettingInk,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontSizeDialog = false }) {
                    Text(R.string.close.string)
                }
            }
        )
    }

    if (showDailyReviewTimeDialog) {
        AlertDialog(
            onDismissRequest = { showDailyReviewTimeDialog = false },
            containerColor = Color.White,
            title = { Text(R.string.daily_review_reminder_time.string) },
            text = {
                LazyColumn {
                    listOf(8 to 0, 12 to 0, 18 to 0, 20 to 0, 21 to 0, 22 to 0, 23 to 0).forEach { (hour, minute) ->
                        item {
                            TextButton(
                                onClick = {
                                    updateCurrentUserSettings {
                                        it.copy(
                                            dailyReviewReminderHour = hour,
                                            dailyReviewReminderMinute = minute
                                        )
                                    }
                                    DailyReviewReminderScheduler.scheduleNext(context, hour, minute)
                                    showDailyReviewTimeDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = String.format(java.util.Locale.getDefault(), "%02d:%02d", hour, minute),
                                    color = if (hour == dailyReviewHour && minute == dailyReviewMinute) SettingGreen else SettingInk,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDailyReviewTimeDialog = false }) {
                    Text(R.string.cancel.string)
                }
            }
        )
    }

    if (showLineHeightDialog) {
        AlertDialog(
            onDismissRequest = { showLineHeightDialog = false },
            containerColor = Color.White,
            title = { Text(R.string.pref_line_height.string) },
            text = {
                LazyColumn {
                    LineHeightOption.entries.forEach { option ->
                        item {
                            TextButton(
                                onClick = {
                                    showLineHeightDialog = false
                                    updateGlobalSettings { it.copy(memoLineHeightScale = option.scale) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = option.labelRes.string,
                                    color = if (option == currentLineHeightOption) SettingGreen else SettingInk,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLineHeightDialog = false }) { Text(R.string.close.string) }
            }
        )
    }

    if (showSourceDialog) {
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            containerColor = Color.White,
            title = { Text(R.string.pref_show_source.string) },
            text = {
                Column {
                    listOf(false to R.string.pref_source_off, true to R.string.pref_source_on).forEach { (value, label) ->
                        TextButton(
                            onClick = {
                                showSourceDialog = false
                                updateGlobalSettings { it.copy(showMemoSource = value) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = label.string,
                                color = if (settings.showMemoSource == value) SettingGreen else SettingInk,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourceDialog = false }) { Text(R.string.close.string) }
            }
        )
    }

}

/** flomo 偏好设置顶栏：左上角返回箭头「‹」+ 标题，与总设置页同高 44dp、同底色。 */
@Composable
private fun PreferencesTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SettingBg)
            .statusBarsPadding()
            .height(44.dp)
            .padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            // flomo 偏好设置的返回是细线「‹」（墨迹 18×31px）；lucide 那个只有 strokeWidth 没 strokeColor，
            // 填色会变成实心三角，所以用 flomo 的标题返回箭头
            Icon(
                painter = painterResource(R.drawable.flomo_ic_common_title_back),
                contentDescription = R.string.back.string,
                modifier = Modifier.size(16.dp),
                tint = SettingInk
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = R.string.preferences.string,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SettingInk
        )
    }
}

private val MemoEditGesture.titleResource: Int
    get() = when (this) {
        MemoEditGesture.NONE -> R.string.edit_gesture_none
        MemoEditGesture.SINGLE -> R.string.edit_gesture_single
        MemoEditGesture.DOUBLE -> R.string.edit_gesture_double
        MemoEditGesture.LONG -> R.string.edit_gesture_long
    }
