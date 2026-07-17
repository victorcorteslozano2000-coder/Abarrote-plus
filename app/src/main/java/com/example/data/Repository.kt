package com.example.data

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow

class AppRepository(private val db: AppDatabase) {

    private val productDao = db.productDao()
    private val supplierDao = db.supplierDao()
    private val saleDao = db.saleDao()
    private val purchaseDao = db.purchaseDao()
    private val expenseDao = db.expenseDao()
    private val movementDao = db.inventoryMovementDao()
    private val configDao = db.businessConfigDao()

    // Products
    val allProducts: Flow<List<Product>> = productDao.getAllProducts()
    val lowStockProducts: Flow<List<Product>> = productDao.getLowStockProducts()
    fun searchProducts(query: String) = productDao.searchProducts(query)
    suspend fun getProductById(id: Int) = productDao.getProductById(id)
    suspend fun getProductByBarcode(barcode: String) = productDao.getProductByBarcode(barcode)
    
    suspend fun insertProduct(product: Product): Long {
        val id = productDao.insertProduct(product)
        // Record initial inventory movement if stock > 0
        if (product.stock > 0) {
            movementDao.insertMovement(
                InventoryMovement(
                    productId = id.toInt(),
                    productName = product.name,
                    type = "Entrada",
                    quantity = product.stock,
                    timestamp = System.currentTimeMillis(),
                    reason = "Registro inicial de producto"
                )
            )
        }
        return id
    }

    suspend fun updateProduct(product: Product, reason: String = "Edición manual de producto") {
        val oldProduct = productDao.getProductById(product.id)
        productDao.updateProduct(product)
        if (oldProduct != null && oldProduct.stock != product.stock) {
            val diff = product.stock - oldProduct.stock
            val type = if (diff > 0) "Entrada" else "Salida"
            movementDao.insertMovement(
                InventoryMovement(
                    productId = product.id,
                    productName = product.name,
                    type = type,
                    quantity = kotlin.math.abs(diff),
                    timestamp = System.currentTimeMillis(),
                    reason = reason
                )
            )
        }
    }

    suspend fun deleteProduct(product: Product) {
        productDao.deleteProduct(product)
        movementDao.insertMovement(
            InventoryMovement(
                productId = product.id,
                productName = product.name,
                type = "Salida",
                quantity = product.stock,
                timestamp = System.currentTimeMillis(),
                reason = "Eliminación de producto"
            )
        )
    }

    // Suppliers
    val allSuppliers: Flow<List<Supplier>> = supplierDao.getAllSuppliers()
    suspend fun getSupplierById(id: Int) = supplierDao.getSupplierById(id)
    suspend fun insertSupplier(supplier: Supplier) = supplierDao.insertSupplier(supplier)
    suspend fun updateSupplier(supplier: Supplier) = supplierDao.updateSupplier(supplier)
    suspend fun deleteSupplier(supplier: Supplier) = supplierDao.deleteSupplier(supplier)

    // Sales
    val allSales: Flow<List<Sale>> = saleDao.getAllSales()
    val allSaleItems: Flow<List<SaleItem>> = saleDao.getAllSaleItems()
    fun getSaleItemsForSale(saleId: Int) = saleDao.getSaleItemsForSale(saleId)
    fun getSalesByDateRange(start: Long, end: Long) = saleDao.getSalesByDateRange(start, end)

    suspend fun performSale(
        items: List<Pair<Product, Int>>, // Product and quantity sold
        paymentMethod: String,
        taxPercentage: Double
    ): Long {
        val totalAmount = items.sumOf { it.first.sellingPrice * it.second }
        val sale = Sale(
            timestamp = System.currentTimeMillis(),
            totalAmount = totalAmount,
            paymentMethod = paymentMethod,
            status = "Completada",
            taxPercentage = taxPercentage
        )
        val saleId = saleDao.insertSale(sale).toInt()

        for ((product, qty) in items) {
            val saleItem = SaleItem(
                saleId = saleId,
                productId = product.id,
                productName = product.name,
                quantity = qty,
                unitCost = product.cost,
                unitPrice = product.sellingPrice
            )
            saleDao.insertSaleItem(saleItem)

            // Decrement Stock
            val newStock = (product.stock - qty).coerceAtLeast(0)
            productDao.updateStock(product.id, newStock)

            // Record Movement
            movementDao.insertMovement(
                InventoryMovement(
                    productId = product.id,
                    productName = product.name,
                    type = "Salida",
                    quantity = qty,
                    timestamp = System.currentTimeMillis(),
                    reason = "Venta #$saleId"
                )
            )
        }
        return saleId.toLong()
    }

