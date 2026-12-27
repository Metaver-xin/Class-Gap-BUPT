package com.classgap.bupt.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.classgap.bupt.BuildConfig
import com.classgap.bupt.data.UCloudClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val CAS_LOGIN_URL = "https://auth.bupt.edu.cn/authserver/login?service=https://ucloud.bupt.edu.cn"
private const val CLOUD_COOKIE_URL = "https://ucloud.bupt.edu.cn"

/**
 * 北邮 CAS 登录页在移动端 WebView 里把 html/body/iframe 的 100% 高度算成 0，
 * 页面内容虽然已加载但被裁成空白。登录页加载完成后按 WebView 实际视口高度
 * 重新设置外层与 iframe 高度，并在 iframe 导航/尺寸变化后重新应用。
 */
private const val CAS_LAYOUT_FIX_JS = """
(function(){
  function apply(){
    try {
      var h = window.innerHeight + 'px';
      var de = document.documentElement, b = document.body;
      if (de) { de.style.setProperty('height', h, 'important'); de.style.setProperty('min-height', h, 'important'); de.style.setProperty('overflow', 'hidden', 'important'); }
      if (b) { b.style.setProperty('height', h, 'important'); b.style.setProperty('min-height', h, 'important'); b.style.setProperty('overflow', 'hidden', 'important'); }
      var f = document.getElementById('loginIframe');
      if (!f) return;
      f.style.setProperty('display', 'block', 'important');
      f.style.setProperty('width', '100%', 'important');
      f.style.setProperty('height', h, 'important');
      f.style.setProperty('min-height', h, 'important');
      if (!f.__classgapFix) {
        f.__classgapFix = true;
        f.addEventListener('load', function(){ setTimeout(apply, 60); setTimeout(apply, 350); });
      }
      try {
        var idoc = f.contentDocument;
        if (idoc && idoc.documentElement) {
          idoc.documentElement.style.setProperty('height', h, 'important');
          idoc.documentElement.style.setProperty('min-height', h, 'important');
          idoc.documentElement.style.setProperty('overflow', 'auto', 'important');
          if (idoc.body) {
            idoc.body.style.setProperty('height', 'auto', 'important');
            idoc.body.style.setProperty('min-height', h, 'important');
            idoc.body.style.setProperty('overflow', 'visible', 'important');
          }
        }
      } catch (e) {}
    } catch (e) {}
  }
  apply();
  setTimeout(apply, 120);
  setTimeout(apply, 450);
  setTimeout(apply, 1000);
  window.addEventListener('resize', apply);
})()
"""

/** 在 CAS 页面包装 window.doLogin，捕获用户提交的账号密码（iframe 内也会调用 parent.doLogin）。 */
private const val CAS_CREDENTIAL_HOOK_JS = """
(function(){
  function hook(){
    try {
      var original = window.doLogin;
      if (typeof original !== 'function' || original.__classgapHook) return;
      var wrapped = function(username, password, loginType, captcha){
        try {
          if (window.ClassGapAuth && typeof window.ClassGapAuth.onCredentials === 'function') {
            window.ClassGapAuth.onCredentials(String(username || ''), String(password || ''));
          }
        } catch (e) {}
        return original.apply(this, arguments);
      };
      wrapped.__classgapHook = true;
      window.doLogin = wrapped;
    } catch (e) {}
  }
  hook();
  setTimeout(hook, 200);
  setTimeout(hook, 600);
  setTimeout(hook, 1200);
  setTimeout(hook, 2200);
})()
"""

