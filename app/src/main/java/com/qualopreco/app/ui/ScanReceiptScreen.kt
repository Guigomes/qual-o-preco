package com.qualopreco.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.navigation.NavHostController
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.qualopreco.app.data.EntrySource
import com.qualopreco.app.data.PriceEntry
import com.qualopreco.app.data.PriceRepository
import com.qualopreco.app.ocr.ClaudeReceiptScanner
import com.qualopreco.app.ocr.ParsedLine
import com.qualopreco.app.ocr.ReceiptParser
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

private class EditableItem(name: String, price: String) {
    var name by mutableStateOf(name)
    var price by mutableStateOf(price)
}

private fun formatPrice(value: Double): String = "%.2f".format(value).replace(".", ",")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanReceiptScreen(navController: NavHostController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val items = remember { mutableStateListOf<EditableItem>() }
    var rawText by remember { mutableStateOf<String?>(null) }
    var store by remember { mutableStateOf("") }
    var isAiLoading by remember { mutableStateOf(false) }

    fun applyParsedLines(lines: List<ParsedLine>) {
        items.clear()
        items.addAll(lines.map { EditableItem(it.productName, formatPrice(it.price)) })
    }

    fun recognizeAndParse(inputImage: InputImage, jpegBytes: ByteArray, onDone: () -> Unit) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                rawText = visionText.text
                val localLines = ReceiptParser.parse(visionText.text)
                if (localLines.isNotEmpty()) {
                    applyParsedLines(localLines)
                } else {
                    // parser local não reconheceu nada -> tenta com IA
                    isAiLoading = true
                    coroutineScope.launch {
                        val result = runCatching {
                            ClaudeReceiptScanner.extractItems(jpegBytes)
                        }.getOrNull()
                        applyParsedLines(result?.items.orEmpty())
                        if (store.isBlank() && result?.store != null) {
                            store = result.store
                        }
                        isAiLoading = false
                    }
                }
            }
            .addOnCompleteListener { onDone() }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@rememberLauncherForActivityResult
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return@rememberLauncherForActivityResult
        val jpegBytes = ByteArrayOutputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            stream.toByteArray()
        }
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizeAndParse(inputImage, jpegBytes) {}
    }

    if (!hasCameraPermission) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Escanear nota") }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (rawText == null) {
                if (hasCameraPermission) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val capture = ImageCapture.Builder().build()
                                imageCapture = capture
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture
                                )
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        }
                    )
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Button(
                            onClick = {
                                val capture = imageCapture ?: return@Button
                                capture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val buffer = image.planes[0].buffer
                                            val jpegBytes = ByteArray(buffer.remaining())
                                            buffer.get(jpegBytes)

                                            val mediaImage = image.image
                                            if (mediaImage != null) {
                                                val inputImage = InputImage.fromMediaImage(
                                                    mediaImage,
                                                    image.imageInfo.rotationDegrees
                                                )
                                                recognizeAndParse(inputImage, jpegBytes) { image.close() }
                                            } else {
                                                image.close()
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Capturar")
                        }
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f).padding(start = 8.dp)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Text(" Galeria")
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Permissão de câmera necessária")
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.padding(top = 16.dp)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Text(" Escolher da galeria")
                        }
                    }
                }
            } else {
                // Revisão: usuário edita/confirma o que foi lido antes de salvar
                if (isAiLoading) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Text("Analisando com IA...", modifier = Modifier.padding(top = 16.dp))
                    }
                } else if (items.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Nenhum item reconhecido. Tente novamente ou adicione manualmente.")
                        Button(
                            onClick = { rawText = null },
                            modifier = Modifier.padding(top = 16.dp)
                        ) {
                            Text("Tentar de novo")
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = store,
                        onValueChange = { store = it },
                        label = { Text("Mercado") },
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        itemsIndexed(items) { index, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = item.name,
                                    onValueChange = { item.name = it },
                                    label = { Text("Produto") },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = item.price,
                                    onValueChange = { item.price = it },
                                    label = { Text("R$") },
                                    modifier = Modifier.width(100.dp).padding(start = 8.dp)
                                )
                                IconButton(onClick = { items.removeAt(index) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remover item")
                                }
                            }
                        }
                    }
                    Button(
                        enabled = store.isNotBlank() && items.isNotEmpty(),
                        onClick = {
                            val text = rawText
                            val storeName = store.trim()
                            items.forEach { item ->
                                val price = item.price.replace(",", ".").toDoubleOrNull() ?: return@forEach
                                if (item.name.isBlank()) return@forEach
                                PriceRepository.add(
                                    PriceEntry(
                                        productName = item.name.trim(),
                                        price = price,
                                        store = storeName,
                                        source = EntrySource.SCANNED,
                                        rawOcrText = text
                                    )
                                )
                            }
                            navController.popBackStack()
                        },
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Text("Salvar ${items.size} itens")
                    }
                }
            }
        }
    }
}
