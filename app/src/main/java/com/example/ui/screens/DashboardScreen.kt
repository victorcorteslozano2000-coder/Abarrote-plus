package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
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
import com.example.data.BusinessConfig
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToSales: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToExpenses: () -> Unit,
    onNavigateToSuppliers: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    
    val kpis by viewModel.dailyKPIs.collectAsState()
    val lowStockList by viewModel.lowStockProducts.collectAsState(initial = emptyList())
    val supplierVisits by viewModel.supplierVisitsToday.collectAsState(initial = emptyList())
    val biRecommendations by viewModel.biRecommendations.collectAsState(initial = emptyList())
    val config by viewModel.businessConfig.collectAsState(initial = BusinessConfig())
    val periodicReport by viewModel.periodicReport.collectAsState()
    val valuedInventory by viewModel.valuedInventory.collectAsState()
    val priceAlertProducts by viewModel.priceAlertProducts.collectAsState()

    var showSettingsDialog by remember { mutableStateOf(false) }
    var showReportsDialog by remember { mutableStateOf(false) }
    var showAiConsultantDialog by remember { mutableStateOf(false) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = "Store",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = config?.businessName ?: "AbarroControl",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showReportsDialog = true }) {
                        Icon(Icons.Default.Assessment, contentDescription = "Reportes", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Configuración", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // --- DAILY SUMMARY CARD ---
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Resumen del Día",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TrendingUp, "Ventas", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ventas", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                Text(
                                    text = formatMoney(kpis.salesAmount),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.MonetizationOn, "Ganancia", tint = Color(0xFF388E3C), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ganancia", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                Text(
                                    text = formatMoney(kpis.profitAmount),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF388E3C)
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TrendingDown, "Gastos", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Gastos", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                Text(
                                    text = formatMoney(kpis.expensesAmount),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // --- QUICK ACCESS BUTTONS ---
            item {
                Text(
                    text = "Acceso Rápido",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onNavigateToSales,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.PointOfSale, contentDescription = "Nueva Venta")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Vender", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }

                    Button(
                        onClick = onNavigateToInventory,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.AddBox, contentDescription = "Inventario")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Producto", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }

                    Button(
                        onClick = onNavigateToExpenses,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Payments, contentDescription = "Gasto")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Gasto", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }
                }
            }

            // --- NOTIFICATIONS & WARNINGS ---
            if (lowStockList.isNotEmpty() || supplierVisits.isNotEmpty() || priceAlertProducts.isNotEmpty()) {
                item {
                    Text(
                        text = "Alertas y Recordatorios",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                // Low Stock Warn
                if (lowStockList.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, "Bajo Stock", tint = Color(0xFFEF6C00))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "Productos con bajo stock (${lowStockList.size})",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFE65100),
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        "Los siguientes productos están por agotarse: ${lowStockList.take(3).joinToString { it.name }}...",
                                        fontSize = 12.sp,
                                        color = Color(0xFF5D4037)
                                    )
                                }
                            }
                        }
                    }
                }

                // Supplier Price Alerts
                if (priceAlertProducts.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.TrendingUp, "Alerta Costos", tint = Color(0xFFC62828))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "Incremento de precio de compra (${priceAlertProducts.size})",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB71C1C),
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        "Productos comprados a un precio mayor al anterior: ${priceAlertProducts.take(2).joinToString { it.name }}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF3E2723)
                                    )
                                }
                            }
                        }
                    }
                }

                // Supplier Visit Calendar Today
                if (supplierVisits.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CalendarToday, "Visita Proveedor", tint = Color(0xFF2E7D32))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "Visitas de Proveedores Hoy (${supplierVisits.size})",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1B5E20),
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        "Proveedores que visitan hoy: ${supplierVisits.joinToString { it.name }}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF1B5E20)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- BUSINESS INTELLIGENCE SECTION ---
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.Lightbulb,
                        contentDescription = "BI",
                        tint = Color(0xFFFBC02D),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Inteligencia de Negocio",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAiConsultantDialog = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, "Consultor IA", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Consultor de Negocios Gemini IA ✨",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "Recibe consejos de abasto, análisis de precios sugeridos y temporadas de venta para tus productos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            "Abrir",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (biRecommendations.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Por el momento, no hay recomendaciones de reabastecimiento. ¡Tus niveles de inventario se ven bien!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.DarkGray,
                            modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(biRecommendations.take(3)) { rec ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.ShoppingCartCheckout, contentDescription = "Surtir", tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.product.name,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = rec.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Surtir +${rec.recommendedQty}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Est: ${formatMoney(rec.estimatedCost)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- REPORTS DIALOG ---
    if (showReportsDialog) {
        Dialog(onDismissRequest = { showReportsDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                LazyColumn(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Reportes y Estadísticas",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { showReportsDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar")
                            }
                        }
                    }

                    // PERIODIC REPORTS
                    item {
                        Text("Métricas de Ventas y Ganancias", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReportItemRow(
                                title = "Esta Semana",
                                sales = formatMoney(periodicReport.weekSales),
                                expenses = formatMoney(periodicReport.weekExpenses),
                                profit = formatMoney(periodicReport.weekProfit)
                            )
                            Divider()
                            ReportItemRow(
                                title = "Este Mes",
                                sales = formatMoney(periodicReport.monthSales),
                                expenses = formatMoney(periodicReport.monthExpenses),
                                profit = formatMoney(periodicReport.monthProfit)
                            )
                            Divider()
                            ReportItemRow(
                                title = "Este Año",
                                sales = formatMoney(periodicReport.yearSales),
                                expenses = formatMoney(periodicReport.yearExpenses),
                                profit = formatMoney(periodicReport.yearProfit)
                            )
                        }
                    }

                    // INVENTORY VALUATION
                    item {
                        Text("Valoración del Inventario", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }

                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))
                                .padding(12.dp)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Costo Total (Compra):", style = MaterialTheme.typography.bodyMedium)
                                Text(formatMoney(valuedInventory.totalCost), fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Valor de Venta Total:", style = MaterialTheme.typography.bodyMedium)
                                Text(formatMoney(valuedInventory.totalValue), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Utilidad Potencial:", style = MaterialTheme.typography.bodyMedium)
                                Text(formatMoney(valuedInventory.potentialProfit), fontWeight = FontWeight.Bold, color = Color(0xFF388E3C))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Piezas en Existencia:", style = MaterialTheme.typography.bodyMedium)
                                Text("${valuedInventory.totalItemsCount} uds", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // EXPORT OPTIONS
                    item {
                        Button(
                            onClick = {
                                try {
                                    val csvContent = buildString {
                                        append("Reporte de Tienda - AbarroControl\n")
                                        append("Fecha de generacion: ${Date()}\n\n")
                                        append("Metrica,Ventas,Gastos,Ganancia\n")
                                        append("Semanal,${periodicReport.weekSales},${periodicReport.weekExpenses},${periodicReport.weekProfit}\n")
                                        append("Mensual,${periodicReport.monthSales},${periodicReport.monthExpenses},${periodicReport.monthProfit}\n")
                                        append("Anual,${periodicReport.yearSales},${periodicReport.yearExpenses},${periodicReport.yearProfit}\n\n")
                                        append("Inventario,Costo Total,Valor Venta Total,Ganancia Potencial,Total Piezas\n")
                                        append("Valorado,${valuedInventory.totalCost},${valuedInventory.totalValue},${valuedInventory.potentialProfit},${valuedInventory.totalItemsCount}\n")
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Reporte AbarroControl")
                                        putExtra(Intent.EXTRA_TEXT, csvContent)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Exportar Reporte (Excel/CSV)"))
                                    Toast.makeText(context, "Listo para exportar reporte", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Exportar")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exportar a CSV / Excel")
                        }
                    }
                }
            }
        }
    }

    // --- SETTINGS DIALOG ---
    if (showSettingsDialog) {
        Dialog(onDismissRequest = { showSettingsDialog = false }) {
            var bName by remember { mutableStateOf(config?.businessName ?: "") }
            var tPct by remember { mutableStateOf(config?.taxPercentage?.toString() ?: "16.0") }
            var cSym by remember { mutableStateOf(config?.currencySymbol ?: "$") }
            var isDark by remember { mutableStateOf(config?.isDarkTheme ?: false) }

            var backupTextToImport by remember { mutableStateOf("") }
            var showBackupInput by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                LazyColumn(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Configuración",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { showSettingsDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar")
                            }
                        }
                    }

                    // Shop name
                    item {
                        OutlinedTextField(
                            value = bName,
                            onValueChange = { bName = it },
                            label = { Text("Nombre del Negocio") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Taxes & Currency
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = tPct,
                                onValueChange = { tPct = it },
                                label = { Text("Impuestos (%)") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cSym,
                                onValueChange = { cSym = it },
                                label = { Text("Moneda") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Theme
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tema Oscuro", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = isDark,
                                onCheckedChange = { isDark = it }
                            )
                        }
                    }

                    // Backup & Restore Action buttons
                    item {
                        Text("Respaldar Datos (Offline)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Backup Share
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        try {
                                            val jsonString = viewModel.getFullBackupJson()
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_SUBJECT, "AbarroControl_Respaldo")
                                                putExtra(Intent.EXTRA_TEXT, jsonString)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Guardar Respaldo"))
                                            Toast.makeText(context, "Respaldo generado con éxito", Toast.LENGTH_SHORT).show()
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = "Respaldar")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Respaldar", fontSize = 12.sp)
                            }

                            // Restore
                            Button(
                                onClick = {
                                    showBackupInput = !showBackupInput
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = "Restaurar")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Restaurar", fontSize = 12.sp)
                            }
                        }
                    }

                    if (showBackupInput) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = backupTextToImport,
                                    onValueChange = { backupTextToImport = it },
                                    label = { Text("Pega el texto del respaldo") },
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 5
                                )
                                Button(
                                    onClick = {
                                        if (backupTextToImport.trim().isEmpty()) {
                                            Toast.makeText(context, "Ingresa un respaldo válido", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        viewModel.restoreBackup(
                                            jsonString = backupTextToImport,
                                            onSuccess = {
                                                Toast.makeText(context, "Datos restaurados con éxito", Toast.LENGTH_SHORT).show()
                                                showBackupInput = false
                                                showSettingsDialog = false
                                            },
                                            onError = { err ->
                                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                            }
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Aplicar Restauración")
                                }
                            }
                        }
                    }

                    // Save settings
                    item {
                        Button(
                            onClick = {
                                val taxDouble = tPct.toDoubleOrNull() ?: 16.0
                                viewModel.updateBusinessConfig(
                                    BusinessConfig(
                                        id = 1,
                                        businessName = bName,
                                        taxPercentage = taxDouble,
                                        currencySymbol = cSym,
                                        isDarkTheme = isDark
                                    )
                                )
                                showSettingsDialog = false
                                Toast.makeText(context, "Configuración guardada", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Guardar Configuración")
                        }
                    }
                }
            }
        }

        if (showAiConsultantDialog) {
            AiConsultantDialog(
                onDismiss = { showAiConsultantDialog = false },
                viewModel = viewModel
            )
        }
    }
}

@Composable
fun ReportItemRow(
    title: String,
    sales: String,
    expenses: String,
    profit: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Ventas: $sales", fontSize = 13.sp)
            Text("Gastos: $expenses", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            Text("Utilidad: $profit", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF388E3C))
        }
    }
}
