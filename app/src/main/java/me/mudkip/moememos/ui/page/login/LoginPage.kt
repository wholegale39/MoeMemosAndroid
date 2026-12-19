package me.mudkip.moememos.ui.page.login

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import com.skydoves.sandwich.suspendOnSuccess
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.ext.popBackStackIfLifecycleIsResumed
import me.mudkip.moememos.ext.string
import me.mudkip.moememos.ext.suspendOnErrorMessage
import me.mudkip.moememos.ui.page.common.RouteName
import me.mudkip.moememos.viewmodel.LocalUserState
import me.mudkip.moememos.viewmodel.LoginCompatibility

// flomo 5.7.1 登录页真机实测（魅族 21，1080×2340 @440dpi）：
// 底色 #F9F9F9；标题 #323232 + #30CF79；副标题/提示/协议 #9D9D9D；
// 输入框 #EFEFEF 圆角 12dp、高 48dp、间距 20dp；登录按钮 #30CF79 白字 48dp 圆角 12dp。
private val LoginBg = Color(0xFFF9F9F9)
private val LoginInk = Color(0xFF323232)
private val LoginHint = Color(0xFF9D9D9D)
private val LoginField = Color(0xFFEFEFEF)
private val LoginGreen = Color(0xFF30CF79)

private enum class LoginDialog { None, Terms, Privacy, TokenHelp }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginPage(
    navController: NavHostController
) {
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val userStateViewModel = LocalUserState.current
    val snackbarState = remember { SnackbarHostState() }
    val uriHandler = LocalUriHandler.current

    var accountLabel by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }

    var host by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(DefaultMemosHost))
    }

    // 自用场景服务器只有一个：地址平时是只读的一行字，点右侧「修改」或双击才能改，
    // 免得每次登录都要手打一遍域名、也免得误触改掉。
    var hostEditable by rememberSaveable { mutableStateOf(false) }

    var accessToken by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }

    var agreed by rememberSaveable { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(LoginDialog.None) }

    fun normalizedHost(): String {
        val trimmed = host.text.trim()
        return if (trimmed.contains("//")) trimmed else "https://$trimmed"
    }

    fun login() = coroutineScope.launch {
        if (!agreed) {
            snackbarState.showSnackbar(R.string.login_please_agree.string)
            return@launch
        }
        if (host.text.isBlank() || accessToken.text.isBlank()) {
            snackbarState.showSnackbar(R.string.fill_login_form.string)
            return@launch
        }

        val sanitizedHost = normalizedHost()
        host = TextFieldValue(sanitizedHost)

        when (val compatibility = userStateViewModel.checkLoginCompatibility(sanitizedHost)) {
            LoginCompatibility.Supported -> Unit
            is LoginCompatibility.Unsupported -> {
                snackbarState.showSnackbar(compatibility.message)
                return@launch
            }
        }

        val resp = userStateViewModel.loginMemosWithAccessToken(
            host = sanitizedHost,
            accessToken = accessToken.text.trim(),
            accountLabel = accountLabel.text,
        )
        resp.suspendOnSuccess {
            navController.navigate(RouteName.MEMOS) {
                popUpTo(navController.graph.id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        }
        .suspendOnErrorMessage {
            snackbarState.showSnackbar(it)
        }
    }

    Scaffold(
        containerColor = LoginBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            // 顶栏：只放 flomo 左上角那枚 ×（添加账号、有返回栈时才出现）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(44.dp)
                    .padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (userStateViewModel.currentUser != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                navController.popBackStackIfLifecycleIsResumed(lifecycleOwner)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.flomo_ic_login_close),
                            contentDescription = R.string.close.string,
                            modifier = Modifier.size(22.dp),
                            tint = LoginInk
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                // 标题：嗨, + 绿色 好久不见
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = LoginInk)) { append(R.string.login_hi.string) }
                        withStyle(SpanStyle(color = LoginGreen)) { append(R.string.login_long_time_no_see.string) }
                    },
                    fontSize = 32.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(18.dp))

                // 副标题两行灰字
                Text(
                    text = R.string.login_subtitle.string,
                    fontSize = 16.sp,
                    lineHeight = 27.5.sp,
                    color = LoginHint,
                )

                Spacer(modifier = Modifier.height(35.dp))

                // 1) 账户名称（可选）
                LoginField(
                    value = accountLabel,
                    onValueChange = { accountLabel = it },
                    hint = R.string.account_name.string,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        autoCorrectEnabled = true,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )

                Spacer(modifier = Modifier.height(20.dp))

                // 2) 服务器地址：平时只读，点「修改」或双击才可改
                LoginField(
                    value = host,
                    onValueChange = { host = it },
                    hint = R.string.host.string,
                    enabled = hostEditable,
                    interactionModifier = if (hostEditable) Modifier else Modifier.combinedClickable(
                        onClick = {},
                        onDoubleClick = { hostEditable = true },
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    trailing = {
                        Text(
                            text = (if (hostEditable) R.string.host_done else R.string.login_host_edit).string,
                            fontSize = 13.sp,
                            color = if (hostEditable) LoginGreen else LoginHint,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { hostEditable = !hostEditable }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))

                // 3) Access Token
                LoginField(
                    value = accessToken,
                    onValueChange = { accessToken = it },
                    hint = R.string.access_token.string,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(onGo = { login() })
                )

                Spacer(modifier = Modifier.height(20.dp))

                // 登录按钮：#30CF79 白字，48dp 高，圆角 12dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LoginGreen)
                        .clickable { login() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = R.string.login_button.string,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 协议行：绿色圆框 + 灰字，协议名带下划线
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, LoginGreen, CircleShape)
                            .background(if (agreed) LoginGreen else Color.Transparent)
                            .clickable { agreed = !agreed },
                        contentAlignment = Alignment.Center
                    ) {
                        if (agreed) {
                            Icon(
                                painter = painterResource(R.drawable.flomo_ic_login_check),
                                contentDescription = null,
                                modifier = Modifier.size(11.dp),
                                tint = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = R.string.login_agreement_prefix.string, fontSize = 16.sp, color = LoginHint)
                        LoginLinkText(R.string.login_terms_title.string) { dialog = LoginDialog.Terms }
                        Text(text = R.string.login_agreement_and.string, fontSize = 16.sp, color = LoginHint)
                        LoginLinkText(R.string.privacy_policy.string) { dialog = LoginDialog.Privacy }
                    }
                }

                Spacer(modifier = Modifier.height(17.dp))

                // 绿色文字链接：如何获取 Token ｜ Memos 官网
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = R.string.login_how_to_get_token.string,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LoginGreen,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { dialog = LoginDialog.TokenHelp }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "|",
                        fontSize = 14.sp,
                        color = LoginHint,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    Text(
                        text = R.string.login_memos_website.string,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LoginGreen,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { uriHandler.openUri(MemosWebsite) }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    when (dialog) {
        LoginDialog.None -> Unit
        LoginDialog.Terms -> LoginInfoDialog(
            title = R.string.login_terms_title.string,
            body = R.string.login_terms_body.string,
            onDismiss = { dialog = LoginDialog.None }
        )
        LoginDialog.Privacy -> LoginInfoDialog(
            title = R.string.privacy_policy.string,
            body = R.string.login_privacy_body.string,
            onDismiss = { dialog = LoginDialog.None }
        )
        LoginDialog.TokenHelp -> LoginInfoDialog(
            title = R.string.login_how_to_get_token.string,
            body = R.string.login_token_help_body.string,
            onDismiss = { dialog = LoginDialog.None }
        )
    }
}

/** 协议里带下划线的灰色链接文字。 */
@Composable
private fun LoginLinkText(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 16.sp,
        color = LoginHint,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 1.dp, vertical = 2.dp)
    )
}

/** flomo 风格的圆角灰底输入框：48dp 高、圆角 12dp、#EFEFEF 底、灰字占位。 */
@Composable
private fun LoginField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = !enabled,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    interactionModifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LoginField)
            .then(interactionModifier),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 13.dp, end = if (trailing != null) 58.dp else 13.dp),
            enabled = enabled,
            readOnly = readOnly,
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, color = LoginInk),
            cursorBrush = SolidColor(LoginGreen),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) {
                        Text(text = hint, fontSize = 16.sp, color = LoginHint)
                    }
                    innerTextField()
                }
            }
        )
        if (trailing != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
            ) {
                trailing()
            }
        }
    }
}

@Composable
private fun LoginInfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(text = title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = LoginInk)
        },
        text = {
            Text(text = body, fontSize = 14.sp, lineHeight = 22.sp, color = Color(0xFF555555))
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = R.string.login_got_it.string,
                    color = LoginGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

/**
 * 自用部署的 memos 地址。写死一个默认值，登录页平时只显示它；
 * 点「修改」或双击地址栏才能改（换服务器/换端口时用）。
 */
private const val DefaultMemosHost = "https://memos.aijargon.xyz"

private const val MemosWebsite = "https://usememos.com"
