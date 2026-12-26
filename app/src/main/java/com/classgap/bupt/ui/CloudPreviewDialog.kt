package com.classgap.bupt.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.classgap.bupt.CloudPreviewUi

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CloudPreviewDialog(
    preview: CloudPreviewUi,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var loading by remember(preview.resourceId) { mutableStateOf(true) }
    var failed by remember(preview.resourceId) { mutableStateOf(false) }
    var reloadKey by remember(preview.resourceId) { mutableIntStateOf(0) }
    val launchUrl = preview.downloadUrl.ifBlank { preview.directUrl }
    val ext = preview.ext.uppercase().ifBlank { "FILE" }
    val isImage = preview.ext.lowercase() in IMAGE_PREVIEW_EXTS

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Paper,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭预览",
                            tint = Ink,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preview.title.ifBlank { "课件预览" },
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$ext · 北邮教学云课件",
                            color = InkSoft,
                            fontSize = 11.sp,
                        )
                    }
                    TextButton(
                        onClick = { openExternal(context, launchUrl) },
                    ) {
                        Text(
                            text = "浏览器打开",
                            color = Cobalt,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .background(White, RoundedCornerShape(18.dp)),
                ) {
                    key(preview.resourceId, reloadKey) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    if (com.classgap.bupt.BuildConfig.DEBUG) {
                                        WebView.setWebContentsDebuggingEnabled(true)
                                    }
                                    setBackgroundColor(android.graphics.Color.WHITE)
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    settings.setSupportZoom(true)
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    settings.allowFileAccess = false
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            loading = true
                                            failed = false
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            loading = false
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: android.webkit.WebResourceRequest?,
                                            error: android.webkit.WebResourceError?,
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                loading = false
                                                failed = true
                                            }
                                        }

                                        override fun onReceivedHttpError(
                                            view: WebView?,
                                            request: android.webkit.WebResourceRequest?,
                                            errorResponse: android.webkit.WebResourceResponse?,
                                        ) {
                                            val code = errorResponse?.statusCode ?: 0
                                            if (request?.isForMainFrame == true && code >= 400) {
                                                loading = false
                                                failed = true
                                            }
                                        }
                                    }
                                    if (isImage) {
                                        // 图片直链带 Content-Disposition: attachment，WebView 直接导航只会触发下载；
                                        // 用内嵌 <img> 的 HTML 页面承载即可正常显示。
                                        loadDataWithBaseURL(
                                            "https://fileucloud.bupt.edu.cn/",
                                            buildImageHtml(preview.viewerUrl),
                                            "text/html",
                                            "UTF-8",
                                            null,
                                        )
                                    } else {
                                        loadUrl(preview.viewerUrl)
                                    }
                                }
                            },
                        )
                    }

                    if (loading && !failed) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(color = Cobalt, strokeWidth = 2.4.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "正在加载课件预览…",
                                color = InkSoft,
                                fontSize = 12.sp,
                            )
                        }
                    }

                    if (failed) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "该课件无法在应用内直接预览",
                                color = Ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "可尝试重新加载，或在浏览器中打开 / 下载后查看。",
                                color = InkSoft,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    onClick = {
                                        failed = false
                                        loading = true
                                        reloadKey += 1
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Paper,
                                    border = BorderStroke(1.dp, Line),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = Ink,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "重新加载",
                                            color = Ink,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { openExternal(context, launchUrl) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Cobalt,
                                ) {
                                    Text(
                                        text = "在浏览器打开",
                                        color = White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "在线预览由教学云提供，PPT / PDF / 图片等可直接查看；若页面空白或需保存，请点「浏览器打开 / 下载」。",
                        color = InkMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { openExternal(context, launchUrl) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "下载 / 打开",
                            color = Cobalt,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

private val IMAGE_PREVIEW_EXTS = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")

private fun buildImageHtml(url: String): String {
    val safe = url
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
    return "<!DOCTYPE html><html><head>"
        .plus("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=4\">")
        .plus("<style>html,body{margin:0;padding:0;background:#fff;height:100%;}")
        .plus("body{display:flex;align-items:center;justify-content:center;}")
        .plus("img{max-width:100%;height:auto;display:block;}</style></head>")
        .plus("<body><img src=\"$safe\" alt=\"附件图片\"></body></html>")
}

private fun openExternal(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}