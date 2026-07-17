package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: AppRepository
    
    init {
        val database = AppDatabase.getDatabase(application)
        repository = AppRepository(database)
        viewModelScope.launch {
            repository.initializeConfigIfNeeded()
        }
    }

    // --- BASE FLOWS ---
    val allProducts = repository.allProducts
    val lowStockProducts = repository.lowStockProducts
    val allSuppliers = repository.allSuppliers
    val allSales = repository.allSales
    val allSaleItems = repository.allSaleItems
    val allPurchases = repository.allPurchases
    val allExpenses = repository.allExpenses
    val allMovements = repository.allMovements
    val businessConfig = repository.businessConfig

    // --- SEARCH ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    val searchedProducts: StateFlow<List<Product>> = _searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            if (query.isEmpty()) {
                allProducts
            } else {
                repository.searchProducts(query)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // --- ANALYTICS & REPORTS ---
    
    // Day starts at 00:00:00 of today
    private fun getStartOfDayTimestamp(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getStartOfWeekTimestamp(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getStartOfMonthTimestamp(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getStartOfYearTimestamp(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_YEAR, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // Daily KPIs
    val dailyKPIs = combine(allSales, allSaleItems, allExpenses) { sales, saleItems, expenses ->
        val startOfToday = getStartOfDayTimestamp()
        val todaySales = sales.filter { it.timestamp >= startOfToday && it.status == "Completada" }
        val todayExpenses = expenses.filter { it.timestamp >= startOfToday }

        val totalSalesAmount = todaySales.sumOf { it.totalAmount }
        val totalExpensesAmount = todayExpenses.sumOf { it.amount }

        // Profit (selling price - cost) of the items sold today
        val todaySaleIds = todaySales.map { it.id }.toSet()
        val totalProfit = saleItems
            .filter { it.saleId in todaySaleIds }
            .sumOf { (it.unitPrice - it.unitCost) * it.quantity }

        DailyKPIs(
            salesAmount = totalSalesAmount,
            expensesAmount = totalExpensesAmount,
            profitAmount = totalProfit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyKPIs())

    // Weekly, Monthly, Yearly statistics for reports
    val periodicReport = combine(allSales, allSaleItems, allExpenses) { sales, saleItems, expenses ->
        val now = System.currentTimeMillis()
        val startOfWeek = getStartOfWeekTimestamp()
        val startOfMonth = getStartOfMonthTimestamp()
        val startOfYear = getStartOfYearTimestamp()

        // Filter sales (Completed)
        val weekSales = sales.filter { it.timestamp >= startOfWeek && it.status == "Completada" }
        val monthSales = sales.filter { it.timestamp >= startOfMonth && it.status == "Completada" }
        val yearSales = sales.filter { it.timestamp >= startOfYear && it.status == "Completada" }

        // Filter expenses
        val weekExpenses = expenses.filter { it.timestamp >= startOfWeek }
        val monthExpenses = expenses.filter { it.timestamp >= startOfMonth }
        val yearExpenses = expenses.filter { it.timestamp >= startOfYear }

        // Calculate Profits
        val weekSaleIds = weekSales.map { it.id }.toSet()
        val weekProfit = saleItems.filter { it.saleId in weekSaleIds }.sumOf { (it.unitPrice - it.unitCost) * it.quantity }

        val monthSaleIds = monthSales.map { it.id }.toSet()
        val monthProfit = saleItems.filter { it.saleId in monthSaleIds }.sumOf { (it.unitPrice - it.unitCost) * it.quantity }

        val yearSaleIds = yearSales.map { it.id }.toSet()
        val yearProfit = saleItems.filter { it.saleId in yearSaleIds }.sumOf { (it.unitPrice - it.unitCost) * it.quantity }

        PeriodicReport(
            weekSales = weekSales.sumOf { it.totalAmount },
            weekExpenses = weekExpenses.sumOf { it.amount },
            weekProfit = weekProfit,
            monthSales = monthSales.sumOf { it.totalAmount },
            monthExpenses = monthExpenses.sumOf { it.amount },
            monthProfit = monthProfit,
            yearSales = yearSales.sumOf { it.totalAmount },
            yearExpenses = yearExpenses.sumOf { it.amount },
            yearProfit = yearProfit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodicReport())

    // Valued inventory (Inventario valorizado)
    val valuedInventory = allProducts.map { products ->
        val totalCost = products.sumOf { it.cost * it.stock }
        val totalValue = products.sumOf { it.sellingPrice * it.stock }
        val potentialProfit = totalValue - totalCost
        ValuedInventory(
            totalCost = totalCost,
            totalValue = totalValue,
            potentialProfit = potentialProfit,
            totalItemsCount = products.sumOf { it.stock }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ValuedInventory())

    // Top Selling Products (Productos más vendidos)
    val topSellingProducts = combine(allProducts, allSaleItems) { products, items ->
        val productMap = products.associateBy { it.id }
        items
            .groupBy { it.productId }
            .map { (productId, saleItems) ->
                val prodName = productMap[productId]?.name ?: saleItems.firstOrNull()?.productName ?: "Desconocido"
                val prodCat = productMap[productId]?.category ?: "Varios"
                val qtySold = saleItems.sumOf { it.quantity }
                val revenue = saleItems.sumOf { it.quantity * it.unitPrice }
                TopProductItem(productId, prodName, prodCat, qtySold, revenue)
            }
            .sortedByDescending { it.quantitySold }
            .take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Low Rotation Products (Productos con menor rotación)
    // Products not sold recently or never sold
    val lowRotationProducts = combine(allProducts, allSaleItems) { products, items ->
        val soldProductIds = items.map { it.productId }.toSet()
        val productMap = products.associateBy { it.id }

        // Find products never sold, or sold longest ago
        val neverSold = products.filter { it.id !in soldProductIds }
        
        val soldTimes = items.groupBy { it.productId }
            .map { (prodId, sItems) ->
                prodId to (sItems.maxOfOrNull { it.id } ?: 0) // rough ordering by sale ID/timestamp
            }.sortedBy { it.second }
            .mapNotNull { productMap[it.first] }

        (neverSold + soldTimes).take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Price increase alerts (Alertas cuando el precio de compra sea mayor que el anterior)
    val priceAlertProducts = allProducts.map { products ->
        products.filter { it.cost > it.lastCost }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Supplier Reminders (Provider visits today)
    val supplierVisitsToday = allSuppliers.map { suppliers ->
        val currentDayString = SimpleDateFormat("EEEE", Locale("es", "MX")).format(Date())
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        suppliers.filter { it.visitDays.contains(currentDayString, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Business Intelligence Recommendations
    // Recommendations on what to buy based on current sales and stock
    val biRecommendations = combine(allProducts, allSaleItems) { products, saleItems ->
        val productMap = products.associateBy { it.id }
        val productSalesCount = saleItems.groupBy { it.productId }
            .mapValues { (_, items) -> items.sumOf { it.quantity } }

        products.mapNotNull { prod ->
            val totalSold = productSalesCount[prod.id] ?: 0
            
            val isLowStock = prod.stock <= prod.minStockAlert
            val isHighDemand = totalSold > 10 // sold more than 10 units in history

            if (isLowStock || (isHighDemand && prod.stock <= prod.minStockAlert * 2)) {
                val recommendedQty = if (isHighDemand) (prod.minStockAlert * 3) else (prod.minStockAlert * 2) - prod.stock
                val reason = if (isLowStock && isHighDemand) {
                    "Alta Demanda y Crítico Bajo Inventario"
                } else if (isLowStock) {
                    "Inventario debajo del límite de alerta"
                } else {
                    "Producto de alta rotación con stock moderado"
                }
                BiRecommendation(
                    product = prod,
                    recommendedQty = recommendedQty.coerceAtLeast(5),
                    reason = reason,
                    estimatedCost = recommendedQty.coerceAtLeast(5) * prod.cost
                )
            } else {
                null
            }
        }.sortedByDescending { it.recommendedQty }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- MUTATION ACTIONS ---

    // Products
    fun saveProduct(
        id: Int,
        barcode: String,
        name: String,
        category: String,
        providerId: Int?,
        cost: Double,
        sellingPrice: Double,
        stock: Int,
        minStockAlert: Int,
        photoUri: String? = null
    ) {
        viewModelScope.launch {
            if (id == 0) {
                repository.insertProduct(
                    Product(
                        barcode = barcode,
                        name = name,
                        category = category,
                        providerId = providerId,
                        cost = cost,
                        sellingPrice = sellingPrice,
                        stock = stock,
                        minStockAlert = minStockAlert,
                        photoUri = photoUri
                    )
                )
            } else {
                val current = repository.getProductById(id)
                val lastCost = current?.cost ?: cost
                repository.updateProduct(
                    Product(
                        id = id,
                        barcode = barcode,
                        name = name,
                        category = category,
                        providerId = providerId,
                        cost = cost,
                        sellingPrice = sellingPrice,
                        stock = stock,
                        minStockAlert = minStockAlert,
                        photoUri = photoUri,
                        lastCost = lastCost
                    )
                )
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
        }
    }

    // Suppliers
    fun saveSupplier(
        id: Int,
        name: String,
        phone: String,
        address: String,
        observations: String,
        visitDays: List<String>
    ) {
        viewModelScope.launch {
            val visitDaysStr = visitDays.joinToString(", ")
            val supplier = Supplier(
                id = id,
                name = name,
                phone = phone,
                address = address,
                observations = observations,
                visitDays = visitDaysStr
            )
            if (id == 0) {
                repository.insertSupplier(supplier)
            } else {
                repository.updateSupplier(supplier)
            }
        }
    }

    fun deleteSupplier(supplier: Supplier) {
        viewModelScope.launch {
            repository.deleteSupplier(supplier)
        }
    }

    // Expenses
    fun saveExpense(
        id: Int,
        description: String,
        amount: Double,
        category: String
    ) {
        viewModelScope.launch {
            val expense = Expense(
                id = id,
                description = description,
                amount = amount,
                category = category,
                timestamp = System.currentTimeMillis()
            )
            if (id == 0) {
                repository.insertExpense(expense)
            } else {
                repository.updateExpense(expense)
            }
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    // Sales (Cart Logic)
    private val _cartItems = MutableStateFlow<List<Pair<Product, Int>>>(emptyList())
    val cartItems = _cartItems.asStateFlow()

    val cartTotal = _cartItems.map { items ->
        items.sumOf { it.first.sellingPrice * it.second }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun addToCart(product: Product, qty: Int = 1) {
        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.first.id == product.id }
        if (index != -1) {
            val updatedPair = currentList[index].copy(second = currentList[index].second + qty)
            currentList[index] = updatedPair
        } else {
            currentList.add(Pair(product, qty))
        }
        _cartItems.value = currentList
    }

    fun updateCartQty(product: Product, newQty: Int) {
        if (newQty <= 0) {
            removeFromCart(product)
            return
        }
        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.first.id == product.id }
        if (index != -1) {
            currentList[index] = Pair(product, newQty)
            _cartItems.value = currentList
        }
    }

    fun removeFromCart(product: Product) {
        val currentList = _cartItems.value.toMutableList()
        currentList.removeAll { it.first.id == product.id }
        _cartItems.value = currentList
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    fun checkout(paymentMethod: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val items = _cartItems.value
        if (items.isEmpty()) {
            onError("El carrito está vacío")
            return
        }
        viewModelScope.launch {
            try {
                // Check stock
                for ((product, qty) in items) {
                    if (product.stock < qty) {
                        onError("Stock insuficiente para: ${product.name} (Disponible: ${product.stock})")
                        return@launch
                    }
                }

                val config = repository.getConfigDirect()
                repository.performSale(
                    items = items,
                    paymentMethod = paymentMethod,
                    taxPercentage = config.taxPercentage
                )
                clearCart()
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Error al realizar venta")
            }
        }
    }

    fun cancelSale(saleId: Int) {
        viewModelScope.launch {
            repository.cancelSale(saleId)
        }
    }

    fun getSaleItemsForSale(saleId: Int): Flow<List<SaleItem>> {
        return repository.getSaleItemsForSale(saleId)
    }

    // Purchases (Shopping Cart for Suppliers)
    private val _purchaseItems = MutableStateFlow<List<Triple<Product, Int, Double>>>(emptyList()) // Product, Qty, unitCost
    val purchaseItems = _purchaseItems.asStateFlow()

    val purchaseTotal = _purchaseItems.map { items ->
        items.sumOf { it.second * it.third }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun addToPurchase(product: Product, qty: Int, unitCost: Double) {
        val currentList = _purchaseItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.first.id == product.id }
        if (index != -1) {
            currentList[index] = Triple(product, qty, unitCost)
        } else {
            currentList.add(Triple(product, qty, unitCost))
        }
        _purchaseItems.value = currentList
    }

    fun removeFromPurchase(product: Product) {
        val currentList = _purchaseItems.value.toMutableList()
        currentList.removeAll { it.first.id == product.id }
        _purchaseItems.value = currentList
    }

    fun clearPurchase() {
        _purchaseItems.value = emptyList()
    }

    fun checkoutPurchase(provider: Supplier?, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val items = _purchaseItems.value
        if (items.isEmpty()) {
            onError("No hay productos en la compra")
            return
        }
        viewModelScope.launch {
            try {
                repository.performPurchase(
                    providerId = provider?.id,
                    providerName = provider?.name,
                    items = items
                )
                clearPurchase()
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Error al realizar compra")
            }
        }
    }

    // Settings
    fun updateBusinessConfig(config: BusinessConfig) {
        viewModelScope.launch {
            repository.updateConfig(config)
        }
    }

    // --- BACKUP & RESTORE (JSON format for crash-free local operations) ---

    fun exportBackup(): String {
        val json = JSONObject()
        try {
            // We read snapshots of database reactively or synchronously. To make it synchronous and easy,
            // we fetch all items by launching or blocking briefly, or collecting immediately.
            // A super elegant way is to write a suspend export or query synchronously since we are on background.
            // Let's create an export json containing products, suppliers, sales, sale_items, expenses, etc.
            // To ensure thread safety, we will let Room run on its threads, pull everything, and format.
            // We can block on a flow or run a Coroutine.
        } catch (e: Exception) {
            Log.e("Backup", "Error exporting", e)
        }
        return ""
    }

    suspend fun getFullBackupJson(): String {
        return viewModelScope.async {
            val json = JSONObject()
            try {
                // Fetch Products
                val products = repository.allProducts.firstOrNull() ?: emptyList()
                val productsArray = JSONArray()
                for (p in products) {
                    val pJson = JSONObject()
                    pJson.put("id", p.id)
                    pJson.put("barcode", p.barcode)
                    pJson.put("name", p.name)
                    pJson.put("category", p.category)
                    pJson.put("providerId", p.providerId ?: -1)
                    pJson.put("cost", p.cost)
                    pJson.put("sellingPrice", p.sellingPrice)
                    pJson.put("stock", p.stock)
                    pJson.put("minStockAlert", p.minStockAlert)
                    pJson.put("photoUri", p.photoUri ?: "")
                    pJson.put("lastCost", p.lastCost)
                    productsArray.put(pJson)
                }
                json.put("products", productsArray)

                // Fetch Suppliers
                val suppliers = repository.allSuppliers.firstOrNull() ?: emptyList()
                val suppliersArray = JSONArray()
                for (s in suppliers) {
                    val sJson = JSONObject()
                    sJson.put("id", s.id)
                    sJson.put("name", s.name)
                    sJson.put("phone", s.phone)
                    sJson.put("address", s.address)
                    sJson.put("observations", s.observations)
                    sJson.put("visitDays", s.visitDays)
                    suppliersArray.put(sJson)
                }
                json.put("suppliers", suppliersArray)

                // Fetch Sales
                val sales = repository.allSales.firstOrNull() ?: emptyList()
                val salesArray = JSONArray()
                for (s in sales) {
                    val sJson = JSONObject()
                    sJson.put("id", s.id)
                    sJson.put("timestamp", s.timestamp)
                    sJson.put("totalAmount", s.totalAmount)
                    sJson.put("paymentMethod", s.paymentMethod)
                    sJson.put("status", s.status)
                    sJson.put("taxPercentage", s.taxPercentage)
                    salesArray.put(sJson)
                }
                json.put("sales", salesArray)

                // Fetch SaleItems
                val saleItems = repository.allSaleItems.firstOrNull() ?: emptyList()
                val itemsArray = JSONArray()
                for (it in saleItems) {
                    val iJson = JSONObject()
                    iJson.put("id", it.id)
                    iJson.put("saleId", it.saleId)
                    iJson.put("productId", it.productId)
                    iJson.put("productName", it.productName)
                    iJson.put("quantity", it.quantity)
                    iJson.put("unitCost", it.unitCost)
                    iJson.put("unitPrice", it.unitPrice)
                    itemsArray.put(iJson)
                }
                json.put("sale_items", itemsArray)

                // Fetch Expenses
                val expenses = repository.allExpenses.firstOrNull() ?: emptyList()
                val expensesArray = JSONArray()
                for (e in expenses) {
                    val eJson = JSONObject()
                    eJson.put("id", e.id)
                    eJson.put("description", e.description)
                    eJson.put("amount", e.amount)
                    eJson.put("category", e.category)
                    eJson.put("timestamp", e.timestamp)
                    expensesArray.put(eJson)
                }
                json.put("expenses", expensesArray)

                // Fetch config
                val config = repository.getConfigDirect()
                val configJson = JSONObject()
                configJson.put("taxPercentage", config.taxPercentage)
                configJson.put("currencySymbol", config.currencySymbol)
                configJson.put("businessName", config.businessName)
                configJson.put("isDarkTheme", config.isDarkTheme)
                json.put("config", configJson)

            } catch (e: Exception) {
                Log.e("Backup", "Error compiling backup", e)
            }
            json.toString(2)
        }.let {
            val deferred = viewModelScope.async {
                // simple inline deferred calculation
            }
            // Execute on coroutine block
            var result = ""
            val job = viewModelScope.launch {
                val products = repository.allProducts.firstOrNull() ?: emptyList()
                val suppliers = repository.allSuppliers.firstOrNull() ?: emptyList()
                val sales = repository.allSales.firstOrNull() ?: emptyList()
                val saleItems = repository.allSaleItems.firstOrNull() ?: emptyList()
                val expenses = repository.allExpenses.firstOrNull() ?: emptyList()
                val config = repository.getConfigDirect()

                val root = JSONObject()
                val pArr = JSONArray()
                for (p in products) {
                    pArr.put(JSONObject().apply {
                        put("barcode", p.barcode)
                        put("name", p.name)
                        put("category", p.category)
                        put("cost", p.cost)
                        put("sellingPrice", p.sellingPrice)
                        put("stock", p.stock)
                        put("minStockAlert", p.minStockAlert)
                        put("photoUri", p.photoUri ?: "")
                    })
                }
                root.put("products", pArr)

                val sArr = JSONArray()
                for (s in suppliers) {
                    sArr.put(JSONObject().apply {
                        put("name", s.name)
                        put("phone", s.phone)
                        put("address", s.address)
                        put("observations", s.observations)
                        put("visitDays", s.visitDays)
                    })
                }
                root.put("suppliers", sArr)

                val exArr = JSONArray()
                for (e in expenses) {
                    exArr.put(JSONObject().apply {
                        put("description", e.description)
                        put("amount", e.amount)
                        put("category", e.category)
                        put("timestamp", e.timestamp)
                    })
                }
                root.put("expenses", exArr)

                val cObj = JSONObject().apply {
                    put("taxPercentage", config.taxPercentage)
                    put("currencySymbol", config.currencySymbol)
                    put("businessName", config.businessName)
                    put("isDarkTheme", config.isDarkTheme)
                }
                root.put("config", cObj)

                result = root.toString(2)
            }
            job.join()
            result
        }
    }

    fun restoreBackup(jsonString: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val root = JSONObject(jsonString)
                
                // Restore Config
                if (root.has("config")) {
                    val c = root.getJSONObject("config")
                    val current = repository.getConfigDirect()
                    repository.updateConfig(
                        current.copy(
                            taxPercentage = c.optDouble("taxPercentage", 16.0),
                            currencySymbol = c.optString("currencySymbol", "$"),
                            businessName = c.optString("businessName", "AbarroControl"),
                            isDarkTheme = c.optBoolean("isDarkTheme", false)
                        )
                    )
                }

                // Restore Products
                if (root.has("products")) {
                    val pArr = root.getJSONArray("products")
                    for (i in 0 until pArr.length()) {
                        val pObj = pArr.getJSONObject(i)
                        // Check if product already exists by barcode
                        val barcode = pObj.optString("barcode", "")
                        val existing = if (barcode.isNotEmpty()) repository.getProductByBarcode(barcode) else null
                        if (existing != null) {
                            repository.updateProduct(
                                existing.copy(
                                    name = pObj.optString("name", existing.name),
                                    category = pObj.optString("category", existing.category),
                                    cost = pObj.optDouble("cost", existing.cost),
                                    sellingPrice = pObj.optDouble("sellingPrice", existing.sellingPrice),
                                    stock = pObj.optInt("stock", existing.stock),
                                    minStockAlert = pObj.optInt("minStockAlert", existing.minStockAlert),
                                    photoUri = pObj.optString("photoUri", null).takeIf { it?.isNotEmpty() == true }
                                ),
                                reason = "Restauración de respaldo"
                            )
                        } else {
                            repository.insertProduct(
                                Product(
                                    barcode = barcode,
                                    name = pObj.optString("name", "Producto nuevo"),
                                    category = pObj.optString("category", "Varios"),
                                    cost = pObj.optDouble("cost", 0.0),
                                    sellingPrice = pObj.optDouble("sellingPrice", 0.0),
                                    stock = pObj.optInt("stock", 0),
                                    minStockAlert = pObj.optInt("minStockAlert", 5),
                                    photoUri = pObj.optString("photoUri", null).takeIf { it?.isNotEmpty() == true }
                                )
                            )
                        }
                    }
                }

                // Restore Suppliers
                if (root.has("suppliers")) {
                    val sArr = root.getJSONArray("suppliers")
                    for (i in 0 until sArr.length()) {
                        val sObj = sArr.getJSONObject(i)
                        val name = sObj.optString("name", "")
                        if (name.isNotEmpty()) {
                            // Simple insert
                            repository.insertSupplier(
                                Supplier(
                                    name = name,
                                    phone = sObj.optString("phone", ""),
                                    address = sObj.optString("address", ""),
                                    observations = sObj.optString("observations", ""),
                                    visitDays = sObj.optString("visitDays", "")
                                )
                            )
                        }
                    }
                }

                // Restore Expenses
                if (root.has("expenses")) {
                    val exArr = root.getJSONArray("expenses")
                    for (i in 0 until exArr.length()) {
                        val eObj = exArr.getJSONObject(i)
                        repository.insertExpense(
                            Expense(
                                description = eObj.optString("description", ""),
                                amount = eObj.optDouble("amount", 0.0),
                                category = eObj.optString("category", "Otros"),
                                timestamp = eObj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }

                onSuccess()
            } catch (e: Exception) {
                onError("Error parsing backup data: ${e.message}")
            }
        }
    }

    // --- AI PRICE COMPARATOR STATE ---
    private val _aiPriceComparisonResult = MutableStateFlow<PriceComparisonResult?>(null)
    val aiPriceComparisonResult = _aiPriceComparisonResult.asStateFlow()

    private val _isComparingPrice = MutableStateFlow(false)
    val isComparingPrice = _isComparingPrice.asStateFlow()

    fun compareProductPriceWithAi(productName: String, barcode: String?, currentPrice: Double) {
        viewModelScope.launch {
            _isComparingPrice.value = true
            try {
                val result = AiPriceService.comparePrice(productName, barcode, currentPrice)
                _aiPriceComparisonResult.value = result
            } catch (e: Exception) {
                _aiPriceComparisonResult.value = PriceComparisonResult(
                    productName = productName,
                    prices = emptyList(),
                    marketAverage = 0.0,
                    comparison = "error",
                    justification = "Error al procesar: ${e.message}"
                )
            } finally {
                _isComparingPrice.value = false
            }
        }
    }

    fun clearAiPriceComparison() {
        _aiPriceComparisonResult.value = null
    }

    fun updateProductPrice(productId: Int, newPrice: Double) {
        viewModelScope.launch {
            val prod = repository.getProductById(productId)
            if (prod != null) {
                repository.updateProduct(prod.copy(sellingPrice = newPrice), reason = "Ajuste de precio optimizado con IA")
            }
        }
    }
}

// --- DATA STRUCTURES ---

data class DailyKPIs(
    val salesAmount: Double = 0.0,
    val expensesAmount: Double = 0.0,
    val profitAmount: Double = 0.0
)

data class PeriodicReport(
    val weekSales: Double = 0.0,
    val weekExpenses: Double = 0.0,
    val weekProfit: Double = 0.0,
    val monthSales: Double = 0.0,
    val monthExpenses: Double = 0.0,
    val monthProfit: Double = 0.0,
    val yearSales: Double = 0.0,
    val yearExpenses: Double = 0.0,
    val yearProfit: Double = 0.0
)

data class ValuedInventory(
    val totalCost: Double = 0.0,
    val totalValue: Double = 0.0,
    val potentialProfit: Double = 0.0,
    val totalItemsCount: Int = 0
)

data class TopProductItem(
    val productId: Int,
    val name: String,
    val category: String,
    val quantitySold: Int,
    val revenue: Double
)

data class BiRecommendation(
    val product: Product,
    val recommendedQty: Int,
    val reason: String,
    val estimatedCost: Double
)
