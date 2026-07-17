package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val barcode: String,
    val name: String,
    val category: String,
    val providerId: Int? = null,
    val cost: Double,
    val sellingPrice: Double,
    val stock: Int,
    val minStockAlert: Int,
    val photoUri: String? = null,
    val lastCost: Double = cost
)

@Entity(tableName = "suppliers")
data class Supplier(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String,
    val address: String,
    val observations: String,
    val visitDays: String // Comma separated list of days, e.g., "Lunes, Jueves"
)

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val totalAmount: Double,
    val paymentMethod: String, // "Efectivo", "Transferencia", "Tarjeta"
    val status: String, // "Completada", "Cancelada"
    val taxPercentage: Double
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val saleId: Int,
    val productId: Int,
    val productName: String,
    val quantity: Int,
    val unitCost: Double,
    val unitPrice: Double
)

@Entity(tableName = "purchases")
data class Purchase(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val providerId: Int?,
    val providerName: String?,
    val totalAmount: Double
)

@Entity(tableName = "purchase_items")
data class PurchaseItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val purchaseId: Int,
    val productId: Int,
    val productName: String,
    val quantity: Int,
    val unitCost: Double
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val description: String,
    val amount: Double,
    val category: String, // "Servicios", "Renta", "Sueldos", "Otros"
    val timestamp: Long
)

@Entity(tableName = "inventory_movements")
data class InventoryMovement(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productId: Int,
    val productName: String,
    val type: String, // "Entrada", "Salida", "Ajuste"
    val quantity: Int,
    val timestamp: Long,
    val reason: String
)

@Entity(tableName = "business_config")
data class BusinessConfig(
    @PrimaryKey val id: Int = 1,
    val taxPercentage: Double = 16.0,
    val currencySymbol: String = "$",
    val businessName: String = "AbarroControl",
    val isDarkTheme: Boolean = false
)
