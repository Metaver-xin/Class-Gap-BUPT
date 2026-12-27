package com.classgap.bupt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.AppUiState
import com.classgap.bupt.BuildConfig
import com.classgap.bupt.CloudUiState
import com.classgap.bupt.data.CampusDayData

private enum class ProfileDialog { LOGOUT, CLEAR_ALL }

@Composable
fun ProfileScreen(
    state: AppUiState,
    data: CampusDayData?,
    cloud: CloudUiState,
    notificationPermissionGranted: Boolean,
    onToggleReminder: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleCloudAutoLogin: (Boolean) -> Unit,
    onClearCloudCredentials: () -> Unit,
    onClearCache: () -> Unit,
    onLogout: () -> Unit,
    onClearAll: () -> Unit,
) {
    var dialog by remember { mutableStateOf<ProfileDialog?>(null) }

    val favoriteCount = remember(state.favorites, state.campus.id) {
        state.favorites.count { it.startsWith("${state.campus.id}|") }
    }
    val roomCount = data?.rooms?.size ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(CobaltDeep, Cobalt))),
        ) {
            HeaderRadar(modifier = Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(boxSize = 30.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "我的",
                            color = White,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "账号、隐私与课隙",
                            color = White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        color = Sun,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = White.copy(alpha = 0.13f),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "已登录 · 北邮移动教务",
                                color = White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = maskAccount(state.login.userNo),
                                color = White,
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            )
                        }
                        Surface(
                            color = White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Dot(Sun, 5.dp)
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "已连接",
                                    color = White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "stats") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatCard(
                        modifier = Modifier.weight(1f),
                        value = favoriteCount.toString(),
                        unit = "间",
                        label = "${state.campus.shortName}收藏",
                        icon = Icons.Filled.Favorite,
                        iconTint = Coral,
                        iconBackground = CoralSoft,
                    )
                    StatCard(
                        modifier = Modifier.weight(1f),
                        value = roomCount.toString(),
                        unit = "间",
                        label = "${state.campus.shortName}今日空教室",
                        icon = Icons.Filled.Home,
                        iconTint = Cobalt,
                        iconBackground = CobaltSoft,
                    )
                }
            }

            item(key = "cloud") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = White,
                    border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "教学云与提醒",
                            color = Ink,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(SunSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = null,
                                    tint = SunDeep,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "作业未完成提醒",
                                    color = Ink,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = when {
                                        !cloud.reminderEnabled -> "已关闭；开启后会在有未完成作业时提醒"
                                        cloud.user == null -> "已开启；登录教学云并同步作业后开始提醒"
                                        cloud.pendingCount > 0 -> "已开启 · 当前 ${cloud.pendingCount} 项作业待完成"
                                        else -> "已开启 · 当前没有未完成作业"
                                    },
                                    color = InkSoft,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = cloud.reminderEnabled,
                                onCheckedChange = { enabled ->
                                    onToggleReminder(enabled)
                                    if (enabled && !notificationPermissionGranted) {
                                        onRequestNotificationPermission()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = White,
                                    checkedTrackColor = Cobalt,
                                    uncheckedThumbColor = White,
                                    uncheckedTrackColor = InkMuted.copy(alpha = 0.5f),
                                    uncheckedBorderColor = Color.Transparent,
                                ),
                            )
                        }
                        if (cloud.reminderEnabled && !notificationPermissionGranted) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SunSoft)
                                    .padding(start = 11.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "系统通知权限未开启，提醒目前只在 App 内显示。",
                                    color = SunDeep,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onRequestNotificationPermission,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "开启通知",
                                        color = SunDeep,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        ThinDivider()
                        Row(
                            modifier = Modifier.padding(top = 11.dp, bottom = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "北邮教学云账号",
                                    color = Ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = when {
                                        cloud.user != null -> "${cloud.user.name} · ${maskAccount(cloud.user.account)}"
                                        cloud.autoLoginRunning -> "正在使用已保存账号自动登录…"
                                        cloud.sessionPresent -> "正在读取账号信息…"
                                        cloud.savedCloudAccount != null ->
                                            "未登录；已保存账号 ${maskAccount(cloud.savedCloudAccount)}，进入教学云时自动登录"
                                        else -> "未登录；在底部「教学云」中完成统一身份认证"
                                    },
                                    color = InkSoft,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (cloud.user != null) MintSoft else PaperDeep,
                            ) {
                                Text(
                                    text = if (cloud.user != null) "已登录" else "未登录",
                                    color = if (cloud.user != null) Mint else InkSoft,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                        ThinDivider()
                        Row(
                            modifier = Modifier.padding(top = 11.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(CobaltSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Cobalt,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "教学云自动登录",
                                    color = Ink,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = when {
                                        !cloud.autoLoginEnabled ->
                                            "已关闭；不会保存教学云账号密码，过期后需手动登录"
                                        cloud.autoLoginRunning ->
                                            "已开启 · 正在自动登录…"
                                        cloud.savedCloudAccount != null ->
                                            "已开启 · 已加密保存 ${maskAccount(cloud.savedCloudAccount)}，过期自动续期或重登"
                                        else ->
                                            "已开启；完成一次统一身份认证登录后自动加密保存账号密码"
                                    },
                                    color = InkSoft,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                )
                                if (cloud.autoLoginEnabled && cloud.savedCloudAccount != null) {
                                    Text(
                                        text = "清除已保存的账号密码",
                                        color = CoralDeep,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(CoralSoft)
                                            .clickable(onClick = onClearCloudCredentials)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = cloud.autoLoginEnabled,
                                onCheckedChange = onToggleCloudAutoLogin,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = White,
                                    checkedTrackColor = Cobalt,
                                    uncheckedThumbColor = White,
                                    uncheckedTrackColor = InkMuted.copy(alpha = 0.5f),
                                    uncheckedBorderColor = Color.Transparent,
                                ),
                            )
                        }
                    }
                }
            }

            item(key = "privacy") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = White,
                    border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "数据与隐私",
                            color = Ink,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        InfoRow(
                            icon = Icons.Filled.Info,
                            title = "数据来源",
                            body = "北邮移动教务（空教室、个人课表数据）、网页版教务 jwgl.bupt.edu.cn（教室完整课表、最终成绩）与北邮教学云 ucloud.bupt.edu.cn（课程、作业、课件；个人课表已并入教学云）。",
                        )
                        ThinDivider()
                        InfoRow(
                            icon = Icons.Filled.DateRange,
                            title = "多日空教室与课表",
                            body = "空教室可按日期查看未来一周；教室课程详情来自整栋楼课表并按教学周筛选；教学云数据缓存 10 分钟，可随时下拉刷新。",
                        )
                        ThinDivider()
                        InfoRow(
                            icon = Icons.Filled.Lock,
                            title = "本机加密保存",
                            body = when {
                                cloud.savedCloudAccount != null ->
                                    "教务与教学云账号密码均使用 Android 系统密钥库内的 AES-256-GCM 密钥加密保存，教学云访问令牌与刷新令牌也加密保存；可在上方关闭自动登录或清除。"
                                state.rememberedLogin ->
                                    "教务账号密码已用 Android 系统密钥库内的 AES-256-GCM 密钥加密保存，教学云访问令牌与刷新令牌也加密保存。开启「教学云自动登录」后，完成一次登录会加密保存教学云账号密码。"
                                else ->
                                    "本次登录未保存教务密码；开启「教学云自动登录」后完成一次登录会加密保存教学云账号密码，退出或清除全部数据时一并移除。"
                            },
                        )
                        ThinDivider()
                        InfoRow(
                            icon = Icons.Filled.Info,
                            title = "无第三方服务器",
                            body = "没有广告或统计 SDK，账号密码与教学云令牌只发送给北邮官方教务与教学云接口。",
                        )
                    }
                }
            }

            item(key = "actions") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = White,
                    border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "本地数据",
                            color = Ink,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        ProfileActionRow(
                            title = "清除本地缓存",
                            subtitle = "清除空教室、教室课程、教室完整课表、课表与成绩缓存；保留账号、收藏与登录状态",
                            actionLabel = "清除",
                            actionColor = Cobalt,
                            onClick = onClearCache,
                        )
                        ThinDivider()
                        ProfileActionRow(
                            title = "退出登录",
                            subtitle = "同时退出教学云并清除加密保存的教务与教学云账号密码、登录状态与今日缓存",
                            actionLabel = "退出",
                            actionColor = CoralDeep,
                            onClick = { dialog = ProfileDialog.LOGOUT },
                        )
                        ThinDivider()
                        ProfileActionRow(
                            title = "清除全部本地数据",
                            subtitle = "同时移除教学云登录状态、收藏、校区偏好与登录信息",
                            actionLabel = "清除",
                            actionColor = ErrorRed,
                            onClick = { dialog = ProfileDialog.CLEAR_ALL },
                        )
                    }
                }
            }

            item(key = "about") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = White,
                    border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandMark(
                                boxSize = 38.dp,
                                background = Cobalt,
                                foreground = White,
                                accent = Sun,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "课隙 · 北邮空教室",
                                    color = Ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "版本 ${BuildConfig.VERSION_NAME} · 原生 Android",
                                    color = InkSoft,
                                    fontSize = 11.5.sp,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "非官方学生工具，与北京邮电大学官方无关。空教室数据以教务系统及现场为准。",
                            color = InkSoft,
                            fontSize = 11.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            item(key = "footer") {
                Text(
                    text = "在西土城和沙河，把课间留给下一间好教室。",
                    color = InkMuted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 4.dp),
                )
            }
        }
    }

    when (dialog) {
        ProfileDialog.LOGOUT -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = White,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "退出登录？",
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Text(
                    text = "将清除加密保存的教务账号密码、教学云账号密码与登录状态和今日缓存；收藏的教室会保留。",
                    color = InkSoft,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialog = null
                        onLogout()
                    },
                ) {
                    Text(text = "退出登录", color = CoralDeep, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dialog = null }) {
                    Text(text = "取消", color = InkSoft)
                }
            },
        )

        ProfileDialog.CLEAR_ALL -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = White,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "清除全部本地数据？",
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Text(
                    text = "将移除登录信息、教学云账号密码与登录状态、收藏、校区偏好和本地缓存，操作不可撤销。",
                    color = InkSoft,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialog = null
                        onClearAll()
                    },
                ) {
                    Text(text = "清除并退出", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dialog = null }) {
                    Text(text = "取消", color = InkSoft)
                }
            },
        )

        null -> Unit
    }
}

@Composable
private fun StatCard(
    modifier: Modifier,
    value: String,
    unit: String,
    label: String,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = value,
                        color = Ink,
                        fontSize = 28.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                                            )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = unit,
                        color = InkSoft,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(iconBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                color = InkSoft,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(CobaltSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Cobalt,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Ink,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = body,
                color = InkSoft,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

@Composable
private fun ProfileActionRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    actionColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Ink,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = InkSoft,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = actionLabel,
            color = actionColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ThinDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Line.copy(alpha = 0.72f)),
    )
}

private fun maskAccount(value: String): String {
    val id = value.trim()
    if (id.isEmpty()) return "已登录账号"
    return when {
        id.length >= 8 -> "${id.take(4)} **** ${id.takeLast(2)}"
        id.length > 2 -> "${id.first()}***${id.last()}"
        else -> id
    }
}