package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AiPriceService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private const val MODEL = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    suspend fun comparePrice(productName: String, barcode: String?, currentPrice: Double): PriceComparisonResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext PriceComparisonResult(
                productName = productName,
                prices = emptyList(),
                marketAverage = 0.0,
                comparison = "error",
                justification = "La clave de la API de Gemini no está configurada. Por favor, regístrala en el panel de Secrets de AI Studio."
            )
        }

        val prompt = """
            Actúa como un agente inteligente de comparación de precios para tiendas de abarrotes en México/Latinoamérica.
            Analiza el producto '$productName' (Código de barras: ${barcode ?: "No proporcionado"}).
            El precio actual registrado en nuestra tienda es $currentPrice.
            
            Investiga o calcula los precios de mercado típicos para este mismo producto en supermercados o tiendas en línea de referencia (por ejemplo: Walmart, Bodega Aurrera, Chedraui, Soriana, Oxxo, etc. en México/LatAm).
            
            Devuelve un objeto JSON estrictamente formateado de la siguiente manera, sin texto adicional antes o después del JSON:
            {
              "productName": "Nombre oficial del producto",
              "prices": [
                { "source": "Walmart", "price": 24.50 },
                { "source": "Bodega Aurrera", "price": 23.90 },
                { "source": "Oxxo", "price": 28.00 }
              ],
              "marketAverage": 25.46,
              "comparison": "above", 
              "justification": "Breve explicación en español de por qué el precio actual está por encima, por debajo o en línea con el mercado, con consejos útiles de ajuste de precio para maximizar ganancia."
            }
            
            Nota para "comparison": 
            - "above" si el precio actual de nuestra tienda ($currentPrice) es mayor que el promedio del mercado por más de un 5%.
            - "below" si el precio actual de nuestra tienda ($currentPrice) es menor que el promedio del mercado por más de un 5%.
            - "inline" si el precio de nuestra tienda está en un rango del +/- 5% del promedio del mercado.
        """.trimIndent()

        val jsonRequest = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
            })
        }

        val requestBody = jsonRequest.toString().toRequestBody("application/json".toMediaType())
        val url = "$BASE_URL?key=$apiKey"

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: ""
                    return@withContext PriceComparisonResult(
                        productName = productName,
                        prices = emptyList(),
                        marketAverage = 0.0,
                        comparison = "error",
                        justification = "Error en la API de Gemini ($response): $errorBody"
                    )
                }

                val responseBodyString = response.body?.string() ?: ""
                val responseJson = JSONObject(responseBodyString)
                val candidates = responseJson.getJSONArray("candidates")
                val content = candidates.getJSONObject(0).getJSONObject("content")
                val parts = content.getJSONArray("parts")
                val responseText = parts.getJSONObject(0).getString("text")

                val parsedJson = JSONObject(responseText.trim())
                val pName = parsedJson.optString("productName", productName)
                val marketAvg = parsedJson.optDouble("marketAverage", 0.0)
                val comp = parsedJson.optString("comparison", "inline")
                val just = parsedJson.optString("justification", "")

                val priceList = mutableListOf<MarketPrice>()
                val pricesArray = parsedJson.optJSONArray("prices")
                if (pricesArray != null) {
                    for (i in 0 until pricesArray.length()) {
                        val pObj = pricesArray.getJSONObject(i)
                        priceList.add(
                            MarketPrice(
                                source = pObj.optString("source", ""),
                                price = pObj.optDouble("price", 0.0)
                            )
                        )
                    }
                }

                PriceComparisonResult(
                    productName = pName,
                    prices = priceList,
                    marketAverage = marketAvg,
                    comparison = comp,
                    justification = just
                )
            }
        } catch (e: Exception) {
            PriceComparisonResult(
                productName = productName,
                prices = emptyList(),
                marketAverage = 0.0,
                comparison = "error",
                justification = "No se pudo conectar con la IA: ${e.message}"
            )
        }
    }

    suspend fun getProductAiOpinion(
        productName: String,
        category: String,
        cost: Double,
        sellingPrice: Double,
        stock: Int,
        minStock: Int
    ): ProductAiOpinion = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext ProductAiOpinion(
                recommendedPrice = sellingPrice,
                marginPercentage = if (sellingPrice > 0) ((sellingPrice - cost) / sellingPrice) * 100 else 0.0,
                pricingOpinion = "La clave de la API de Gemini no está configurada. Por favor, regístrala en el panel de Secrets de AI Studio.",
                seasonality = "Clave API no configurada.",
                stockOpinion = "Clave API no configurada."
            )
        }

        val prompt = """
            Actúa como un experto consultor de abarrotes y negocios minoristas en México y Latinoamérica.
            Analiza el siguiente producto para dar una opinión profesional sobre su precio de venta sugerido, temporadas de mayor venta y niveles de stock.
            
            Producto: $productName
            Categoría: $category
            Costo de compra actual: $$cost
            Precio de venta actual: $$sellingPrice
            Inventario actual: $stock unidades
            Nivel mínimo de stock sugerido: $minStock unidades
            
            Queremos que determines:
            1. Un precio de venta sugerido óptimo y el porcentaje de margen correspondiente sobre el costo de compra.
            2. Tu opinión sobre el precio actual (¿es muy bajo?, ¿es muy alto?, ¿es justo?, ¿cómo maximizar ganancias?).
            3. Estacionalidad del producto: ¿En qué meses o temporadas del año se vende más y cuándo se vende menos? ¿En qué días o situaciones de la semana?
            4. Recomendación de stock: ¿Cuántas unidades se deberían tener en almacén como mínimo y máximo, y por qué?
            
            Devuelve un objeto JSON estrictamente formateado de la siguiente manera, sin texto adicional antes o después del JSON:
            {
              "recommendedPrice": 25.0,
              "marginPercentage": 30.0,
              "pricingOpinion": "Tu opinión detallada sobre el precio actual...",
              "seasonality": "Detalles completos de cuándo se vende más el producto y consejos de temporada...",
              "stockOpinion": "Tus recomendaciones sobre el nivel de stock a mantener..."
            }
        """.trimIndent()

        val jsonRequest = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
            })
        }

        val requestBody = jsonRequest.toString().toRequestBody("application/json".toMediaType())
        val url = "$BASE_URL?key=$apiKey"

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: ""
                    return@withContext ProductAiOpinion(
                        recommendedPrice = sellingPrice,
                        marginPercentage = 0.0,
                        pricingOpinion = "Error en la API de Gemini: $errorBody",
                        seasonality = "Error",
                        stockOpinion = "Error"
                    )
                }

                val responseBodyString = response.body?.string() ?: ""
                val responseJson = JSONObject(responseBodyString)
                val candidates = responseJson.getJSONArray("candidates")
                val content = candidates.getJSONObject(0).getJSONObject("content")
                val parts = content.getJSONArray("parts")
                val responseText = parts.getJSONObject(0).getString("text")

                val parsedJson = JSONObject(responseText.trim())
                ProductAiOpinion(
                    recommendedPrice = parsedJson.optDouble("recommendedPrice", sellingPrice),
                    marginPercentage = parsedJson.optDouble("marginPercentage", 0.0),
                    pricingOpinion = parsedJson.optString("pricingOpinion", "Sin opinión"),
                    seasonality = parsedJson.optString("seasonality", "Sin datos de estacionalidad"),
                    stockOpinion = parsedJson.optString("stockOpinion", "Sin recomendación de stock")
                )
            }
        } catch (e: Exception) {
            ProductAiOpinion(
                recommendedPrice = sellingPrice,
                marginPercentage = 0.0,
                pricingOpinion = "No se pudo conectar con la IA: ${e.message}",
                seasonality = "Error de conexión",
                stockOpinion = "Error de conexión"
            )
        }
    }

    suspend fun getReplenishmentAdvice(
        allProductsSummary: String,
        lowStockProductsSummary: String
    ): ReplenishmentAdvice = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext ReplenishmentAdvice(
                summary = "La clave de la API de Gemini no está configurada.",
                urgencyLevel = "Medio",
                buyingSuggestions = emptyList(),
                generalTips = "Por favor, configura tu API key."
            )
        }

        val prompt = """
            Actúa como un director de compras experto para tiendas de abarrotes y supermercados.
            Analiza el estado general de nuestro inventario y los productos con bajo stock para decirnos exactamente qué productos comprar/surtir, con qué urgencia y consejos de negociación o compra.
            
            Resumen de productos bajo alerta de stock:
            $lowStockProductsSummary
            
            Resumen de otros productos del catálogo:
            $allProductsSummary
            
            Determina:
            1. Un resumen ejecutivo del estado de suministro de la tienda.
            2. Nivel de urgencia de reabastecimiento general ("Alto", "Medio", "Bajo").
            3. Lista de sugerencias de compra específicas para los productos más urgentes.
            4. Consejos generales de abasto o estrategias de compra para la tienda.
            
            Devuelve un objeto JSON estrictamente formateado de la siguiente manera, sin texto adicional antes o después del JSON:
            {
              "summary": "Resumen ejecutivo en español...",
              "urgencyLevel": "Alto", 
              "buyingSuggestions": [
                {
                  "productName": "Nombre del producto",
                  "recommendedAction": "Surtir urgente 20 unidades",
                  "reason": "Explicación breve de por qué surtirlo ahora..."
                }
              ],
              "generalTips": "Consejos y estrategias generales de compras..."
            }
        """.trimIndent()

        val jsonRequest = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
            })
        }

        val requestBody = jsonRequest.toString().toRequestBody("application/json".toRequestBody().contentType())
        val url = "$BASE_URL?key=$apiKey"

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: ""
                    return@withContext ReplenishmentAdvice(
                        summary = "Error de API: $errorBody",
                        urgencyLevel = "Bajo",
                        buyingSuggestions = emptyList(),
                        generalTips = ""
                    )
                }

                val responseBodyString = response.body?.string() ?: ""
                val responseJson = JSONObject(responseBodyString)
                val candidates = responseJson.getJSONArray("candidates")
                val content = candidates.getJSONObject(0).getJSONObject("content")
                val parts = content.getJSONArray("parts")
                val responseText = parts.getJSONObject(0).getString("text")

                val parsedJson = JSONObject(responseText.trim())
                val summary = parsedJson.optString("summary", "")
                val urgencyLevel = parsedJson.optString("urgencyLevel", "Medio")
                val generalTips = parsedJson.optString("generalTips", "")

                val suggestionsList = mutableListOf<BuyingSuggestionItem>()
                val suggestionsArray = parsedJson.optJSONArray("buyingSuggestions")
                if (suggestionsArray != null) {
                    for (i in 0 until suggestionsArray.length()) {
                        val sObj = suggestionsArray.getJSONObject(i)
                        suggestionsList.add(
                            BuyingSuggestionItem(
                                productName = sObj.optString("productName", ""),
                                recommendedAction = sObj.optString("recommendedAction", ""),
                                reason = sObj.optString("reason", "")
                            )
                        )
                    }
                }

                ReplenishmentAdvice(
                    summary = summary,
                    urgencyLevel = urgencyLevel,
                    buyingSuggestions = suggestionsList,
                    generalTips = generalTips
                )
            }
        } catch (e: Exception) {
            ReplenishmentAdvice(
                summary = "Error de conexión: ${e.message}",
                urgencyLevel = "Medio",
                buyingSuggestions = emptyList(),
                generalTips = "Verifica tu conexión de red o clave API de Gemini."
            )
        }
    }
}

data class ProductAiOpinion(
    val recommendedPrice: Double,
    val marginPercentage: Double,
    val pricingOpinion: String,
    val seasonality: String,
    val stockOpinion: String
)

data class BuyingSuggestionItem(
    val productName: String,
    val recommendedAction: String,
    val reason: String
)

data class ReplenishmentAdvice(
    val summary: String,
    val urgencyLevel: String, // "Alto", "Medio", "Bajo"
    val buyingSuggestions: List<BuyingSuggestionItem>,
    val generalTips: String
)

data class PriceComparisonResult(
    val productName: String,
    val prices: List<MarketPrice>,
    val marketAverage: Double,
    val comparison: String, // "above", "below", "inline", "error"
    val justification: String
)

data class MarketPrice(
    val source: String,
    val price: Double
)
