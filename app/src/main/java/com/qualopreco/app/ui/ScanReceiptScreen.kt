package com.qualopreco.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    var parsedLines by remember { mutableStateOf<List<ParsedLine>>(emptyList()) }
    var rawText by remember { mutableStateOf<String?>(null) }
    var store by remember { mutableStateOf("") }
    var isAiLoading by remember { mutableStateOf(false) }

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
                                            val recognizer = TextRecognition.getClient(
                                                TextRecognizerOptions.DEFAULT_OPTIONS
                                            )
                                            recognizer.process(inputImage)
                                                .addOnSuccessListener { visionText ->
                                                    rawText = visionText.text
                                                    val localLines = ReceiptParser.parse(visionText.text)
                                                    if (localLines.isNotEmpty()) {
                                                        parsedLines = localLines
                                                    } else {
                                                        // parser local não reconheceu nada -> tenta com IA
                                                        isAiLoading = true
                                                        coroutineScope.launch {
                                                            parsedLines = runCatching {
                                                                ClaudeReceiptScanner.extractItems(jpegBytes)
                                                            }.getOrDefault(emptyList())
                                                            isAiLoading = false
                                                        }
                                                    }
                                                }
                                                .addOnCompleteListener { image.close() }
                                        } else {
                                            image.close()
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                    }
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Text("Capturar")
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Permissão de câmera necessária")
                    }
                }
            } else {
                // Revisão: usuário confirma o que foi lido antes de salvar
                if (isAiLoading) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Text("Analisando com IA...", modifier = Modifier.padding(top = 16.dp))
                    }
                } else if (parsedLines.isEmpty()) {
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
                        items(parsedLines) { line ->
                            ListItem(
                                headlineContent = { Text(line.productName) },
                                trailingContent = { Text("R$ %.2f".format(line.price)) }
                            )
                        }
                    }
                    Button(
                        enabled = store.isNotBlank(),
                        onClick = {
                            val text = rawText
                            val storeName = store.trim()
                            parsedLines.forEach { line ->
                                PriceRepository.add(
                                    PriceEntry(
                                        productName = line.productName,
                                        price = line.price,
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
                        Text("Salvar ${parsedLines.size} itens")
                    }
                }
            }
        }
    }
}
