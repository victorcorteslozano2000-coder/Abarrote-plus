package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiConsultantDialog(
    onDismiss: () -> Unit,
    viewModel: MainViewModel,
    initialProduct: Product? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val products by viewModel.allProducts.collectAsState(initial = emptyList())
    val lowStockProducts by viewModel.lowStockProducts.collectAsState(initial = emptyList())
    val config by viewModel.businessConfig.collectAsState(initial = BusinessConfig())

    var activeTab by remember { mutableStateOf(if (initialProduct != null) 1 else 0) } // 0 = Reabastecimiento, 1 = Producto Unitario

    // Replenishment state
    var isLoadingReplenishment by remember { mutableStateOf(false) }
    var replenishmentResult by remember { mutableStateOf<ReplenishmentAdvice?>(null) }

    // Product state
    var selectedProduct by remember { mutableStateOf<Product?>(initialProduct) }
    var isAnalyzingProduct by remember { mutableStateOf(false) }
    var productOpinionResult by remember { mutableStateOf<ProductAiOpinion?>(null) }

    // Trigger General Replenishment Analysis
    fun loadReplenishmentAdvice() {
        if (products.isEmpty()) {
            Toast.makeText(context, "No tienes productos en tu catálogo para analizar", Toast.LENGTH_SHORT).show()
            return
        }
        isLoadingReplenishment = true
        replenishmentResult = null
        scope.launch {
            try {
                val lowStockSummary = lowStockProducts.joinToString("\n") { 
                    "- ${it.name} (Categoría: ${it.category}, Stock Actual: ${it.stock} / Alerta: ${it.minStockAlert}, Costo: $${it.cost})" 
                }.ifEmpty { "Ninguno" }

                val allProductsSummary = products.take(25).joinToString("\n") { 
                    "- ${it.name} (Categoría: ${it.category}, Stock: ${it.stock}, Costo: $${it.cost}, Precio: $${it.sellingPrice})" 
                }

                val result = AiPriceService.getReplenishmentAdvice(
                    allProductsSummary = allProductsSummary,
                    lowStockProductsSummary = lowStockSummary
                )
                replenishmentResult = result
            } catch (e: Exception) {
                Toast.makeText(context, "Error al generar consultoría: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                isLoadingReplenishment = false
            }
        }
    }

    // Trigger Single Product Analysis
    fun loadProductAnalysis(product: Product) {
        isAnalyzingProduct = true
        productOpinionResult = null
        scope.launch {
            try {
                val result = AiPriceService.getProductAiOpinion(
                    productName = product.name,
                    category = product.category,
                    cost = product.cost,
                    sellingPrice = product.sellingPrice,
                    stock = product.stock,
                    minStock = product.minStockAlert
                )
                productOpinionResult = result
            } catch (e: Exception) {
                Toast.makeText(context, "Error de análisis de producto: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                isAnalyzingProduct = false
            }
        }
    }

    // Automatically load general replenishment advice if tab is active and we don't have it
    LaunchedEffect(activeTab) {
        if (activeTab == 0 && replenishmentResult == null && !isLoadingReplenishment) {
            loadReplenishmentAdvice()
        }
    }

    // Automatically load single product analysis if selected initially
    LaunchedEffect(selectedProduct) {
        selectedProduct?.let {
            loadProductAnalysis(it)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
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
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Consultor IA",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Consultor de Negocios IA",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Powered by Gemini 3.5",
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

                // Tabs
                TabRow(selectedTabIndex = activeTab) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Reabastecer Tienda", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.LocalShipping, contentDescription = "Surtido") }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Precio y Temporada", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.PriceCheck, contentDescription = "Precios") }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (activeTab == 0) {
                        // --- GENERAL REPLENISHMENT TAB ---
                        if (isLoadingReplenishment) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text("Analizando tu inventario con Gemini...", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        } else if (replenishmentResult != null) {
                            val result = replenishmentResult!!
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Urgency Banner
                                item {
                                    val urgencyColor = when (result.urgencyLevel.lowercase()) {
                                        "alto" -> Color(0xFFD32F2F)
                                        "medio" -> Color(0xFFEF6C00)
                                        else -> Color(0xFF388E3C)
                                    }
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = urgencyColor.copy(alpha = 0.08f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Warning,
                                                "Urgencia",
                                                tint = urgencyColor,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    "Urgencia de Reabastecimiento: ${result.urgencyLevel.uppercase()}",
                                                    fontWeight = FontWeight.Bold,
                                                    color = urgencyColor,
                                                    fontSize = 14.sp
                                                )
                                                Text(
                                                    "Gemini ha revisado tus niveles y recomienda surtir con esta prioridad.",
                                                    fontSize = 12.sp,
                                                    color = Color.DarkGray
                                                )
                                            }
                                        }
                                    }
                                }

                                // Executive Summary
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                "Resumen de Diagnóstico",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = result.summary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                // Specific suggestions header
                                if (result.buyingSuggestions.isNotEmpty()) {
                                    item {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Recommend, "Sugeridos", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                "Productos sugeridos a comprar",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                    }

                                    items(result.buyingSuggestions) { suggestion ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = borderModifier()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        suggestion.productName,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    AssistChip(
                                                        onClick = { },
                                                        label = { Text(suggestion.recommendedAction, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                                        colors = AssistChipDefaults.assistChipColors(
                                                            labelColor = MaterialTheme.colorScheme.primary
                                                        )
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    suggestion.reason,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.Gray
                                                )
                                            }
                                        }
                                    }
                                }

                                // General strategy tips
                                if (result.generalTips.isNotEmpty()) {
                                    item {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)),
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(16.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Lightbulb, "Consejos", tint = MaterialTheme.colorScheme.primary)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        "Estrategia de Abasto y Negociación",
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = result.generalTips,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }

                                // Force Refresh button
                                item {
                                    OutlinedButton(
                                        onClick = { loadReplenishmentAdvice() },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, "Recargar")
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Volver a Analizar")
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Button(onClick = { loadReplenishmentAdvice() }) {
                                    Text("Generar Análisis de Surtido")
                                }
                            }
                        }
                    } else {
                        // --- SINGLE PRODUCT ANALYSIS TAB ---
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Product Selector
                            var showProductDropdown by remember { mutableStateOf(false) }

                            ExposedDropdownMenuBox(
                                expanded = showProductDropdown,
                                onExpandedChange = { showProductDropdown = !showProductDropdown }
                            ) {
                                OutlinedTextField(
                                    value = selectedProduct?.name ?: "Seleccionar un producto para analizar",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Producto de catálogo") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showProductDropdown) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                ExposedDropdownMenu(
                                    expanded = showProductDropdown,
                                    onDismissRequest = { showProductDropdown = false }
                                ) {
                                    products.forEach { prod ->
                                        DropdownMenuItem(
                                            text = { Text(prod.name) },
                                            onClick = {
                                                selectedProduct = prod
                                                showProductDropdown = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (selectedProduct == null) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            Icons.Default.PriceCheck,
                                            "Selecciona",
                                            modifier = Modifier.size(56.dp),
                                            tint = Color.LightGray
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            "Selecciona un producto arriba para recibir la opinión inteligente de precios y estacionalidad de Gemini.",
                                            textAlign = TextAlign.Center,
                                            color = Color.Gray,
                                            modifier = Modifier.padding(horizontal = 24.dp)
                                        )
                                    }
                                }
                            } else {
                                val currentProduct = selectedProduct!!
                                if (isAnalyzingProduct) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.height(16.dp))
                                            Text(
                                                "Gemini está estimando el mejor precio y temporada...",
                                                color = Color.Gray,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                } else if (productOpinionResult != null) {
                                    val opinion = productOpinionResult!!
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        // Pricing card with Suggested Price
                                        item {
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
                                                shape = RoundedCornerShape(16.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(16.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column {
                                                        Text(
                                                            "Precio Recomendado IA",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            "$${String.format("%.2f", opinion.recommendedPrice)} MXN",
                                                            style = MaterialTheme.typography.headlineMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            "Margen estimado: ${String.format("%.1f", opinion.marginPercentage)}%",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.DarkGray
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(MaterialTheme.colorScheme.primary),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.Default.AttachMoney,
                                                            "Precio sugerido",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(28.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Pricing Opinion
                                        item {
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = borderModifier()
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Analytics, "Precios", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text("Opinión de Precio", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                                    }
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = opinion.pricingOpinion,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }

                                        // Seasonality & When to sell (cuándo venderlo)
                                        item {
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = borderModifier()
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.CalendarMonth, "Estacionalidad", tint = Color(0xFFEF6C00), modifier = Modifier.size(20.dp))
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text("Temporadas y Ventas", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                                    }
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = opinion.seasonality,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }

                                        // Stock Opinion
                                        item {
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = borderModifier()
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Inventory, "Inventario", tint = Color(0xFF388E3C), modifier = Modifier.size(20.dp))
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text("Inventario de Seguridad", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                                    }
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = opinion.stockOpinion,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }

                                        // Re-analyze
                                        item {
                                            OutlinedButton(
                                                onClick = { loadProductAnalysis(currentProduct) },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, "Recargar")
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Recalcular Predicción")
                                            }
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Button(onClick = { loadProductAnalysis(currentProduct) }) {
                                            Text("Generar Análisis para ${currentProduct.name}")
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
}

@Composable
private fun borderModifier(): BorderStroke {
    return BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
}
