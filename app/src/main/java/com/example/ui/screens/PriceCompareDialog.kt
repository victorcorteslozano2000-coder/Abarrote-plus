package com.example.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.*
import com.example.ui.viewmodel.MainViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PriceCompareDialog(
    onDismiss: () -> Unit,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val products by viewModel.allProducts.collectAsState(initial = emptyList())
    val config by viewModel.businessConfig.collectAsState(initial = BusinessConfig())

    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)

    // Flow State
    var activeSubTab by remember { mutableStateOf(0) } // 0 = Cámara, 1 = Buscar / Simular
    var isComparing by remember { mutableStateOf(false) }
    var comparisonResult by remember { mutableStateOf<PriceComparisonResult?>(null) }
    var searchProductQuery by remember { mutableStateOf("") }
    var selectedProductForCompare by remember { mutableStateOf<Product?>(null) }

    // Manual input fallback fields
    var manualName by remember { mutableStateOf("") }
    var manualPrice by remember { mutableStateOf("") }

    val currencyFormatter = remember(config?.currencySymbol) {
        val format = NumberFormat.getCurrencyInstance(Locale("es", "MX"))
        format.currency = Currency.getInstance("MXN")
        format
    }

    fun formatMoney(amount: Double): String {
        val symbol = config?.currencySymbol ?: "$"
        val formatted = currencyFormatter.format(amount)
        return formatted.replace("$", symbol)
    }

    // Trigger Price Comparison via Gemini API
    fun runPriceCompare(name: String, barcode: String?, price: Double) {
        isComparing = true
        comparisonResult = null
        scope.launch {
            try {
                val res = AiPriceService.comparePrice(name, barcode, price)
                comparisonResult = res
            } catch (e: Exception) {
                Toast.makeText(context, "Error al comparar precios: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                isComparing = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "IA",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Escáner de Precios IA",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Compara tus precios con el mercado usando IA",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // If not comparing and no result, show scanning setup
                if (!isComparing && comparisonResult == null) {
                    // Option selector tabs (Camera vs Simulation/Manual selection)
                    TabRow(
                        selectedTabIndex = activeSubTab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        Tab(
                            selected = activeSubTab == 0,
                            onClick = { activeSubTab = 0 },
                            text = { Text("Escanear con Cámara", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        )
                        Tab(
                            selected = activeSubTab == 1,
                            onClick = { activeSubTab = 1 },
                            text = { Text("Buscar / Ingreso Manual", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (activeSubTab == 0) {
                        // --- CAMERA PREVIEW MODE ---
                        if (cameraPermissionState.status.isGranted) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                // Real CameraX preview
                                val lifecycleOwner = LocalLifecycleOwner.current
                                AndroidView(
                                    factory = { ctx ->
                                        PreviewView(ctx).apply {
                                            scaleType = PreviewView.ScaleType.FILL_CENTER
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    update = { previewView ->
                                        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                        cameraProviderFuture.addListener({
                                            val cameraProvider = cameraProviderFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                                            try {
                                                cameraProvider.unbindAll()
                                                cameraProvider.bindToLifecycle(
                                                    lifecycleOwner,
                                                    cameraSelector,
                                                    preview
                                                )
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }, ContextCompat.getMainExecutor(context))
                                    }
                                )

                                // Green scanner overlay box
                                Box(
                                    modifier = Modifier
                                        .size(width = 280.dp, height = 180.dp)
                                        .border(2.dp, Color.Green, RoundedCornerShape(12.dp))
                                ) {
                                    // Animated laser scanner red line
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(Color.Red)
                                            .align(Alignment.Center)
                                    )
                                }

                                // Quick Simulate Capture Button on camera overlay
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 16.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (products.isNotEmpty()) {
                                                val randProduct = products.random()
                                                Toast.makeText(context, "Captura Simulada: ${randProduct.name}", Toast.LENGTH_SHORT).show()
                                                runPriceCompare(randProduct.name, randProduct.barcode, randProduct.sellingPrice)
                                            } else {
                                                Toast.makeText(context, "Registra productos en inventario primero", Toast.LENGTH_LONG).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(Icons.Default.PhotoCamera, "Capturar")
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Simular Captura")
                                    }
                                }
                            }
                        } else {
                            // Camera permission not granted
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Default.PhotoCamera, "Cámara", modifier = Modifier.size(64.dp), tint = Color.Gray)
                                    Text(
                                        "Se necesita permiso de cámara para el escaneo de códigos.",
                                        textAlign = TextAlign.Center,
                                        color = Color.DarkGray
                                    )
                                    Button(onClick = { cameraPermissionState.launchPermissionRequest() }) {
                                        Text("Otorgar Permiso")
                                    }
                                    TextButton(onClick = { activeSubTab = 1 }) {
                                        Text("O usar simulación / ingreso manual")
                                    }
                                }
                            }
                        }
                    } else {
                        // --- SIMULATION / MANUAL MODE ---
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                "Selecciona un producto del catálogo para compararlo mediante IA con el mercado local, o ingresa un producto manualmente.",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )

                            // Search bar for catalog products
                            OutlinedTextField(
                                value = searchProductQuery,
                                onValueChange = { searchProductQuery = it },
                                label = { Text("Buscar producto en tu catálogo") },
                                leadingIcon = { Icon(Icons.Default.Search, "Buscar") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Search results
                            val matches = if (searchProductQuery.isEmpty()) {
                                products.take(5)
                            } else {
                                products.filter { it.name.contains(searchProductQuery, ignoreCase = true) }
                            }

                            if (matches.isNotEmpty()) {
                                Text("Resultados en tu Inventario:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .border(1.dp, Color.LightGray, RoundedCornerShape(12.dp))
                                ) {
                                    items(matches) { prod ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedProductForCompare = prod
                                                    runPriceCompare(prod.name, prod.barcode, prod.sellingPrice)
                                                }
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(prod.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                Text("Código: ${prod.barcode} | Cat: ${prod.category}", fontSize = 11.sp, color = Color.Gray)
                                            }
                                            Text(
                                                formatMoney(prod.sellingPrice),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 14.sp
                                            )
                                        }
                                        Divider()
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }

                            // Manual entry fallback
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Ingreso rápido (No catalogado)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = manualName,
                                            onValueChange = { manualName = it },
                                            label = { Text("Nombre del Producto") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = manualPrice,
                                            onValueChange = { manualPrice = it },
                                            label = { Text("Precio actual") },
                                            modifier = Modifier.width(100.dp),
                                            singleLine = true
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val p = manualPrice.toDoubleOrNull()
                                            if (manualName.trim().isEmpty() || p == null) {
                                                Toast.makeText(context, "Ingresa un nombre y precio de venta válidos", Toast.LENGTH_SHORT).show()
                                                return@Button
                                            }
                                            runPriceCompare(manualName, null, p)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, "Comparar")
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Comparar Producto Manual")
                                    }
                                }
                            }
                        }
                    }
                } else if (isComparing) {
                    // --- LOADING COMPARING SCREEN ---
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 4.dp, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "La Inteligencia Artificial está buscando precios del mercado en tiempo real...",
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Text(
                                "Consultando supermercados, farmacias y tiendas en línea con Gemini...",
                                fontSize = 12.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // --- COMPARISON RESULT SCREEN ---
                    val result = comparisonResult
                    if (result != null) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Comparison Banner Indicator
                            val comparisonBadgeColor = when (result.comparison) {
                                "above" -> Color(0xFFC62828)
                                "below" -> Color(0xFF2E7D32)
                                "inline" -> MaterialTheme.colorScheme.primary
                                else -> Color.Gray
                            }

                            val comparisonBadgeLabel = when (result.comparison) {
                                "above" -> "Tu precio está POR ENCIMA del mercado"
                                "below" -> "Tu precio está POR DEBAJO del mercado"
                                "inline" -> "Tu precio está EN LÍNEA con el mercado"
                                else -> "Resultado de la Comparación"
                            }

                            val comparisonIcon = when (result.comparison) {
                                "above" -> Icons.Default.ArrowCircleUp
                                "below" -> Icons.Default.ArrowCircleDown
                                "inline" -> Icons.Default.CheckCircle
                                else -> Icons.Default.Info
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = comparisonBadgeColor.copy(alpha = 0.1f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(comparisonIcon, "Badge", tint = comparisonBadgeColor, modifier = Modifier.size(24.dp))
                                    Text(
                                        comparisonBadgeLabel,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = comparisonBadgeColor
                                    )
                                }
                            }

                            // Main Price comparison card (AbarroControl vs Market average)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        result.productName,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(horizontalAlignment = Alignment.Start) {
                                            Text("Tu Precio:", fontSize = 12.sp, color = Color.Gray)
                                            val activePrice = selectedProductForCompare?.sellingPrice ?: manualPrice.toDoubleOrNull() ?: 0.0
                                            Text(
                                                formatMoney(activePrice),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 24.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Promedio de Mercado:", fontSize = 12.sp, color = Color.Gray)
                                            Text(
                                                formatMoney(result.marketAverage),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 24.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            // Market references breakdown
                            Text("Precios detectados en comercios:", fontWeight = FontWeight.Bold, fontSize = 12.sp)

                            if (result.prices.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("No se detallaron tiendas, solo se calculó el promedio.", color = Color.Gray, fontSize = 12.sp)
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    items(result.prices) { ref ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp, horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.secondary)
                                                )
                                                Text(ref.source, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                            }
                                            Text(
                                                formatMoney(ref.price),
                                                fontWeight = FontWeight.Bold,
                                                color = Color.DarkGray,
                                                fontSize = 14.sp
                                            )
                                        }
                                        Divider()
                                    }
                                }
                            }

                            // Justification Text Box
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.TipsAndUpdates, "Tips", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Text("Análisis y Consejo de la IA:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        result.justification,
                                        fontSize = 12.sp,
                                        color = Color.DarkGray,
                                        lineHeight = 16.sp
                                    )
                                }
                            }

                            // Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        comparisonResult = null
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Replay, "Volver")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Escanear Otro")
                                }

                                if (selectedProductForCompare != null && result.comparison != "error") {
                                    val currentProd = selectedProductForCompare!!
                                    Button(
                                        onClick = {
                                            // Suggest quick update in DB to match market average!
                                            viewModel.saveProduct(
                                                id = currentProd.id,
                                                barcode = currentProd.barcode,
                                                name = currentProd.name,
                                                category = currentProd.category,
                                                providerId = currentProd.providerId,
                                                cost = currentProd.cost,
                                                sellingPrice = result.marketAverage,
                                                stock = currentProd.stock,
                                                minStockAlert = currentProd.minStockAlert,
                                                photoUri = currentProd.photoUri
                                            )
                                            Toast.makeText(context, "Precio actualizado a ${formatMoney(result.marketAverage)}", Toast.LENGTH_SHORT).show()
                                            onDismiss()
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(Icons.Default.PriceCheck, "Ajustar")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Ajustar a Mercado")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
