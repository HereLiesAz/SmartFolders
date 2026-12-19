package com.hereliesaz.smartfolders.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.graphics.createBitmap
import androidx.work.*
import com.hereliesaz.smartfolders.core.*
import com.hereliesaz.smartfolders.core.web.SnapshotPolicy
import com.hereliesaz.smartfolders.core.web.WebWidgets
import com.hereliesaz.smartfolders.data.Graph
import com.hereliesaz.smartfolders.widget.WebWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Re-renders stale web widgets into snapshot images for the home-screen face. */
class SnapshotWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val store = store(applicationContext)
        val policy = SnapshotPolicy()
        val now = System.currentTimeMillis()
        val items = Graph.snapshot(applicationContext).let { s -> s.folders.flatMap(::webItems) + s.areas.flatMap { it.items.filterIsInstance<FolderItem.Web>() + it.items.filterIsInstance<FolderItem.Sub>().flatMap { sub -> webItems(sub.folder) } } }
            .distinctBy { it.widgetId }
        store.retain(items.map { it.widgetId })
        var failed = false
        for (w in items.filter { policy.isStale(store.lastRendered(it.widgetId), now) }) {
            runCatching { store.save(w.widgetId, render(applicationContext, w)) }.onFailure {
                if (it is CancellationException) throw it
                failed = true
            }
        }
        WebWidgetProvider.refreshAll(applicationContext)
        return if (failed) Result.retry() else Result.success()
    }

    private fun webItems(f: Folder): List<FolderItem.Web> =
        f.items.flatMap { if (it is FolderItem.Web) listOf(it) else if (it is FolderItem.Sub) webItems(it.folder) else emptyList() }

    companion object {
        const val SIZE = 720
        const val LOAD_TIMEOUT_MS = 30_000L
        fun store(c: Context) = SnapshotStore(File(c.filesDir, "snapshots"))

        fun schedule(c: Context) {
            val policy = SnapshotPolicy()
            val req = PeriodicWorkRequestBuilder<SnapshotWorker>(policy.effectiveIntervalMinutes, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(if (policy.unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("web-snapshots", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        /** One render pass at a time; a request made during a pass queues exactly one follow-up. */
        fun renderNow(c: Context) = WorkManager.getInstance(c)
            .enqueueUniqueWork("web-snapshots-now", ExistingWorkPolicy.APPEND_OR_REPLACE, OneTimeWorkRequestBuilder<SnapshotWorker>().build())

        @SuppressLint("SetJavaScriptEnabled")
        private suspend fun render(c: Context, w: FolderItem.Web): Bitmap {
            // Read and written only on Main once rendering starts.
            var released = false
            return withSnapshotResource(
                dispatcher = Dispatchers.Main,
                create = { WebView(c) },
                destroy = { view ->
                    released = true
                    view.destroy()
                },
            ) { view ->
                val script = WebWidgets.isolationScript(w.selectors)
                view.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                // JS is on so script-built pages render; no JS bridge is ever added to this view.
                view.settings.javaScriptEnabled = true
                view.settings.allowFileAccess = false
                view.settings.allowContentAccess = false
                view.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MS) { suspendCancellableCoroutine<Unit> { k ->
                    view.webViewClient = object : WebViewClient() {
                        override fun onReceivedError(v: WebView, r: android.webkit.WebResourceRequest, e: android.webkit.WebResourceError) {
                            if (r.isForMainFrame && k.isActive) k.resumeWithException(java.io.IOException("Load failed: ${e.description}"))
                        }
                        override fun shouldOverrideUrlLoading(v: WebView, r: android.webkit.WebResourceRequest) =
                            r.url.scheme?.lowercase() !in setOf("http", "https")
                        override fun onPageFinished(v: WebView, url: String?) {
                            if (released || k.isCancelled) return
                            // Further navigations during the settling delay still need isolation.
                            if (script.isNotEmpty()) v.evaluateJavascript(script, null)
                            if (k.isActive) k.resume(Unit)
                        }
                    }
                    view.layout(0, 0, SIZE, SIZE)
                    view.loadUrl(w.url)
                } }
                checkNotNull(loaded) { "Page load timed out" }
                delay(800) // let the isolation script and layout settle
                view.measure(View.MeasureSpec.makeMeasureSpec(SIZE, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(SIZE, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, SIZE, SIZE)
                createBitmap(SIZE, SIZE).also { view.draw(Canvas(it)) }
            }
        }
    }
}

/**
 * Owns one snapshot resource on [dispatcher] from creation through destruction.
 * Unlike a continuation cancellation handler, the finally block runs on the resource's
 * dispatcher even when another thread cancels the render. Destruction happens once on
 * success, failure, or cancellation, including during the post-load layout delay.
 */
internal suspend fun <Resource, Result> withSnapshotResource(
    dispatcher: CoroutineDispatcher,
    create: () -> Resource,
    destroy: (Resource) -> Unit,
    render: suspend (Resource) -> Result,
): Result = withContext(dispatcher) {
    val resource = create()
    try {
        render(resource)
    } finally {
        destroy(resource)
    }
}
