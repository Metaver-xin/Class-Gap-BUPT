package com.classgap.bupt.ui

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.LoginFormState

@Composable
fun RestoringScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CobaltDeep, Cobalt))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(boxSize = 66.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "课隙",
                color = White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "北邮空教室",
                color = White.copy(alpha = 0.72f),
                fontSize = 13.sp,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Sun,
                strokeWidth = 2.5.dp,
            )
        }
    }
}

@Composable
fun LoginScreen(
    login: LoginFormState,
    onUserChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleRemember: () -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onSubmit: () -> Unit,
) {
    val passwordFocus = remember { FocusRequester() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(CobaltDeep, Cobalt))),
            ) {
                HeaderRadar(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(240.dp),
                )
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 56.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandMark(boxSize = 38.dp)
                        Spacer(Modifier.width(11.dp))
                        Column {
                            Text(
                                text = "课隙",
                                color = White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 28.sp,
                            )
                            Text(
                                text = "CLASSGAP · BUPT",
                                color = White.copy(alpha = 0.68f),
                                fontSize = 10.sp,
                                letterSpacing = 2.2.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Spacer(Modifier.height(30.dp))
                    Text(
                        text = "在北邮，\n找到下一间空教室。",
                        color = White,
                        fontSize = 32.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(Sun, 6.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "西土城 · 沙河  /  今日实时空教室",
                            color = White.copy(alpha = 0.82f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-30).dp),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = Paper,
            ) {
                Column(
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
                ) {
                    Text(
                        text = "登录北邮教务",
                        color = Ink,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "使用与教务系统一致的学号和密码，仅连接北邮官方接口。",
                        color = InkSoft,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(18.dp))

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Cobalt,
                        unfocusedBorderColor = Line,
                        disabledBorderColor = Line,
                        focusedContainerColor = White,
                        unfocusedContainerColor = White,
                        disabledContainerColor = White,
                        cursorColor = Cobalt,
                        focusedTextColor = Ink,
                        unfocusedTextColor = Ink,
                        focusedLeadingIconColor = Cobalt,
                        unfocusedLeadingIconColor = InkMuted,
                        focusedPlaceholderColor = InkMuted,
                        unfocusedPlaceholderColor = InkMuted,
                    )

                    OutlinedTextField(
                        value = login.userNo,
                        onValueChange = onUserChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !login.isSubmitting,
                        singleLine = true,
                        placeholder = { Text("学号", fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        textStyle = MaterialThemeTextStyle(),
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = login.password,
                        onValueChange = onPasswordChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(passwordFocus),
                        enabled = !login.isSubmitting,
                        singleLine = true,
                        placeholder = { Text("密码", fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = {
                            TextButton(
                                onClick = onTogglePasswordVisible,
                                enabled = !login.isSubmitting,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp),
                            ) {
                                Text(
                                    text = if (login.passwordVisible) "隐藏" else "显示",
                                    color = Cobalt,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        },
                        visualTransformation = if (login.passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        textStyle = MaterialThemeTextStyle(),
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    )

                    if (login.error != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = CoralSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = CoralDeep,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = login.error,
                                    color = CoralDeep,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !login.isSubmitting, onClick = onToggleRemember)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = login.rememberMe,
                            onCheckedChange = { onToggleRemember() },
                            enabled = !login.isSubmitting,
                            colors = CheckboxDefaults.colors(
                                checkedColor = Cobalt,
                                uncheckedColor = InkMuted,
                                checkmarkColor = White,
                            ),
                        )
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "记住账号和密码",
                                color = Ink,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "使用系统密钥库加密保存在本机",
                                color = InkSoft,
                                fontSize = 11.5.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSubmit,
                        enabled = !login.isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Cobalt,
                            contentColor = White,
                            disabledContainerColor = Cobalt.copy(alpha = 0.55f),
                            disabledContentColor = White.copy(alpha = 0.85f),
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 2.dp,
                            pressedElevation = 0.dp,
                            disabledElevation = 0.dp,
                        ),
                    ) {
                        if (login.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = White,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "正在登录…",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            Text(
                                text = "登录并查看空教室",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(13.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "账号和密码只会发送至北邮官方教务系统，不会上传到其他服务器。",
                            color = InkSoft,
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = Line.copy(alpha = 0.8f))
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(Mint, 6.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "数据来源：jwglweixin.bupt.edu.cn · 北邮移动教务",
                            color = InkMuted,
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialThemeTextStyle() = androidx.compose.ui.text.TextStyle(
    color = Ink,
    fontSize = 15.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.Medium,
)