/**
 * 北邮统一身份认证（CAS）登录。
 *
 * 教学云自身登录页只提供扫码；这里直接加载 CAS，并在同源 iframe 的「密码登录」表单中完成登录。
 * 登录成功后轮询 CookieManager，捕获 iClass-token 等 Cookie 回传给 ViewModel。
 * 同时在 CAS 页面注入轻量钩子，只在用户点击登录时把账号密码回传给 ViewModel，由 ViewModel 按
 * 「教学云自动登录」开关决定是否交给 Android Keystore 加密保存；不写日志、不落盘明文。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CloudLoginDialog(
    onDismiss: () -> Unit,
    onSuccess: (String, String?, String?) -> Unit,
) {
    var progress by remember { mutableIntStateOf(0) }
    var timedOut by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var capturedCredentials by remember { mutableStateOf<Pair<String, String>?>(null) }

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
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CobaltSoft,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Cobalt,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "登录北邮教学云",
                            color = Ink,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "北邮统一身份认证 · 仅在本机 WebView 内完成",
                            color = InkSoft,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = Ink,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = SunSoft,
                ) {
                    Text(
                        text = "请在下方北京邮电大学统一身份认证页面输入学工号与密码；登录成功后会自动返回教学云。",
                        color = SunDeep,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }

                if (progress in 1..99) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Cobalt,
                        trackColor = CobaltSoft,
                    )
                } else {
                    Spacer(Modifier.height(2.dp))
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = White,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)
                            WebView(context).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.setSupportZoom(true)
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.mediaPlaybackRequiresUserGesture = false
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                // 清掉旧的过期教学云会话，避免刚打开就被误判为已登录。
                                CookieManager.getInstance().removeAllCookies(null)
                                CookieManager.getInstance().flush()
                                val mainHandler = Handler(Looper.getMainLooper())
                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onCredentials(username: String?, password: String?) {
                                            val user = username?.trim().orEmpty()
                                            val pass = password?.trim().orEmpty()
                                            if (user.isNotEmpty() && pass.isNotEmpty()) {
                                                mainHandler.post {
                                                    capturedCredentials = user to pass
                                                }
                                            }
                                        }
                                    },
                                    "ClassGapAuth",
                                )
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        progress = 10
                                        loadError = null
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        progress = 100
                                        if (url?.contains("auth.bupt.edu.cn") == true) {
                                            view?.evaluateJavascript(CAS_LAYOUT_FIX_JS, null)
                                            view?.evaluateJavascript(CAS_CREDENTIAL_HOOK_JS, null)
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame != true) return
                                        loadError = "登录页加载失败（${error?.errorCode ?: "-"}），请检查网络后重试。"
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: android.webkit.WebResourceResponse?,
                                    ) {
                                        if (request?.isForMainFrame != true) return
                                        loadError = "登录页返回 HTTP ${errorResponse?.statusCode ?: "-"}，请稍后重试。"
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        error: SslError?,
                                    ) {
                                        handler?.cancel()
                                        loadError = "登录页 HTTPS 证书校验失败，已停止加载。"
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                    }
                                }
                                webViewRef = this
                                loadUrl(CAS_LOGIN_URL)
                            }
                        },
                        update = { webView ->
                            webViewRef = webView
                        },
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (loadError != null) {
                            Text(
                                text = loadError.orEmpty(),
                                color = CoralDeep,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    loadError = null
                                    timedOut = false
                                    progress = 0
                                    reloadKey += 1
                                    webViewRef?.reload()
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 8.dp,
                                    vertical = 2.dp,
                                ),
                            ) {
                                Text("重新加载", color = Cobalt, fontWeight = FontWeight.Bold)
                            }
                        } else if (timedOut) {
                            Text(
                                text = "等待登录超时，请检查网络后重试。",
                                color = CoralDeep,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    timedOut = false
                                    progress = 0
                                    reloadKey += 1
                                    webViewRef?.reload()
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 8.dp,
                                    vertical = 2.dp,
                                ),
                            ) {
                                Text("重新加载", color = Cobalt, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = Cobalt,
                                strokeWidth = 1.8.dp,
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "正在检测教学云登录状态，登录成功后自动关闭…",
                                color = InkSoft,
                                fontSize = 11.5.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Text(
                        text = "账号密码只提交给 auth.bupt.edu.cn；开启「教学云自动登录」后会使用 Android 系统密钥库加密保存在本机。",
                        color = InkMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                    )
                }
            }
        }
    }

    LaunchedEffect(reloadKey) {
        val deadline = System.currentTimeMillis() + 180_000L
        while (isActive && !timedOut) {
            delay(600)
            if (System.currentTimeMillis() > deadline) {
                timedOut = true
                break
            }
            val raw = CookieManager.getInstance().getCookie(CLOUD_COOKIE_URL)
            val cookies = UCloudClient.parseCookieString(raw)
            if (!cookies[UCloudClient.TOKEN_KEY].isNullOrBlank()) {
                // 稍等片刻，尽量把 refresh token 等同时写入的 Cookie 一并收齐。
                delay(350)
                val full = CookieManager.getInstance().getCookie(CLOUD_COOKIE_URL) ?: raw
                if (!UCloudClient.parseCookieString(full)[UCloudClient.TOKEN_KEY].isNullOrBlank()) {
                    val captured = capturedCredentials
                    onSuccess(full, captured?.first, captured?.second)
                    break
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }
}

/** 供登录卡片复用的品牌蓝渐变，保持与「我的」页一致。 */
@Composable
internal fun CloudHeaderBackground(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(CobaltDeep, Cobalt),
                ),
            ),
    ) {
        HeaderRadar(modifier = Modifier.matchParentSize())
        content()
    }
}

internal fun cloudStatusColor(status: Int, assignmentStatus: Int): Pair<Color, Color> = when {
    assignmentStatus == 1 -> MintSoft to Color(0xFF0B7455)
    assignmentStatus == 0 -> CobaltSoft to CobaltInk
    assignmentStatus == 2 -> CoralSoft to CoralDeep
    status == 3 -> CoralSoft to CoralDeep
    status == 1 -> PaperDeep to InkSoft
    else -> SunSoft to SunDeep
}