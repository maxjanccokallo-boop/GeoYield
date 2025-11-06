package com.example.geoyield.data

import java.util.UUID

/**
 * # 🌾 Modelos de Datos GeoYield 📈
 *
 * Contiene todas las estructuras de datos (Data Classes) utilizadas para la comunicación
 * con la base de datos (Firestore) y la gestión del estado en el ViewModel.
 *
 * ---
 *
 * 1. Modelos del Sistema (APIs Públicas)
 * 2. Modelos del Usuario (Datos Privados)
 */

// ---
// ## 1. Modelos del Sistema (APIs Públicas)
// Estos datos son consultados de APIs externas o de la sección pública de Firestore.
// ---

/**
 * Representa la tasa de rendimiento del mercado global para un producto.
 * Utilizado para calcular el riesgo financiero y la tendencia.
 */
data class MarketYieldRate(
    val id: String = UUID.randomUUID().toString(),
    val basePricePerUnit: Float = 1.50f, // Precio base de la unidad (ej: USD/Kg)
    val currency: String = "USD",
    val marketVolatility: Float = 1.0f, // Volatilidad (Riesgo Financiero, 1.0 es neutral)
    val createdAt: Long = System.currentTimeMillis() // Timestamp de la lectura de la API
)

/**
 * Representa los datos ambientales y geográficos de una región específica.
 * Utilizado para calcular el riesgo de cultivo.
 */
data class GeoEnvironmentData(
    val id: String = UUID.randomUUID().toString(),
    val soilQualityIndex: Float = 0.8f, // Índice de calidad del suelo (0.0 a 1.0)
    val weatherRiskFactor: Float = 0.15f, // Riesgo climático (0.0 a 1.0)
    val irrigationAlert: Boolean = false, // Alerta de necesidad de riego
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Representa el precio de un producto en un mercado regional específico.
 * Utilizado para sugerencias de inversión y comparación de mercados.
 */
data class RegionalPrice(
    val id: String = UUID.randomUUID().toString(),
    val product: String = "Papa", // Nombre del producto (ej: Maíz, Quinua)
    val region: String = "Lima", // Región de la cotización
    val pricePerUnit: Float = 0.0f, // Precio actual en esa región
    val unit: String = "Kg", // Unidad de medida
    val dateUpdated: Long = System.currentTimeMillis()
)


// ---
// ## 2. Modelos del Usuario (Datos Privados)
// Estos datos se almacenan en la sección privada (colección del usuario) de Firestore.
// ---

/**
 * Representa una inversión o ciclo de cultivo que el usuario ha iniciado.
 */
data class CropCycle(
    val id: String = UUID.randomUUID().toString(),
    val cropType: String = "Maíz",
    val initialBudget: Float = 1000.0f,
    val estimatedUnits: Float = 5000.0f, // Unidades de cosecha estimadas
    val predictedYieldValue: Float = 0.0f, // Valor monetario de la cosecha esperado (neto)
    val isCompleted: Boolean = false, // Indica si el ciclo ha finalizado
    val userId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Contiene la información de configuración y perfil del inversor.
 */
data class UserProfile(
    val userId: String = "",
    val username: String = "Inversor GeoYield",
    val email: String = "",
    val currency: String = "USD",
    val farmLocation: String = "Región Andina", // Ubicación principal o de referencia
    val totalInvested: Float = 0.0f // Suma de todos los initialBudget de los ciclos
)