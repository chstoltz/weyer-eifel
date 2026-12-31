package de.weyer_eifel.app.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import de.weyer_eifel.app.data.Pages
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store

/** Leser: eine Seite von weyer-eifel.de in der Gestaltung der App, ohne Skripte und ohne fremde Einbettungen. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Reader(store: Store, url: String, nav: Nav) {
    var reload by remember(url) { mutableIntStateOf(0) }
    val loaded by rememberLoaded(store, url, reload) { Pages.parse(it, url) }
    val colors = pageColors()
    val open by rememberUpdatedState(nav::link)

    when (val state = loaded) {
        Load.Busy -> Busy()
        is Load.Failed -> Failed(state.message) { reload++ }
        is Load.Ready -> Column(Modifier.fillMaxSize()) {
            if (state.offline) OfflineNote(state.time)
            val html = remember(state.value, colors) { Pages.document(state.value, colors) }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.domStorageEnabled = false
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                        webViewClient = object : WebViewClient() {
                            // Kein Verweis lädt im Leser selbst: Die App entscheidet, was damit geschieht
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                open(request.url.toString())
                                return true
                            }
                        }
                    }
                },
                update = { view ->
                    if (view.tag != html) {
                        view.tag = html
                        view.loadDataWithBaseURL(url, html, "text/html", "utf-8", null)
                    }
                },
            )
        }
    }
}

/** Ein Bild in voller Größe; mit zwei Fingern vergrößern und verschieben, Doppeltipp setzt zurück. */
@Composable
fun Picture(url: String) {
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().background(Color.Black)
        .pointerInput(url) { detectTapGestures(onDoubleTap = { scale = if (scale > 1f) 1f else 2.5f; offset = Offset.Zero }) }
        .pointerInput(url) {
            detectTransformGestures { _, pan, zoom, _ ->
                scale = (scale * zoom).coerceIn(1f, 6f)
                val limit = Offset(size.width * (scale - 1) / 2, size.height * (scale - 1) / 2)
                offset = Offset((offset.x + pan.x).coerceIn(-limit.x, limit.x), (offset.y + pan.y).coerceIn(-limit.y, limit.y))
            }
        }) {
        AsyncImage(Site.image(url), null, Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y), contentScale = ContentScale.Fit)
    }
}
