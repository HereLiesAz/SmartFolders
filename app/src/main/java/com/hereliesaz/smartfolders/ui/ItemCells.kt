package com.hereliesaz.smartfolders.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hereliesaz.smartfolders.core.FolderItem
import com.hereliesaz.smartfolders.core.web.WebWidgets
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri

private fun Context.iconBitmap(pkg: String): Bitmap? = runCatching {
    val d = packageManager.getApplicationIcon(pkg)
    val w = d.intrinsicWidth.coerceAtLeast(1); val h = d.intrinsicHeight.coerceAtLeast(1)
    createBitmap(w, h).also { d.setBounds(0, 0, w, h); d.draw(Canvas(it)) }
}.getOrNull()

private fun Context.labelOf(pkg: String): String = runCatching {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCell(pkg: String, style: ResolvedStyle, onOpen: (Intent) -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val icon = remember(pkg) { ctx.iconBitmap(pkg) }
    val label = remember(pkg) { ctx.labelOf(pkg) }
    Column(
        modifier.fillMaxSize().combinedClickable(onLongClick = onLongClick, onClick = { ctx.packageManager.getLaunchIntentForPackage(pkg)?.let(onOpen) }).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        icon?.let { Image(it.asImageBitmap(), label, Modifier.fillMaxWidth(0.6f * style.iconScale).aspectRatio(1f)) }
        if (style.showLabels) Text(label, color = style.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShortcutCell(item: FolderItem.Shortcut, style: ResolvedStyle, onOpen: (Intent) -> Unit, onLongClick: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().combinedClickable(onLongClick = onLongClick, onClick = { item.intentUri?.let { u -> runCatching { Intent.parseUri(u, 0) }.getOrNull()?.let { onOpen(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("\u2197", Modifier.clearAndSetSemantics { }, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        if (style.showLabels) Text(item.label, color = style.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}

/** A site or selected elements of it. JS is on only to run the element-isolation script; http(s) only. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebCell(item: FolderItem.Web, modifier: Modifier = Modifier) {
    val script = remember(item.selectors) { WebWidgets.isolationScript(item.selectors) }
    AndroidView(modifier = modifier.fillMaxSize(), onRelease = { it.destroy() }, factory = { c ->
        WebView(c).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = script.isNotEmpty()
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest) =
                    request.url.scheme !in setOf("http", "https")
                override fun onPageFinished(view: WebView, url: String?) { if (script.isNotEmpty()) view.evaluateJavascript(script, null) }
            }
            loadUrl(item.url.toUri().toString())
        }
    })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SubFolderCell(name: String, style: ResolvedStyle, onLongClick: (() -> Unit)? = null, onOpen: () -> Unit) {
    Column(Modifier.fillMaxSize().combinedClickable(onLongClick = onLongClick, onClick = onOpen).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("\uD83D\uDCC1", Modifier.clearAndSetSemantics { }, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        if (style.showLabels) Text(name, color = style.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}

/** A hosted app widget. Renders nothing if the provider vanished (app uninstalled). */
@Composable
fun HostedWidgetCell(widgetId: Int, host: com.hereliesaz.smartfolders.data.WidgetHost, modifier: Modifier = Modifier) {
    val view = remember(widgetId) { host.view(widgetId) }
    if (view != null) AndroidView(factory = { view }, modifier = modifier.fillMaxSize())
}

/** The "+" at the end of a folder or area grid: the usual way in to adding apps. */
@Composable
fun AddTileCell(style: ResolvedStyle, onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().clickable(onClickLabel = "Add apps", onClick = onAdd).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("+", color = style.accent, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge)
        if (style.showLabels) Text("Add", color = style.label, maxLines = 1, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}
