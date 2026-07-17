package com.example.ui.screens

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
import com.example.data.Product
import com.example.data.Sale
import com.example.ui.viewmodel.MainViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val config by viewModel.businessConfig.collectAsState(initial = BusinessConfig())
    val products by viewModel.allProducts.collectAsState(initial = emptyList())
    val cartItems by viewModel.cartItems.collectAsState()
    val cartTotal by viewModel.cartTotal.collectAsState()
    val salesHistory by viewModel.allSales.collectAsState(initial = emptyList())

    var activeTab by remember { mutableStateOf(0) } // 0 = Nueva Venta, 1 = Historial
    var searchQuery by remember { mutableStateOf("") }
    var barcodeInput by remember { mutableStateOf("") }
    
    var selectedPaymentMethod by remember { mutableStateOf("Efectivo") }
    var selectedSaleForDetails by remember { mutableStateOf<Sale?>(null) }
    var showSaleDetailsDialog by remember { mutableStateOf(false) }
    var showPriceScannerSales by remember { mutableStateOf(false) }
    var showCameraBarcodeScanner by remember { mutableStateOf(false) }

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
                title = { Text("Módulo de Ventas", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary),
                actions = {
                    IconButton(onClick = { showPriceScannerSales = true }) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Comparador de Precios IA",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Tabs
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Nueva Venta", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.AddShoppingCart, contentDescription = "Nueva Venta") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Historial", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.History, contentDescription = "Historial") }
                )
            }

            if (activeTab == 0) {
                // --- NUEVA VENTA TAB ---
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Barcode Search Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = barcodeInput,
                            onValueChange = { barcodeInput = it },
                            label = { Text("Código de Barras") },
                            placeholder = { Text("Escribe o escanea código") },
                            leadingIcon = {
                                IconButton(onClick = { showCameraBarcodeScanner = true }) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Escanear con Cámara",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        
                        Button(
                            onClick = {
                                val barcodeToFind = barcodeInput.trim()
                                if (barcodeToFind.isEmpty()) {
                                    Toast.makeText(context, "Escribe un código primero", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val foundProduct = products.find { it.barcode == barcodeToFind }
                                if (foundProduct != null) {
                                    if (foundProduct.stock <= 0) {
                                        Toast.makeText(context, "Producto sin existencias", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.addToCart(foundProduct)
                                        barcodeInput = ""
                                        Toast.makeText(context, "Agregado: ${foundProduct.name}", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(context, "Código no registrado en inventario", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(56.dp)
                        ) {
                            Text("Cargar")
                        }

                        // Simulator scan helper button
                        IconButton(
                            onClick = {
                                // Select a random product's barcode from catalog to simulate physical camera scanning!
                                val activeProductsWithStock = products.filter { it.stock > 0 }
                                if (activeProductsWithStock.isNotEmpty()) {
                                    val randomProd = activeProductsWithStock.random()
                                    barcodeInput = randomProd.barcode
                                    Toast.makeText(context, "Simulando escaneo de: ${randomProd.name}", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Agrega productos con stock al inventario primero", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(Icons.Default.FlashOn, contentDescription = "Simular Escaneo", tint = Color(0xFFFBC02D))
                        }
                    }

                    // Product Lookup Search Auto-complete
                    var isSearchDropdownOpen by remember { mutableStateOf(false) }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { 
                                searchQuery = it
                                isSearchDropdownOpen = it.isNotEmpty()
                            },
                            label = { Text("Buscar por nombre") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { 
                                        searchQuery = ""
                                        isSearchDropdownOpen = false
                                    }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Borrar")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isSearchDropdownOpen) {
                            val filtered = products.filter { 
                                it.name.contains(searchQuery, ignoreCase = true) || 
                                it.category.contains(searchQuery, ignoreCase = true)
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                if (filtered.isEmpty()) {
                                    Box(modifier = Modifier.padding(16.dp)) {
                                        Text("Sin resultados")
                                    }
                                } else {
                                    LazyColumn {
                                        items(filtered) { prod ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        if (prod.stock <= 0) {
                                                            Toast.makeText(context, "Producto sin existencia", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            viewModel.addToCart(prod)
                                                            searchQuery = ""
                                                            isSearchDropdownOpen = false
                                                        }
                                                    }
                                                    .padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(prod.name, fontWeight = FontWeight.Bold)
                                                    Text("Stock: ${prod.stock} uds | Cat: ${prod.category}", fontSize = 12.sp, color = Color.Gray)
                                                }
                                                Text(formatMoney(prod.sellingPrice), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Divider()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Cart Items Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Carrito de Compras",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (cartItems.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearCart() }) {
                                Text("Vaciar", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    // Cart Items List
                    if (cartItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1.0f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.ShoppingCart, "Empty Cart", modifier = Modifier.size(64.dp), tint = Color.LightGray)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("El carrito está vacío", color = Color.Gray)
                                Text("Busca o escanea un producto para agregarlo", fontSize = 12.sp, color = Color.LightGray)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(cartItems) { (product, quantity) ->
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(product.name, fontWeight = FontWeight.Bold)
                                            Text("${formatMoney(product.sellingPrice)} c/u", fontSize = 12.sp, color = Color.Gray)
                                            Text("Subtotal: ${formatMoney(product.sellingPrice * quantity)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            IconButton(
                                                onClick = { viewModel.updateCartQty(product, quantity - 1) },
                                                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                            ) {
                                                Icon(Icons.Default.Remove, contentDescription = "Menos", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            
                                            Text(
                                                quantity.toString(),
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.widthIn(min = 24.dp),
                                                textAlign = TextAlign.Center
                                            )

                                            IconButton(
                                                onClick = { 
                                                    if (quantity + 1 > product.stock) {
                                                        Toast.makeText(context, "Stock máximo alcanzado", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        viewModel.updateCartQty(product, quantity + 1) 
                                                    }
                                                },
                                                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = "Mas", tint = MaterialTheme.colorScheme.primary)
                                            }

                                            IconButton(onClick = { viewModel.removeFromCart(product) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Total & Checkout controls
                    if (cartItems.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Método de Pago:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val options = listOf("Efectivo", "Tarjeta", "Transferencia")
                                        options.forEach { option ->
                                            FilterChip(
                                                selected = selectedPaymentMethod == option,
                                                onClick = { selectedPaymentMethod = option },
                                                label = { Text(option) }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("TOTAL A COBRAR:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        formatMoney(cartTotal),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        viewModel.checkout(
                                            paymentMethod = selectedPaymentMethod,
                                            onSuccess = {
                                                Toast.makeText(context, "Venta realizada con éxito", Toast.LENGTH_SHORT).show()
                                            },
                                            onError = { err ->
                                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                            }
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Cobrar")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Cobrar y Completar Venta")
                                }
                            }
                        }
                    }
                }
            } else {
                // --- HISTORIAL TAB ---
                if (salesHistory.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Info, "Sin ventas", modifier = Modifier.size(64.dp), tint = Color.LightGray)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("No hay ventas registradas aún", color = Color.Gray)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(salesHistory) { sale ->
                            val isCancelled = sale.status == "Cancelada"
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedSaleForDetails = sale
                                        showSaleDetailsDialog = true
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isCancelled) Color(0xFFFFEBEE) else MaterialTheme.colorScheme.surface
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            "Folio Venta #${sale.id}",
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCancelled) Color.Gray else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(sale.timestamp)),
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                        Text("Método: ${sale.paymentMethod}", fontSize = 12.sp, color = Color.DarkGray)
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            formatMoney(sale.totalAmount),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isCancelled) Color.Gray else Color(0xFF388E3C)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (isCancelled) Color.Red.copy(alpha = 0.1f) else Color(0xFFE8F5E9))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                sale.status,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCancelled) Color.Red else Color(0xFF2E7D32)
                                            )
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

    // --- SALE DETAILS & CANCELLATION DIALOG ---
    if (showSaleDetailsDialog && selectedSaleForDetails != null) {
        val sale = selectedSaleForDetails!!
        val saleItemsFlow = remember(sale.id) { viewModel.getSaleItemsForSale(sale.id) }
        val saleItems by saleItemsFlow.collectAsState(initial = emptyList())

        Dialog(onDismissRequest = { showSaleDetailsDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Detalles de Venta #${sale.id}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { showSaleDetailsDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar")
                        }
                    }

                    Text("Fecha: ${SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(sale.timestamp))}")
                    Text("Método de Pago: ${sale.paymentMethod}")
                    Text("Estado: ${sale.status}", fontWeight = FontWeight.Bold, color = if (sale.status == "Cancelada") Color.Red else Color(0xFF2E7D32))

                    Divider()
                    Text("Productos vendidos:", fontWeight = FontWeight.Bold)

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(saleItems) { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${item.quantity} x ${item.productName}", modifier = Modifier.weight(1f))
                                Text(formatMoney(item.unitPrice * item.quantity), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Divider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total:", fontWeight = FontWeight.Bold)
                        Text(formatMoney(sale.totalAmount), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }

                    // Cancel sale action
                    if (sale.status != "Cancelada") {
                        Button(
                            onClick = {
                                viewModel.cancelSale(sale.id)
                                showSaleDetailsDialog = false
                                Toast.makeText(context, "Venta cancelada e inventario restablecido", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = "Cancelar Venta")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cancelar Venta y Revertir Stock")
                        }
                    }
                }
            }
        }
    }

    if (showPriceScannerSales) {
        PriceCompareDialog(
            onDismiss = { showPriceScannerSales = false },
            viewModel = viewModel
        )
    }

    if (showCameraBarcodeScanner) {
        BarcodeScannerDialog(
            onDismiss = { showCameraBarcodeScanner = false },
            onBarcodeScanned = { barcode ->
                showCameraBarcodeScanner = false
                val foundProduct = products.find { it.barcode == barcode.trim() }
                if (foundProduct != null) {
                    if (foundProduct.stock <= 0) {
                        Toast.makeText(context, "Producto sin existencias: ${foundProduct.name}", Toast.LENGTH_LONG).show()
                    } else {
                        viewModel.addToCart(foundProduct)
                        Toast.makeText(context, "Agregado: ${foundProduct.name}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Código no registrado: $barcode", Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}
