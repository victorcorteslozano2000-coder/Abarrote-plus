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
import com.example.data.*
import com.example.ui.viewmodel.MainViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val config by viewModel.businessConfig.collectAsState(initial = BusinessConfig())
    val products by viewModel.allProducts.collectAsState(initial = emptyList())
    val lowStockProducts by viewModel.lowStockProducts.collectAsState(initial = emptyList())
    val suppliers by viewModel.allSuppliers.collectAsState(initial = emptyList())
    val movements by viewModel.allMovements.collectAsState(initial = emptyList())
    val purchasesHistory by viewModel.allPurchases.collectAsState(initial = emptyList())

    val purchaseItems by viewModel.purchaseItems.collectAsState()
    val purchaseTotal by viewModel.purchaseTotal.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0 = Productos, 1 = Registrar Compra, 2 = Movimientos
    var searchQuery by remember { mutableStateOf("") }
    var filterLowStockOnly by remember { mutableStateOf(false) }
    var showCatalogBarcodeScanner by remember { mutableStateOf(false) }

    // Dialog state for Product Add/Edit
    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showPriceScanner by remember { mutableStateOf(false) }
    var showAiConsultantForProduct by remember { mutableStateOf(false) }

    // Purchase Supplier Selection
    var selectedSupplierForPurchase by remember { mutableStateOf<Supplier?>(null) }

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
                title = { Text("Inventario y Suministro", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary),
                actions = {
                    if (activeTab == 0) {
                        IconButton(onClick = { showPriceScanner = true }) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Comparar Precios IA", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                        IconButton(onClick = { 
                            editingProduct = null
                            showProductDialog = true 
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Nuevo Producto", tint = MaterialTheme.colorScheme.onPrimary)
                        }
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
            // Tab Header
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Productos", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.Inventory2, contentDescription = "Productos") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Surtir", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.LocalShipping, contentDescription = "Compras") }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Kardex / Movs", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.History, contentDescription = "Movimientos") }
                )
            }

            if (activeTab == 0) {
                // --- PRODUCT CATALOG TAB ---
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Search Bar and Low Stock Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Buscar producto o código") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Buscar") },
                            trailingIcon = {
                                IconButton(onClick = { showCatalogBarcodeScanner = true }) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Escanear Código",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        
                        IconToggleButton(
                            checked = filterLowStockOnly,
                            onCheckedChange = { filterLowStockOnly = it },
                            colors = IconButtonDefaults.iconToggleButtonColors(
                                containerColor = if (filterLowStockOnly) MaterialTheme.colorScheme.errorContainer else Color.Transparent
                            )
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = "Bajo Stock",
                                tint = if (filterLowStockOnly) MaterialTheme.colorScheme.error else Color.Gray
                            )
                        }
                    }

                    // Product List
                    val filteredProducts = products.filter {
                        val matchesSearch = it.name.contains(searchQuery, ignoreCase = true) || 
                                            it.category.contains(searchQuery, ignoreCase = true) || 
                                            it.barcode.contains(searchQuery, ignoreCase = true)
                        val matchesStockFilter = !filterLowStockOnly || (it.stock <= it.minStockAlert)
                        matchesSearch && matchesStockFilter
                    }

                    if (filteredProducts.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Category, "No products", modifier = Modifier.size(64.dp), tint = Color.LightGray)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("No se encontraron productos", color = Color.Gray)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredProducts) { prod ->
                                val isLowStock = prod.stock <= prod.minStockAlert
                                val hasPriceHike = prod.cost > prod.lastCost

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            editingProduct = prod
                                            showProductDialog = true
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isLowStock) Color(0xFFFFF3E0) else MaterialTheme.colorScheme.surface
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Product Photo Thumbnail / Placeholder
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isLowStock) Color(0xFFFFE0B2) 
                                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (prod.photoUri != null && prod.photoUri.isNotEmpty()) {
                                                // If photo URI exists, show camera/photo icon representing image loaded
                                                Icon(Icons.Default.PhotoCamera, "Photo", tint = MaterialTheme.colorScheme.primary)
                                            } else {
                                                // Generic default matching name letter
                                                Text(
                                                    text = prod.name.take(1).uppercase(),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 20.sp,
                                                    color = if (isLowStock) Color(0xFFE65100) else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(prod.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                                if (hasPriceHike) {
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(Icons.Default.TrendingUp, "Costo mayor", tint = Color.Red, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            Text("Categoría: ${prod.category} | Cód: ${prod.barcode}", fontSize = 12.sp, color = Color.Gray)
                                            
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                                Text("Costo: ${formatMoney(prod.cost)}", fontSize = 12.sp, color = Color.DarkGray)
                                                Text("Precio: ${formatMoney(prod.sellingPrice)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }

                                        // Stock display
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                "${prod.stock} uds",
                                                fontWeight = FontWeight.Bold,
                                                color = if (isLowStock) Color(0xFFE65100) else Color.DarkGray,
                                                fontSize = 16.sp
                                            )
                                            if (isLowStock) {
                                                Text("Por agotarse", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (activeTab == 1) {
                // --- SURTIR / COMPRAS TAB ---
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Registrar Compra a Proveedor",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Supplier Selector
                    var showSupplierDropdown by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showSupplierDropdown = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = selectedSupplierForPurchase?.name ?: "Seleccionar Proveedor",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Default.ArrowDropDown, "Dropdown")
                        }

                        DropdownMenu(
                            expanded = showSupplierDropdown,
                            onDismissRequest = { showSupplierDropdown = false }
                        ) {
                            suppliers.forEach { sup ->
                                DropdownMenuItem(
                                    text = { Text(sup.name) },
                                    onClick = {
                                        selectedSupplierForPurchase = sup
                                        showSupplierDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    // Purchase Items Entry Dialog Trigger (Search and Add to purchase list)
                    var searchProductToPurchaseQuery by remember { mutableStateOf("") }
                    var isPurchaseSearchOpen by remember { mutableStateOf(false) }
                    
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = searchProductToPurchaseQuery,
                            onValueChange = {
                                searchProductToPurchaseQuery = it
                                isPurchaseSearchOpen = it.isNotEmpty()
                            },
                            label = { Text("Buscar producto para surtir") },
                            leadingIcon = { Icon(Icons.Default.AddShoppingCart, "Add item") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isPurchaseSearchOpen) {
                            val purchaseProductsFiltered = products.filter {
                                it.name.contains(searchProductToPurchaseQuery, ignoreCase = true)
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 160.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                LazyColumn {
                                    items(purchaseProductsFiltered) { prod ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    // Add item default quantity = 10, default cost = original cost
                                                    viewModel.addToPurchase(prod, 10, prod.cost)
                                                    searchProductToPurchaseQuery = ""
                                                    isPurchaseSearchOpen = false
                                                    Toast.makeText(context, "Surtido preliminar de: ${prod.name}", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(prod.name, fontWeight = FontWeight.Bold)
                                            Text("Costo: ${formatMoney(prod.cost)}", color = Color.Gray)
                                        }
                                        Divider()
                                    }
                                }
                            }
                        }
                    }

                    // Surtido preliminar items list
                    Text("Lista de Compra", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)

                    if (purchaseItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No hay productos en la lista. Busca arriba.", color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(purchaseItems) { (product, qty, costPrice) ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(product.name, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Qty input text field
                                            var qtyInputText by remember(qty) { mutableStateOf(qty.toString()) }
                                            var costInputText by remember(costPrice) { mutableStateOf(costPrice.toString()) }

                                            OutlinedTextField(
                                                value = qtyInputText,
                                                onValueChange = {
                                                    qtyInputText = it
                                                    val cleanQty = it.toIntOrNull() ?: 1
                                                    viewModel.addToPurchase(product, cleanQty, costInputText.toDoubleOrNull() ?: costPrice)
                                                },
                                                label = { Text("Cantidad") },
                                                modifier = Modifier.width(100.dp),
                                                singleLine = true
                                            )

                                            OutlinedTextField(
                                                value = costInputText,
                                                onValueChange = {
                                                    costInputText = it
                                                    val cleanCost = it.toDoubleOrNull() ?: costPrice
                                                    viewModel.addToPurchase(product, qtyInputText.toIntOrNull() ?: qty, cleanCost)
                                                },
                                                label = { Text("Costo unitario") },
                                                modifier = Modifier.width(120.dp),
                                                singleLine = true
                                            )

                                            IconButton(onClick = { viewModel.removeFromPurchase(product) }) {
                                                Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Complete purchase section
                    if (purchaseItems.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Costo Total Compra:", fontWeight = FontWeight.Bold)
                                    Text(formatMoney(purchaseTotal), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }

                                Button(
                                    onClick = {
                                        viewModel.checkoutPurchase(
                                            provider = selectedSupplierForPurchase,
                                            onSuccess = {
                                                selectedSupplierForPurchase = null
                                                Toast.makeText(context, "Compra registrada. Stock de productos actualizado.", Toast.LENGTH_LONG).show()
                                            },
                                            onError = { err ->
                                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                            }
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.LocalShipping, "Comprar")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Registrar Compra y Surtir")
                                }
                            }
                        }
                    }
                }
            } else {
                // --- MOVEMENTS / HISTORIAL TAB ---
                if (movements.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No hay movimientos de inventario registrados", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(movements) { mov ->
                            val isEntry = mov.type == "Entrada"
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mov.productName, fontWeight = FontWeight.Bold)
                                        Text(mov.reason, fontSize = 12.sp, color = Color.Gray)
                                        Text(
                                            SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(mov.timestamp)),
                                            fontSize = 11.sp,
                                            color = Color.LightGray
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (isEntry) Color(0xFFE8F5E9) else Color(0xFFFFEBEE))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${if (isEntry) "+" else "-"}${mov.quantity} uds",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (isEntry) Color(0xFF2E7D32) else Color(0xFFC62828)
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

    // --- ADD / EDIT PRODUCT DIALOG ---
    if (showProductDialog) {
        val isEdit = editingProduct != null
        
        var barcode by remember { mutableStateOf(editingProduct?.barcode ?: "") }
        var name by remember { mutableStateOf(editingProduct?.name ?: "") }
        var category by remember { mutableStateOf(editingProduct?.category ?: "Abarrotes") }
        var cost by remember { mutableStateOf(editingProduct?.cost?.toString() ?: "0.0") }
        var sellingPrice by remember { mutableStateOf(editingProduct?.sellingPrice?.toString() ?: "0.0") }
        var stock by remember { mutableStateOf(editingProduct?.stock?.toString() ?: "0") }
        var minStock by remember { mutableStateOf(editingProduct?.minStockAlert?.toString() ?: "5") }
        var photoUri by remember { mutableStateOf(editingProduct?.photoUri ?: "") }
        var provId by remember { mutableStateOf(editingProduct?.providerId) }

        var showCategoryDropdown by remember { mutableStateOf(false) }
        var showSupplierDropdownInDialog by remember { mutableStateOf(false) }
        var showCameraScannerInDialog by remember { mutableStateOf(false) }

        val categoryList = listOf("Abarrotes", "Bebidas", "Lácteos", "Carnes y Embutidos", "Panadería", "Limpieza", "Higiene", "Frutas y Verduras", "Otros")

        Dialog(onDismissRequest = { showProductDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                LazyColumn(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isEdit) "Editar Producto" else "Nuevo Producto",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { showProductDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar")
                            }
                        }
                    }

                    // Barcode with Simulator Generator
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = barcode,
                                onValueChange = { barcode = it },
                                label = { Text("Código de Barras") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            IconButton(
                                onClick = {
                                    showCameraScannerInDialog = true
                                }
                            ) {
                                Icon(Icons.Default.QrCodeScanner, "Escanear con Cámara", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = {
                                    // Generate mock 13-digit barcode
                                    val generated = (1000000000000L..9999999999999L).random().toString()
                                    barcode = generated
                                }
                            ) {
                                Icon(Icons.Default.Autorenew, "Generar código", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    // Name
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nombre del Producto") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    // Category dropdown
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = category,
                                onValueChange = {},
                                label = { Text("Categoría") },
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { showCategoryDropdown = true }) {
                                        Icon(Icons.Default.ArrowDropDown, "dropdown")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            DropdownMenu(
                                expanded = showCategoryDropdown,
                                onDismissRequest = { showCategoryDropdown = false }
                            ) {
                                categoryList.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat) },
                                        onClick = {
                                            category = cat
                                            showCategoryDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Supplier dropdown selection
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            val activeSupName = suppliers.find { it.id == provId }?.name ?: "Sin Proveedor Fijo"
                            OutlinedTextField(
                                value = activeSupName,
                                onValueChange = {},
                                label = { Text("Proveedor") },
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { showSupplierDropdownInDialog = true }) {
                                        Icon(Icons.Default.ArrowDropDown, "dropdown")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            DropdownMenu(
                                expanded = showSupplierDropdownInDialog,
                                onDismissRequest = { showSupplierDropdownInDialog = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Sin Proveedor Fijo") },
                                    onClick = {
                                        provId = null
                                        showSupplierDropdownInDialog = false
                                    }
                                )
                                suppliers.forEach { sup ->
                                    DropdownMenuItem(
                                        text = { Text(sup.name) },
                                        onClick = {
                                            provId = sup.id
                                            showSupplierDropdownInDialog = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Cost and selling price
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cost,
                                onValueChange = { cost = it },
                                label = { Text("Costo") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = sellingPrice,
                                onValueChange = { sellingPrice = it },
                                label = { Text("Precio Venta") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }

                    // Stock and stock alert
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = stock,
                                onValueChange = { stock = it },
                                label = { Text("Existencia") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = minStock,
                                onValueChange = { minStock = it },
                                label = { Text("Alerta Stock") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }

                    // Product Photo Field
                    item {
                        OutlinedTextField(
                            value = photoUri,
                            onValueChange = { photoUri = it },
                            label = { Text("Vínculo o URI de Fotografía (Opcional)") },
                            placeholder = { Text("Simular foto escribiendo algo") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    if (isEdit) {
                        item {
                            Button(
                                onClick = {
                                    showAiConsultantForProduct = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, "Opinión de IA", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Obtener Opinión de Precio y Temporada IA ✨")
                            }
                        }
                    }

                    // Save and Delete controls
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (barcode.trim().isEmpty() || name.trim().isEmpty()) {
                                        Toast.makeText(context, "Código y Nombre son obligatorios", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }

                                    viewModel.saveProduct(
                                        id = editingProduct?.id ?: 0,
                                        barcode = barcode,
                                        name = name,
                                        category = category,
                                        providerId = provId,
                                        cost = cost.toDoubleOrNull() ?: 0.0,
                                        sellingPrice = sellingPrice.toDoubleOrNull() ?: 0.0,
                                        stock = stock.toIntOrNull() ?: 0,
                                        minStockAlert = minStock.toIntOrNull() ?: 5,
                                        photoUri = photoUri.takeIf { it.isNotEmpty() }
                                    )
                                    showProductDialog = false
                                    Toast.makeText(context, "Producto guardado con éxito", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Guardar Producto")
                            }

                            if (isEdit) {
                                Button(
                                    onClick = {
                                        editingProduct?.let {
                                            viewModel.deleteProduct(it)
                                            showProductDialog = false
                                            Toast.makeText(context, "Producto eliminado", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Delete, "Delete")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Eliminar de Catálogo")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCameraScannerInDialog) {
            BarcodeScannerDialog(
                onDismiss = { showCameraScannerInDialog = false },
                onBarcodeScanned = { scannedBarcode ->
                    barcode = scannedBarcode
                    showCameraScannerInDialog = false
                }
            )
        }
    }

    if (showPriceScanner) {
        PriceCompareDialog(
            onDismiss = { showPriceScanner = false },
            viewModel = viewModel
        )
    }

    if (showCatalogBarcodeScanner) {
        BarcodeScannerDialog(
            onDismiss = { showCatalogBarcodeScanner = false },
            onBarcodeScanned = { scannedBarcode ->
                searchQuery = scannedBarcode
                showCatalogBarcodeScanner = false
            }
        )
    }

    if (showAiConsultantForProduct) {
        AiConsultantDialog(
            onDismiss = { showAiConsultantForProduct = false },
            viewModel = viewModel,
            initialProduct = editingProduct
        )
    }
}
