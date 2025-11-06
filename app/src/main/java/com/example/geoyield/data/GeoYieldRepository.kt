package com.example.geoyield.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.AuthResult
import android.util.Log

// Importante: En un proyecto real, APP_ID debe ser tu ID de Canvas o un ID único
const val APP_ID = "geoyield-thesis-app"

// NOTA: Asumiendo que las Data Classes están definidas en un archivo Models.kt o importadas aquí.
// Usamos las definiciones del contexto anterior para asegurar la compilación.
/*
data class CropCycle(...)
data class UserProfile(...)
data class MarketYieldRate(...)
data class GeoEnvironmentData(...)
data class RegionalPrice(...)
*/

class GeoYieldRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val userId: String
) {
    // --- Rutas de Datos Privados y Públicos ---
    private fun getCycleCollectionRef() = db.collection("artifacts").document(APP_ID).collection("users").document(userId).collection("crop_cycles")
    private fun getProfileDocumentRef() = db.collection("artifacts").document(APP_ID).collection("users").document(userId)
    private fun getMarketRateCollectionRef() = db.collection("artifacts").document(APP_ID).collection("public").document("system_data").collection("market_yield_api")
    private fun getGeoEnvironmentCollectionRef() = db.collection("artifacts").document(APP_ID).collection("public").document("system_data").collection("geo_environment_api")
    private fun getRegionalMarketRef() = db.collection("artifacts").document(APP_ID).collection("public").document("system_data").collection("regional_market_api")

    // --- Autenticación REAL ---

    fun signInWithEmail(email: String, pass: String): Task<AuthResult> = auth.signInWithEmailAndPassword(email, pass)
    fun signUpWithEmail(email: String, pass: String): Task<AuthResult> = auth.createUserWithEmailAndPassword(email, pass)
    fun signInWithCredential(credential: AuthCredential): Task<AuthResult> = auth.signInWithCredential(credential)
    fun signInWithGoogle(credential: AuthCredential): Task<AuthResult> = signInWithCredential(credential)
    fun signInWithFacebook(credential: AuthCredential): Task<AuthResult> = signInWithCredential(credential)
    fun signOut() { auth.signOut() }

    // --- Ciclos de Cultivo (CRUD - REAL TIME) ---

    fun saveCropCycle(cycle: CropCycle) {
        val cycleMap = mapOf(
            "id" to cycle.id, "cropType" to cycle.cropType, "initialBudget" to cycle.initialBudget.toDouble(), // <-- Convertir a Double para Firestore
            "estimatedUnits" to cycle.estimatedUnits.toDouble(), "predictedYieldValue" to cycle.predictedYieldValue.toDouble(),
            "isCompleted" to cycle.isCompleted, "userId" to cycle.userId, "createdAt" to cycle.createdAt
        )
        getCycleCollectionRef().document(cycle.id).set(cycleMap)
            .addOnSuccessListener { Log.d("GeoYieldRepo", "Ciclo guardado.") }
            .addOnFailureListener { e -> Log.e("GeoYieldRepo", "Error al guardar ciclo: $e") }
    }

    fun getCropCycles(onCyclesUpdated: (List<CropCycle>) -> Unit): () -> Unit {
        val registration = getCycleCollectionRef()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null) { Log.e("GeoYieldRepo", "Error al escuchar ciclos: $e"); return@addSnapshotListener }
                val cycles = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        CropCycle(
                            id = doc.getString("id") ?: doc.id,
                            cropType = doc.getString("cropType") ?: "Desconocido",
                            initialBudget = (doc.get("initialBudget") as? Number)?.toFloat() ?: 0.0f, // <-- Conversión segura
                            estimatedUnits = (doc.get("estimatedUnits") as? Number)?.toFloat() ?: 0.0f, // <-- Conversión segura
                            predictedYieldValue = (doc.get("predictedYieldValue") as? Number)?.toFloat() ?: 0.0f, // <-- Conversión segura
                            isCompleted = doc.getBoolean("isCompleted") ?: false,
                            userId = doc.getString("userId") ?: "",
                            createdAt = doc.getLong("createdAt") ?: 0
                        )
                    } catch (e: Exception) { Log.e("GeoYieldRepo", "Error al parsear CropCycle: $e"); null }
                } ?: emptyList()
                onCyclesUpdated(cycles)
            }
        return { registration.remove() }
    }

    // --- Perfil de Usuario (REAL TIME) ---

    fun saveProfile(profile: UserProfile) {
        // Aseguramos que los floats se guarden como Double para Firestore
        val profileMap = mapOf(
            "userId" to profile.userId, "username" to profile.username, "email" to profile.email,
            "currency" to profile.currency, "farmLocation" to profile.farmLocation,
            "totalInvested" to profile.totalInvested.toDouble() // <-- Convertir a Double para Firestore
        )
        getProfileDocumentRef().set(profileMap)
            .addOnSuccessListener { Log.d("GeoYieldRepo", "Perfil actualizado.") }
            .addOnFailureListener { e -> Log.e("GeoYieldRepo", "Error al guardar perfil: $e") }
    }

    fun getProfile(onProfileUpdated: (UserProfile?) -> Unit): () -> Unit {
        val registration = getProfileDocumentRef().addSnapshotListener { snapshot, e ->
            if (e != null) { Log.e("GeoYieldRepo", "Error al escuchar perfil: $e"); return@addSnapshotListener }
            if (snapshot != null && snapshot.exists()) {
                val data = snapshot.data
                val profile = UserProfile(
                    userId = userId,
                    username = data?.get("username") as? String ?: "Inversor GeoYield",
                    email = auth.currentUser?.email ?: "",
                    currency = data?.get("currency") as? String ?: "USD",
                    farmLocation = data?.get("farmLocation") as? String ?: "Región Andina",
                    totalInvested = (data?.get("totalInvested") as? Number)?.toFloat() ?: 0.0f // <-- Conversión segura
                )
                onProfileUpdated(profile)
            } else { onProfileUpdated(null) }
        }
        return { registration.remove() }
    }

    // --- API Pública 1: Historial de Tasa de Mercado (REAL TIME) ---

    fun getMarketRateHistory(onRateHistoryUpdated: (List<MarketYieldRate>) -> Unit): () -> Unit {
        val registration = getMarketRateCollectionRef().orderBy("createdAt", Query.Direction.DESCENDING).limit(30)
            .addSnapshotListener { snapshot, e ->
                if (e != null) { Log.e("GeoYieldRepo", "Error al escuchar MarketRate History: $e"); return@addSnapshotListener }

                val history = snapshot?.documents?.mapNotNull { doc ->
                    MarketYieldRate(
                        id = doc.getString("id") ?: doc.id,
                        basePricePerUnit = (doc.get("basePricePerUnit") as? Number)?.toFloat() ?: 1.50f, // <-- Conversión segura
                        currency = doc.getString("currency") ?: "USD",
                        marketVolatility = (doc.get("marketVolatility") as? Number)?.toFloat() ?: 1.0f, // <-- Conversión segura
                        createdAt = doc.getLong("createdAt") ?: 0L
                    )
                } ?: emptyList()

                onRateHistoryUpdated(history)
            }
        return { registration.remove() }
    }

    // --- API Pública 3: Precios Regionales para Inversión (REAL TIME) ---

    fun getRegionalPrices(onPricesUpdated: (List<RegionalPrice>) -> Unit): () -> Unit {
        val registration = getRegionalMarketRef()
            .orderBy("dateUpdated", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null) { Log.e("GeoYieldRepo", "Error al escuchar Regional Prices: $e"); return@addSnapshotListener }

                val regionalPrices = snapshot?.documents?.mapNotNull { doc ->
                    RegionalPrice(
                        id = doc.getString("id") ?: doc.id,
                        product = doc.getString("product") ?: "Desconocido",
                        region = doc.getString("region") ?: "Perú",
                        pricePerUnit = (doc.get("pricePerUnit") as? Number)?.toFloat() ?: 0.0f, // <-- Conversión segura
                        unit = doc.getString("unit") ?: "Kg",
                        dateUpdated = doc.getLong("dateUpdated") ?: 0L
                    )
                } ?: emptyList()

                onPricesUpdated(regionalPrices)
            }
        return { registration.remove() }
    }

    // --- API Pública 2: Datos Geo Ambientales (REAL TIME) ---

    fun getLatestGeoEnvironment(onGeoUpdated: (GeoEnvironmentData?) -> Unit): () -> Unit {
        val registration = getGeoEnvironmentCollectionRef().orderBy("createdAt", Query.Direction.DESCENDING).limit(1)
            .addSnapshotListener { snapshot, e ->
                if (e != null) { Log.e("GeoYieldRepo", "Error al escuchar GeoData: $e"); return@addSnapshotListener }
                val doc = snapshot?.documents?.firstOrNull()
                val geoData = if (doc != null) GeoEnvironmentData(
                    soilQualityIndex = (doc.get("soilQualityIndex") as? Number)?.toFloat() ?: 0.8f, // <-- Conversión segura
                    weatherRiskFactor = (doc.get("weatherRiskFactor") as? Number)?.toFloat() ?: 0.15f, // <-- Conversión segura
                    irrigationAlert = doc.getBoolean("irrigationAlert") ?: false
                ) else GeoEnvironmentData()
                onGeoUpdated(geoData)
            }
        return { registration.remove() }
    }

    // --- Funciones de Simulación de APIs (REAL TIME - Escritura) ---

    fun simulateMarketApiChange(rate: Float, volatility: Float, currency: String) {
        val rateMap = mapOf(
            "basePricePerUnit" to rate.toDouble(), "marketVolatility" to volatility.toDouble(), "currency" to currency, "createdAt" to System.currentTimeMillis()
        )
        getMarketRateCollectionRef().add(rateMap).addOnFailureListener { e -> Log.e("GeoYieldRepo", "Error al simular API de Mercado: $e") }
    }

    fun simulateGeoApiChange(soil: Float, risk: Float, alert: Boolean) {
        val geoMap = mapOf(
            "soilQualityIndex" to soil.toDouble(), "weatherRiskFactor" to risk.toDouble(), "irrigationAlert" to alert, "createdAt" to System.currentTimeMillis()
        )
        getGeoEnvironmentCollectionRef().add(geoMap).addOnFailureListener { e -> Log.e("GeoYieldRepo", "Error al simular API Geo: $e") }
    }

    fun simulateRegionalPriceChange(product: String, region: String, price: Float) {
        val priceMap = mapOf(
            "product" to product, "region" to region, "pricePerUnit" to price.toDouble(), "unit" to "Kg", "dateUpdated" to System.currentTimeMillis()
        )
        getRegionalMarketRef().add(priceMap).addOnFailureListener { e -> Log.e("GeoYieldRepo", "Error al simular API Regional: $e") }
    }
}