package de.weyer_eifel.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors

object Qr {
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))

    /** QR-Code in einem Graustufenbild finden (auch hell auf dunkel). Das Bild bleibt auf dem Gerät. */
    fun decode(gray: ByteArray, stride: Int, width: Int, height: Int): String? {
        val source = PlanarYUVLuminanceSource(gray, stride, height, 0, 0, width, height, false)
        for (s in listOf(source, source.invert())) {
            try { return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(s)), hints).text } catch (_: ReaderException) { }
        }
        return null
    }
}

/** Kamera, die einen QR-Code sucht; was er bedeutet, entscheidet der Aufrufer. */
@Composable
fun Scanner(onClose: () -> Unit, onFound: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val found by rememberUpdatedState(onFound)
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; denied = !it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    BackHandler { onClose() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            val view = remember { PreviewView(context) }
            DisposableEffect(owner) {
                val analyzer = Executors.newSingleThreadExecutor()
                val main = ContextCompat.getMainExecutor(context)
                val future = ProcessCameraProvider.getInstance(context)
                var done = false
                future.addListener({
                    if (done) return@addListener
                    runCatching {
                        val preview = Preview.Builder().build().apply { surfaceProvider = view.surfaceProvider }
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                        analysis.setAnalyzer(analyzer) { image ->
                            image.use {
                                val plane = it.planes[0]
                                val bytes = ByteArray(plane.buffer.remaining()).also(plane.buffer::get)
                                // Die letzte Bildzeile darf kürzer als der Zeilenabstand sein
                                val full = if (bytes.size < plane.rowStride * it.height) bytes.copyOf(plane.rowStride * it.height) else bytes
                                val text = Qr.decode(full, plane.rowStride, it.width, it.height)
                                if (text != null) main.execute { if (!done) { done = true; found(text) } }
                            }
                        }
                        future.get().unbindAll()
                        future.get().bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    }.onFailure { denied = true }
                }, main)
                onDispose {
                    done = true
                    if (future.isDone) runCatching { future.get().unbindAll() }
                    analyzer.shutdown()
                }
            }
            AndroidView({ view }, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.Center).size(250.dp).border(3.dp, Color.White, RoundedCornerShape(20.dp)))
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (denied) "Die Kamera ist nicht verfügbar. Bitte die Berechtigung in den Android-Einstellungen erteilen."
                else "QR-Code in den Rahmen halten, zum Beispiel von einer Tafel oder einem Plakat im Ort.", color = Color.White, textAlign = TextAlign.Center)
            Button(onClick = onClose) { Text("Abbrechen") }
        }
    }
}
