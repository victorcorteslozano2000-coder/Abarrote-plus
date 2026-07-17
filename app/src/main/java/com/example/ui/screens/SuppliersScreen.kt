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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.BusinessConfig
import com.example.data.Supplier
import com.example.ui.viewmodel.MainViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val config by viewModel.businessConfig.collectAsState(initial = BusinessConfig())
    val suppliers by viewModel.allSuppliers.collectAsState(initial = emptyList())
    val priceAlertProducts by viewModel.priceAlertProducts.collectAsState()
    
    val currentDayMX = remember {
        SimpleDateFormat("EEEE", Locale("es", "MX")).format(Date())
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    var activeTab by remember { mutableStateOf(0) } // 0 = Proveedores, 1 = Alertas de Costos
    var showSupplierDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }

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
                title = { Text("Módulo de Proveedores", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary),
                actions = {
                    if (activeTab == 0) {
                        IconButton(onClick = {
                            editingSupplier = null
                            showSupplierDialog = true
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Agregar Proveedor", tint = MaterialTheme.colorScheme.onPrimary)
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
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Proveedores", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.Group, contentDescription = "Lista") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Variación de Costos", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.TrendingUp, contentDescription = "Alertas Costo") }
                )
            }

            if (activeTab == 0) {
                // --- SUPPLIERS LIST TAB ---
                if (suppliers.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Badge, "No suppliers", modifier = Modifier.size(64.dp), tint = Color.LightGray)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("No hay proveedores registrados aún", color = Color.Gray)
                            Button(onClick = { 
                                editingSupplier = null
                                showSupplierDialog = true 
                            }, modifier = Modifier.padding(top = 12.dp)) {
                                Text("Registrar Primero")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Header showing today's visit day
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, "Dia de hoy", tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Hoy es $currentDayMX. El sistema destacará en verde a los proveedores que visitan tu tienda en este día.",
                                        fontSize = 12.sp,
                                        color = Color.DarkGray
                                    )
                                }
                            }
                        }

                        items(suppliers) { sup ->
                            val visitsToday = sup.visitDays.contains(currentDayMX, ignoreCase = true)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingSupplier = sup
                                        showSupplierDialog = true
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (visitsToday) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surface
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(sup.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        if (visitsToday) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFF2E7D32))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("Visita Hoy", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Teléfono: ${sup.phone}", fontSize = 13.sp, color = Color.DarkGray)
                                    Text("Dirección: ${sup.address}", fontSize = 13.sp, color = Color.Gray)
                                    Text("Días de visita: ${sup.visitDays}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    
                                    if (sup.observations.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("Obs: ${sup.observations}", fontSize = 11.sp, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // --- COST PRICE INCREASE ALERTS ---
                if (priceAlertProducts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Default.Verified, "Todo bien", modifier = Modifier.size(64.dp), tint = Color(0xFF4CAF50))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("No se detectan variaciones de costos al alza.", fontWeight = FontWeight.Bold, color = Color.DarkGray)
                            Text("Cuando realices compras de mercancía a un costo mayor que el registrado anteriormente, aparecerán alertas aquí.", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, "Alerta Costos", tint = Color(0xFFC62828))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Los siguientes productos registraron un incremento en su costo de compra en la última transacción comparado con su costo original.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF424242)
                                    )
                                }
                            }
                        }

                        items(priceAlertProducts) { prod ->
                            val diff = prod.cost - prod.lastCost
                            val increasePct = if (prod.lastCost > 0) (diff / prod.lastCost) * 100 else 0.0

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(prod.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text("Categoría: ${prod.category}", fontSize = 12.sp, color = Color.Gray)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("Costo Anterior: ${formatMoney(prod.lastCost)}", fontSize = 12.sp, color = Color.Gray)
                                            Text("Costo Nuevo: ${formatMoney(prod.cost)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "+${formatMoney(diff)}",
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Red,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            String.format("+%.1f%%", increasePct),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Red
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

    // --- ADD / EDIT SUPPLIER DIALOG ---
    if (showSupplierDialog) {
        val isEdit = editingSupplier != null
        
        var name by remember { mutableStateOf(editingSupplier?.name ?: "") }
        var phone by remember { mutableStateOf(editingSupplier?.phone ?: "") }
        var address by remember { mutableStateOf(editingSupplier?.address ?: "") }
        var observations by remember { mutableStateOf(editingSupplier?.observations ?: "") }
        
        // Days check box logic
        val daysOfWeekList = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
        val selectedDays = remember {
            mutableStateListOf<String>().apply {
                if (isEdit) {
                    val splitDays = editingSupplier?.visitDays?.split(", ") ?: emptyList()
                    addAll(splitDays.filter { it.isNotEmpty() })
                }
            }
        }

        Dialog(onDismissRequest = { showSupplierDialog = false }) {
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
                                if (isEdit) "Editar Proveedor" else "Registrar Proveedor",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { showSupplierDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar")
                            }
                        }
                    }

                    // Fields
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nombre del Proveedor / Empresa") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Teléfono de Contacto") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Dirección / Sucursal") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = observations,
                            onValueChange = { observations = it },
                            label = { Text("Observaciones / Productos que maneja") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                    }

                    // Visit days selector
                    item {
                        Text("Días de visita acordados:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    }

                    items(daysOfWeekList) { day ->
                        val isChecked = selectedDays.contains(day)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isChecked) selectedDays.remove(day) else selectedDays.add(day)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) selectedDays.add(day) else selectedDays.remove(day)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(day)
                        }
                    }

                    // Save controls
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (name.trim().isEmpty()) {
                                        Toast.makeText(context, "El nombre es obligatorio", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    viewModel.saveSupplier(
                                        id = editingSupplier?.id ?: 0,
                                        name = name,
                                        phone = phone,
                                        address = address,
                                        observations = observations,
                                        visitDays = selectedDays.toList()
                                    )
                                    showSupplierDialog = false
                                    Toast.makeText(context, "Proveedor guardado con éxito", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Guardar Proveedor")
                            }

                            if (isEdit) {
                                Button(
                                    onClick = {
                                        editingSupplier?.let {
                                            viewModel.deleteSupplier(it)
                                            showSupplierDialog = false
                                            Toast.makeText(context, "Proveedor eliminado", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Delete, "Delete")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Eliminar de Proveedores")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