    suspend fun cancelSale(saleId: Int) {
        val sale = saleDao.getSaleById(saleId) ?: return
        if (sale.status == "Cancelada") return

        // Update status
        saleDao.updateSale(sale.copy(status = "Cancelada"))

        // Revert inventory
        val items = saleDao.getSaleItemsForSale(saleId).firstOrNull() ?: emptyList()
        for (item in items) {
            val product = productDao.getProductById(item.productId)
            if (product != null) {
                val newStock = product.stock + item.quantity
                productDao.updateStock(product.id, newStock)
                movementDao.insertMovement(
                    InventoryMovement(
                        productId = product.id,
                        productName = product.name,
                        type = "Entrada",
                        quantity = item.quantity,
                        timestamp = System.currentTimeMillis(),
                        reason = "Cancelación de Venta #$saleId"
                    )
                )
            }
        }
    }

    // Purchases (Compras a proveedores)
    val allPurchases: Flow<List<Purchase>> = purchaseDao.getAllPurchases()
    fun getPurchaseItemsForPurchase(purchaseId: Int) = purchaseDao.getPurchaseItemsForPurchase(purchaseId)

    suspend fun performPurchase(
        providerId: Int?,
        providerName: String?,
        items: List<Triple<Product, Int, Double>> // Product, Quantity, unitCost (new cost)
    ): Long {
        val totalAmount = items.sumOf { it.second * it.third }
        val purchase = Purchase(
            timestamp = System.currentTimeMillis(),
            providerId = providerId,
            providerName = providerName,
            totalAmount = totalAmount
        )
        val purchaseId = purchaseDao.insertPurchase(purchase).toInt()

        for ((product, qty, newCost) in items) {
            val purchaseItem = PurchaseItem(
                purchaseId = purchaseId,
                productId = product.id,
                productName = product.name,
                quantity = qty,
                unitCost = newCost
            )
            purchaseDao.insertPurchaseItem(purchaseItem)

            // Update product stock and check if cost increased
            val finalStock = product.stock + qty
            
            // "Alertas cuando aumente el precio de un producto respecto a la compra anterior."
            // We store the updated prices.
            val updatedProduct = product.copy(
                stock = finalStock,
                cost = newCost,
                lastCost = product.cost // Save previous cost as lastCost to show price increase alerts!
            )
            productDao.updateProduct(updatedProduct)

            // Log Inventory Movement
            movementDao.insertMovement(
                InventoryMovement(
                    productId = product.id,
                    productName = product.name,
                    type = "Entrada",
                    quantity = qty,
                    timestamp = System.currentTimeMillis(),
                    reason = "Compra #$purchaseId"
                )
            )
        }
        return purchaseId.toLong()
    }

    // Expenses
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    fun getExpensesByDateRange(start: Long, end: Long) = expenseDao.getExpensesByDateRange(start, end)
    suspend fun insertExpense(expense: Expense) = expenseDao.insertExpense(expense)
    suspend fun updateExpense(expense: Expense) = expenseDao.updateExpense(expense)
    suspend fun deleteExpense(expense: Expense) = expenseDao.deleteExpense(expense)

    // Movements
    val allMovements: Flow<List<InventoryMovement>> = movementDao.getAllMovements()
    fun getMovementsForProduct(productId: Int) = movementDao.getMovementsForProduct(productId)

    // Configuration
    val businessConfig: Flow<BusinessConfig?> = configDao.getConfig()
    suspend fun getConfigDirect() = configDao.getConfigDirect() ?: BusinessConfig()
    
    suspend fun updateConfig(config: BusinessConfig) {
        configDao.insertOrUpdateConfig(config)
    }

    suspend fun initializeConfigIfNeeded() {
        val current = configDao.getConfigDirect()
        if (current == null) {
            configDao.insertOrUpdateConfig(BusinessConfig())
            Log.d("AppRepository", "Initialized default BusinessConfig")
        }
    }
}
