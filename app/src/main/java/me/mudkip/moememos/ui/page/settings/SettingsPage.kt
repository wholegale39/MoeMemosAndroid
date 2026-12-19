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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.data.model.MemoEditGesture
import me.mudkip.moememos.data.model.Settings
import me.mudkip.moememos.data.model.UserSettings
import me.mudkip.moememos.data.model.displayTitle
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.settingsDataStore
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.notification.DailyReviewNotifier
import me.mudkip.moememos.notification.DailyReviewReminderScheduler
import me.mudkip.moememos.ui.component.MemosIcon
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.ui.security.AppLockAuthenticator
import me.mudkip.moememos.ui.security.AppLockSession
import me.mudkip.moememos.viewmodel.LocalUserState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(
    navController: NavHostController
) {
    val userStateViewModel = LocalUserState.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val accounts by userStateViewModel.accounts.collectAsState()
    val currentAccount by userStateViewModel.currentAccount.collectAsState()
    val settings by context.settingsDataStore.data.collectAsState(initial = Settings())
    val appLockSupported = remember(context, AppLockSession.foregroundGeneration) {
        AppLockAuthenticator.canAuthenticate(context)
    }
    var showEditGestureDialog by remember { mutableStateOf(false) }
    var showAiSettingsDialog by remember { mutableStateOf(false) }
    var showDailyReviewTimeDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    // 版本号照 flomo 设置页最后一行那样写在「检查更新」右侧
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }

    fun setAppLockEnabled(enabled: Boolean) {
        if (enabled && !appLockSupported) {
            return
        }
        if (enabled) {
            AppLockSession.lock()
        }
        scope.launch(Dispatchers.IO) {
            context.settingsDataStore.updateData { existingSettings ->
                existingSettings.copy(appLockEnabled = enabled)
            }
        }
    }

    val currentEditGesture = settings.usersList
        .firstOrNull { it.accountKey == settings.currentUser }
        ?.settings
        ?.editGesture
        ?: MemoEditGesture.NONE

    val currentUserSettings = settings.usersList
        .firstOrNull { it.accountKey == settings.currentUser }
        ?.settings
    val dailyReviewEnabled = currentUserSettings?.dailyReviewReminderEnabled ?: false
    val dailyReviewHour = currentUserSettings?.dailyReviewReminderHour ?: 21
    val dailyReviewMinute = currentUserSettings?.dailyReviewReminderMinute ?: 0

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
        uncheckedTrackColor = Color(0xFFE3E3E3),
        uncheckedBorderColor = Color.Transparent,
    )

    Scaffold(
        containerColor = SettingBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SettingsTopBar(onClose = {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1) 账号资料卡：名字 + 服务器地址 + 右侧绿色胶囊
            item {
                SettingCard {
                    val name = when (val account = currentAccount) {
                        is Account.MemosV0 -> account.info.displayTitle()
                        is Account.MemosV1 -> account.info.displayTitle()
                        is Account.Local -> R.string.local_account.string
                        null -> R.string.moe_memos.string
                    }
                    val subtitle = when (val account = currentAccount) {
                        is Account.MemosV0 -> account.info.host
                        is Account.MemosV1 -> account.info.host
                        is Account.Local -> R.string.setting_local_only.string
                        null -> ""
                    }
                    val pillText = if (currentAccount == null) {
                        R.string.setting_add_account.string
                    } else {
                        R.string.setting_manage_account.string
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(70.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = SettingInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = SettingHint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(SettingGreen)
                                .clickable {
                                    val account = currentAccount
                                    if (account == null) {
                                        navController.navigate(RouteName.ADD_ACCOUNT)
                                    } else {
                                        navController.navigate("${RouteName.ACCOUNT}?accountKey=${account.accountKey()}")
                                    }
                                }
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = pillText,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 2) 四宫格快捷入口：图标 24dp + 14sp 标签，四列等宽
            item {
                SettingCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingShortcut(
                            iconRes = R.drawable.flomo_ic_setting_stat,
                            label = R.string.setting_shortcut_stats.string,
                            onClick = { navController.navigate(RouteName.STATS) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingShortcut(
                            iconRes = R.drawable.flomo_icon_cognitive_map,
                            label = R.string.drawer_cognitive_map.string,
                            onClick = { navController.navigate(RouteName.MEMO_GRAPH) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingShortcut(
                            iconRes = R.drawable.flomo_ic_setting_widgets,
                            label = R.string.setting_shortcut_widgets.string,
                            onClick = { navController.navigate(RouteName.WIDGET_GALLERY) },
                            modifier = Modifier.weight(1f)
                        )
                        SettingShortcut(
                            iconRes = R.drawable.flomo_ic_lucide_trash_2,
                            label = R.string.trash.string,
                            onClick = { navController.navigate(RouteName.TRASH) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3) 账号：每个账号一行，当前账号带绿色对勾；最后一行添加账号
            item {
                SettingCard {
                    accounts.forEach { account ->
                        val isCurrent = currentAccount?.accountKey() == account.accountKey()
                        SettingRow(
                            title = when (account) {
                                is Account.MemosV0 -> account.info.displayTitle()
                                is Account.MemosV1 -> account.info.displayTitle()
                                is Account.Local -> R.string.local_account.string
                            },
                            subtitle = when (account) {
                                is Account.MemosV0 -> account.info.host
                                is Account.MemosV1 -> account.info.host
                                is Account.Local -> null
                            },
                            icon = if (account is Account.Local) Icons.Filled.Home else null,
                            iconRes = if (account is Account.Local) null else R.drawable.flomo_ic_setting_account,
                            trailingContent = if (isCurrent) {
                                {
                                    Icon(
                                        painter = painterResource(R.drawable.flomo_ic_login_check),
                                        contentDescription = R.string.selected.string,
                                        modifier = Modifier.size(14.dp),
                                        tint = SettingGreen
                                    )
                                }
                            } else {
                                null
                            },
                            showChevron = !isCurrent,
                            onClick = {
                                navController.navigate("${RouteName.ACCOUNT}?accountKey=${account.accountKey()}")
                            }
                        )
                    }
                    SettingRow(
                        title = R.string.setting_add_account.string,
                        iconRes = R.drawable.flomo_ic_setting_account,
                        onClick = { navController.navigate(RouteName.ADD_ACCOUNT) }
                    )
                }
            }

            // 4) 偏好设置：编辑手势 / 每日回顾提醒（+提醒时间）/ AI 设置 / 应用锁
            item {
                SettingCard {
                    SettingRow(
                        title = R.string.edit_gesture.string,
                        iconRes = R.drawable.flomo_ic_setting_setting,
                        trailingText = currentEditGesture.titleResource.string,
                        onClick = { showEditGestureDialog = true }
                    )
                    SettingRow(
                        title = R.string.daily_review_reminder.string,
                        subtitle = R.string.daily_review_reminder_summary.string,
                        iconRes = R.drawable.flomo_icon_review,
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
                            iconRes = R.drawable.flomo_ic_clock_16,
                            trailingText = String.format(
                                java.util.Locale.getDefault(),
                                "%02d:%02d",
                                dailyReviewHour,
                                dailyReviewMinute
                            ),
                            onClick = { showDailyReviewTimeDialog = true }
                        )
                    }
                    SettingRow(
                        title = R.string.ai_settings.string,
                        iconRes = R.drawable.flomo_ic_setting_ai,
                        onClick = { showAiSettingsDialog = true }
                    )
                    val appLockToggleEnabled = appLockSupported || settings.appLockEnabled
                    SettingRow(
                        title = R.string.app_lock.string,
                        subtitle = if (appLockSupported) {
                            R.string.app_lock_summary.string
                        } else {
                            R.string.app_lock_unavailable_short.string
                        },
                        icon = Icons.Filled.Lock,
                        trailingContent = {
                            Switch(
                                checked = settings.appLockEnabled,
                                onCheckedChange = null,
                                enabled = appLockToggleEnabled,
                                colors = switchColors
                            )
                        },
                        showChevron = false,
                        enabled = appLockToggleEnabled,
                        onClick = { setAppLockEnabled(!settings.appLockEnabled) }
                    )
                }
            }

            // 5) 更多功能：按月归档 / 归档 / 资源 / 发现
            item {
                SettingCard {
                    SettingRow(
                        title = R.string.archive_browse.string,
                        icon = Icons.Filled.CalendarMonth,
                        onClick = { navController.navigate(RouteName.ARCHIVE_BROWSE) }
                    )
                    SettingRow(
                        title = R.string.archived.string,
                        icon = Icons.Filled.Archive,
                        onClick = { navController.navigate(RouteName.ARCHIVED) }
                    )
                    SettingRow(
                        title = R.string.resources.string,
                        icon = Icons.Filled.Folder,
                        onClick = { navController.navigate(RouteName.RESOURCE) }
                    )
                    if (currentAccount !is Account.Local) {
                        SettingRow(
                            title = R.string.explore.string,
                            icon = Icons.Filled.Explore,
                            onClick = { navController.navigate(RouteName.EXPLORE) }
                        )
                    }
                }
            }

            // 6) 网页版 / 帮助与反馈 / 官网 / 隐私政策 / 致谢 / 检查更新（右侧显示版本号）
            item {
                SettingCard {
                    val hostUrl = when (val account = currentAccount) {
                        is Account.MemosV0 -> account.info.host
                        is Account.MemosV1 -> account.info.host
                        else -> null
                    }
                    if (!hostUrl.isNullOrBlank()) {
                        SettingRow(
                            title = R.string.setting_web.string,
                            iconRes = R.drawable.flomo_ic_setting_web,
                            onClick = { uriHandler.openUri(hostUrl) }
                        )
                    }
                    SettingRow(
                        title = R.string.setting_help_feedback.string,
                        iconRes = R.drawable.flomo_ic_setting_feedback,
                        onClick = {
                            uriHandler.openUri("https://github.com/mudkipme/MoeMemosAndroid/issues")
                        }
                    )
                    SettingRow(
                        title = R.string.website.string,
                        iconRes = R.drawable.flomo_ic_setting_guide,
                        onClick = { uriHandler.openUri("https://memos.moe") }
                    )
                    SettingRow(
                        title = R.string.privacy_policy.string,
                        iconRes = R.drawable.flomo_ic_setting_lock,
                        onClick = { uriHandler.openUri("https://memos.moe/privacy") }
                    )
                    SettingRow(
                        title = R.string.acknowledgements.string,
                        icon = Icons.Outlined.Source,
                        onClick = { uriHandler.openUri("https://memos.moe/android-acknowledgements") }
                    )
                    SettingRow(
                        title = R.string.setting_check_update.string,
                        iconRes = R.drawable.flomo_ic_setting_check_update,
                        trailingText = if (versionName.isNotBlank()) "v$versionName" else null,
                        showChevron = false,
                        enabled = false
                    )
                }
            }

            // 7) 退出登录（珊瑚红 #E47571）
            if (currentAccount != null) {
                item {
                    SettingCard {
                        SettingRow(
                            title = R.string.sign_out.string,
                            iconRes = R.drawable.flomo_ic_setting_logout,
                            titleColor = SettingRed,
                            iconTint = SettingRed,
                            showChevron = false,
                            onClick = { showSignOutDialog = true }
                        )
                    }
                }
            }

            // 页脚：flomo 同款三行居中灰字
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = R.string.setting_footer_1.string,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SettingSub
                    )
                    Text(
                        text = R.string.setting_footer_2.string,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SettingSub
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = R.string.setting_footer_3.string,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SettingSub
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
                                scope.launch(Dispatchers.IO) {
                                    context.settingsDataStore.updateData { existingSettings ->
                                        val userIndex = existingSettings.usersList.indexOfFirst { user ->
                                            user.accountKey == existingSettings.currentUser
                                        }
                                        if (userIndex == -1) {
                                            return@updateData existingSettings
                                        }
                                        val users = existingSettings.usersList.toMutableList()
                                        val user = users[userIndex]
                                        users[userIndex] = user.copy(
                                            settings = user.settings.copy(editGesture = gesture)
                                        )
                                        existingSettings.copy(usersList = users)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = gesture.titleResource.string,
                                color = if (gesture == currentEditGesture) {
                                    SettingGreen
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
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

    if (showAiSettingsDialog) {
        AiSettingsDialog(
            onDismiss = { showAiSettingsDialog = false },
        )
    }

    if (showDailyReviewTimeDialog) {
        DailyReviewTimeDialog(
            initialHour = dailyReviewHour,
            initialMinute = dailyReviewMinute,
            onDismiss = { showDailyReviewTimeDialog = false },
            onConfirm = { hour, minute ->
                updateCurrentUserSettings {
                    it.copy(
                        dailyReviewReminderHour = hour,
                        dailyReviewReminderMinute = minute
                    )
                }
                DailyReviewReminderScheduler.scheduleNext(context, hour, minute)
                showDailyReviewTimeDialog = false
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = R.string.sign_out.string,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = SettingInk
                )
            },
            text = {
                Text(
                    text = R.string.setting_sign_out_message.string,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = Color(0xFF555555)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutDialog = false
                    val key = currentAccount?.accountKey() ?: return@TextButton
                    scope.launch {
                        userStateViewModel.logout(key)
                        if (userStateViewModel.currentAccount.first() == null) {
                            navController.navigate(RouteName.ADD_ACCOUNT) {
                                popUpTo(navController.graph.id) {
                                    inclusive = true
                                }
                                launchSingleTop = true
                            }
                        } else {
                            navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
                        }
                    }
                }) {
                    Text(
                        text = R.string.sign_out.string,
                        color = SettingRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(R.string.cancel.string)
                }
            }
        )
    }
}

/** flomo 设置页顶栏：左上角小 × + 「设置」16sp 粗体，整条高 44dp、底色 #F9F9F9。 */
@Composable
private fun SettingsTopBar(onClose: () -> Unit) {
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
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.flomo_ic_login_close),
                contentDescription = R.string.close.string,
                modifier = Modifier.size(18.dp),
                tint = SettingInk
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = R.string.settings.string,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SettingInk
        )
    }
}

@Composable
private fun DailyReviewTimeDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val presets = listOf(
        8 to 0,
        12 to 0,
        18 to 0,
        20 to 0,
        21 to 0,
        22 to 0,
        23 to 0
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(R.string.daily_review_reminder_time.string) },
        text = {
            LazyColumn {
                presets.forEach { (hour, minute) ->
                    item {
                        TextButton(
                            onClick = { onConfirm(hour, minute) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = String.format(java.util.Locale.getDefault(), "%02d:%02d", hour, minute),
                                color = if (hour == initialHour && minute == initialMinute) {
                                    SettingGreen
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(R.string.cancel.string) }
        }
    )
}

@Composable
private fun AiSettingsDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storage = remember { me.mudkip.moememos.data.service.AiSettingsStorage(context) }
    val current by storage.settings.collectAsState(initial = me.mudkip.moememos.data.service.AiSettings("", "", me.mudkip.moememos.data.service.AiSettingsStorage.DEFAULT_MODEL))
    var endpoint by remember(current) { mutableStateOf(current.endpoint) }
    var apiKey by remember(current) { mutableStateOf(current.apiKey) }
    var model by remember(current) { mutableStateOf(current.model) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(R.string.ai_settings.string) },
        text = {
            Column {
                Text(
                    R.string.ai_settings_summary.string,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text(R.string.ai_settings_api_endpoint.string) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(R.string.ai_settings_api_key.string) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text(R.string.ai_settings_model.string) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    storage.update(endpoint, apiKey, model)
                    onDismiss()
                }
            }) { Text(R.string.confirm.string, color = SettingGreen) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(R.string.cancel.string) }
        }
    )
}

private val MemoEditGesture.titleResource: Int
    get() = when (this) {
        MemoEditGesture.NONE -> R.string.edit_gesture_none
        MemoEditGesture.SINGLE -> R.string.edit_gesture_single
        MemoEditGesture.DOUBLE -> R.string.edit_gesture_double
        MemoEditGesture.LONG -> R.string.edit_gesture_long
    }
