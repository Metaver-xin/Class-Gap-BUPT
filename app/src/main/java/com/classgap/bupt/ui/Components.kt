package com.classgap.bupt.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.MainTab

@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    boxSize: Dp = 32.dp,
    background: Color = White,
    foreground: Color = Cobalt,
    accent: Color = Sun,
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(boxSize * 0.28f))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(boxSize * 0.18f),
        ) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = foreground,
                topLeft = Offset(w * 0.06f, h * 0.03f),
                size = Size(w * 0.88f, h * 0.94f),
                cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
            )
            drawRoundRect(
                color = background,
                topLeft = Offset(w * 0.23f, h * 0.24f),
                size = Size(w * 0.54f, h * 0.10f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            )
            drawRoundRect(
                color = background,
                topLeft = Offset(w * 0.23f, h * 0.46f),
                size = Size(w * 0.38f, h * 0.10f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            )
            drawRoundRect(
                color = background,
                topLeft = Offset(w * 0.23f, h * 0.68f),
                size = Size(w * 0.30f, h * 0.10f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            )
            drawCircle(
                color = accent,
                radius = w * 0.125f,
                center = Offset(w * 0.68f, h * 0.73f),
            )
        }
    }
}

@Composable
fun HeaderRadar(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.72f, size.height * 0.34f)
        val unit = minOf(size.width, size.height) * 0.16f
        for (ring in 1..3) {
            drawCircle(
                color = Color.White.copy(alpha = 0.075f),
                radius = unit * ring * 0.95f,
                center = center,
                style = Stroke(width = 1.4.dp.toPx()),
            )
        }
        val radius = unit * 2.9f
        drawArc(
            color = Color.White.copy(alpha = 0.09f),
            startAngle = -82f,
            sweepAngle = 72f,
            useCenter = true,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
        )
        drawCircle(
            color = Sun.copy(alpha = 0.92f),
            radius = 3.2.dp.toPx(),
            center = Offset(center.x + unit * 0.86f, center.y - unit * 0.48f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.5f),
            radius = 2.1.dp.toPx(),
            center = Offset(center.x - unit * 0.95f, center.y + unit * 0.8f),
        )
    }
}

@Composable
fun ClassGapBottomBar(
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit,
    cloudBadge: Int = 0,
) {
    Surface(
        color = White,
        shadowElevation = 18.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(72.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BottomBarItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == MainTab.CLASSROOMS,
                icon = Icons.Filled.Home,
                label = "空教室",
                onClick = { onSelect(MainTab.CLASSROOMS) },
            )
            BottomBarItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == MainTab.COURSES,
                icon = Icons.Filled.DateRange,
                label = "教室课程",
                onClick = { onSelect(MainTab.COURSES) },
            )
            BottomBarItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == MainTab.CLOUD,
                icon = Icons.Filled.Notifications,
                label = "教学云",
                badgeCount = cloudBadge,
                onClick = { onSelect(MainTab.CLOUD) },
            )
            BottomBarItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == MainTab.PROFILE,
                icon = Icons.Filled.Person,
                label = "我的",
                onClick = { onSelect(MainTab.PROFILE) },
            )
        }
    }
}

@Composable
private fun BottomBarItem(
    modifier: Modifier,
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    badgeCount: Int = 0,
) {
    val background by animateColorAsState(
        targetValue = if (selected) CobaltSoft else Color.Transparent,
        label = "bottom_bar_background",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) Cobalt else InkSoft,
        label = "bottom_bar_foreground",
    )
    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .then(
                if (selected) {
                    Modifier.border(1.dp, Cobalt.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(20.dp),
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 10.dp, y = (-6).dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Coral)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = White,
                        fontSize = 8.sp,
                        lineHeight = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = foreground,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun Dot(color: Color, size: Dp = 6.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}