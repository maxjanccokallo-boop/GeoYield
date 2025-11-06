package com.example.geoyield.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.geoyield.data.CropCycle
import com.example.geoyield.data.GeoEnvironmentData
import com.example.geoyield.data.GeoYieldRepository
import com.example.geoyield.data.MarketYieldRate
import com.example.geoyield.data.RegionalPrice
import com.example.geoyield.data.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import android.util.Log // Para logs de análisis

/**
 * Clase de soporte para el estado del flujo de Nuevo Ciclo.
 */
data class NewCycleData(
    val locationName: String = "",
    val crop: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val isLocationSelected: Boolean = false
)

class GeoYieldViewModel(
    val repository: GeoYieldRepository,
    initialUserId: String,
    private val auth: FirebaseAuth
) : ViewModel() {

    // --- ESTADO Y DATOS DE LA APLICACIÓN ---

    // Datos del usuario y ciclos
    var cropCycles by mutableStateOf<List<CropCycle>>(emptyList())
        private set
    var userProfile by mutableStateOf<UserProfile?>(null)
        private set

    // APIs Públicas: Estado Global
    var marketRate by mutableStateOf<MarketYieldRate?>(null) // Tasa más reciente
        private set
    var geoEnvironmentData by mutableStateOf<GeoEnvironmentData?>(null)
        private set
    var regionalPrices by mutableStateOf<List<RegionalPrice>>(emptyList())
        private set
    var marketRateHistory by mutableStateOf<List<MarketYieldRate>>(emptyList()) // Historial (para gráficas)
        private set

    // 🔥 ANÁLISIS DE INTELIGENCIA DE NEGOCIO 🔥
    var priceTrend by mutableStateOf<String>("Analizando tendencia...")
        private set
    var investmentRecommendation by mutableStateOf<String>("Analizando oportunidades de inversión...")
        private set

    // Estado del flujo de Nuevo Ciclo (usado por MapSelection y CropSelection)
    var currentNewCycleData by mutableStateOf(NewCycleData())
        private set

    // Autenticación y Estado de la UI
    var isLoading by mutableStateOf(true)
    var isAuthenticated by mutableStateOf(false)

    val currentUserId = initialUserId
    private var removeCycleListener: (() -> Unit)? = null
    private var removeProfileListener: (() -> Unit)? = null
    private var removeMarketRateListener: (() -> Unit)? = null
    private var removeGeoEnvListener: (() -> Unit)? = null
    private var removeRegionalPriceListener: (() -> Unit)? = null

    init {
        // Observador de Estado de Autenticación (Firebase Auth)
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            isAuthenticated = user != null
            isLoading = false
            if (isAuthenticated) {
                startDataListeners()
            } else {
                stopDataListeners()
                // Limpiar el perfil al cerrar sesión
                userProfile = null
            }
        }
    }

    /**
     * Inicia todos los SnapshotListeners de Firestore al autenticarse.
     */
    private fun startDataListeners() {
        stopDataListeners() // Asegurar que no haya duplicados

        // 1. LISTENERS DE DATOS DE USUARIO
        removeProfileListener = repository.getProfile { newProfile ->
            userProfile = newProfile
            // Si el perfil es nulo (nuevo usuario), creamos uno por defecto y lo guardamos.
            if (newProfile == null) {
                val newUserProfile = UserProfile(
                    userId = currentUserId,
                    email = auth.currentUser?.email ?: "",
                    username = auth.currentUser?.displayName ?: "Inversor GeoYield"
                )
                repository.saveProfile(newUserProfile)
            }
        }
        removeCycleListener = repository.getCropCycles { newCycles -> cropCycles = newCycles }

        // 2. LISTENERS DE APIs PÚBLICAS
        removeGeoEnvListener = repository.getLatestGeoEnvironment { newGeo ->
            geoEnvironmentData = newGeo
        }

        // 3. LISTENER DE HISTORIAL DE MERCADO (Dispara el análisis de tendencias)
        removeMarketRateListener = repository.getMarketRateHistory { history ->
            marketRateHistory = history
            marketRate = history.firstOrNull() // El precio principal es el más reciente
            // 🔥 Ejecutar análisis de tendencia
            if (history.isNotEmpty()) {
                runMarketAnalysis(history)
            }
        }

        // 4. LISTENER DE PRECIOS REGIONALES
        removeRegionalPriceListener = repository.getRegionalPrices { prices ->
            regionalPrices = prices
        }
    }

    private fun stopDataListeners() {
        removeCycleListener?.invoke()
        removeProfileListener?.invoke()
        removeMarketRateListener?.invoke()
        removeGeoEnvListener?.invoke()
        removeRegionalPriceListener?.invoke()
    }

    // --- LÓGICA DE NEGOCIO CENTRAL: ANÁLISIS DE TENDENCIAS ---

    /**
     * Calcula la tendencia y la recomendación de inversión.
     */
    private fun runMarketAnalysis(history: List<MarketYieldRate>) {
        if (history.size < 5) {
            priceTrend = "Datos insuficientes (solo ${history.size})"
            investmentRecommendation = "Esperar más datos históricos para determinar la tendencia."
            return
        }

        // Comparación clave: Precio más reciente (índice 0) vs 5to dato más reciente (índice 4)
        val latestPrice = history.first().basePricePerUnit
        val olderPrice = history[4].basePricePerUnit
        val percentageChange = ((latestPrice - olderPrice) / olderPrice) * 100

        val volatility = history.first().marketVolatility

        priceTrend = when {
            percentageChange > 3.0f -> "📈 Fuerte Alza (+${"%.1f".format(percentageChange)}%)"
            percentageChange > 0.5f -> "🔼 Alza Moderada (+${"%.1f".format(percentageChange)}%)"
            percentageChange < -3.0f -> "📉 Fuerte Caída (${"%.1f".format(percentageChange)}%)"
            percentageChange < -0.5f -> "🔻 Caída Moderada (${"%.1f".format(percentageChange)}%)"
            else -> "↔️ Estable"
        }

        // Lógica de Recomendación (combinando tendencia y volatilidad)
        investmentRecommendation = when {
            priceTrend.contains("Fuerte Alza") && volatility < 1.1f ->
                "✅ ¡INVERSIÓN FUERTE! Precio al alza y riesgo bajo."
            volatility > 1.3f && priceTrend.contains("Caída") ->
                "🛑 ALERTA MÁXIMA. Riesgo alto, evitar inversión en este producto."
            priceTrend.contains("Estable") && volatility < 1.1f ->
                "🟡 Oportunidad moderada. Buen riesgo, pero bajo potencial de crecimiento."
            else -> "Investigación adicional. Analizar precios regionales."
        }
    }

    // --- Lógica de Negocio Central: Cálculo Predictivo ---
    fun calculatePredictedValue(estimatedUnits: Float, initialBudget: Float): Float {
        val market = marketRate ?: MarketYieldRate()
        val geo = geoEnvironmentData ?: GeoEnvironmentData()

        // Asumiendo que el riesgo se aplica al precio y la supervivencia se aplica a las unidades
        val adjustedPrice = market.basePricePerUnit * (1.0f - (market.marketVolatility - 1.0f).coerceIn(-0.5f, 0.5f))
        val survivalFactor = geo.soilQualityIndex * (1.0f - geo.weatherRiskFactor)

        val finalUnits = estimatedUnits * survivalFactor
        val grossValue = finalUnits * adjustedPrice

        return grossValue - initialBudget
    }

    // --- Funciones de Persistencia y CRUD ---

    /**
     * Guarda un nuevo ciclo y actualiza el total invertido del perfil.
     */
    fun saveNewCycle(budget: Float, units: Float) {
        val predictedValue = calculatePredictedValue(units, budget)
        val newCycle = CropCycle(
            cropType = currentNewCycleData.crop,
            initialBudget = budget,
            estimatedUnits = units,
            predictedYieldValue = predictedValue,
            userId = currentUserId
        )
        repository.saveCropCycle(newCycle)

        // Actualizar el total invertido en Firestore
        userProfile?.let { profile ->
            repository.saveProfile(profile.copy(totalInvested = profile.totalInvested + budget))
        }
        // Limpiar el estado del flujo después de guardar
        currentNewCycleData = NewCycleData()
    }

    fun toggleCycleCompletion(cycle: CropCycle) {
        repository.saveCropCycle(cycle.copy(isCompleted = !cycle.isCompleted))
    }

    fun updateProfile(newProfile: UserProfile) {
        // Asegurar que el total invertido no se pierda si solo se actualiza el nombre, etc.
        repository.saveProfile(newProfile.copy(totalInvested = userProfile?.totalInvested ?: 0.0f))
    }

    // --- FLUJO API/MAPA (Funciones de Soporte) ---

    fun updateNewCycleLocation(location: String, lat: Double = 0.0, lon: Double = 0.0) {
        currentNewCycleData = currentNewCycleData.copy(
            locationName = location,
            lat = lat,
            lon = lon,
            isLocationSelected = true
        )
        // Simular el efecto de la API Geo/Regional al cambiar la ubicación
        repository.simulateRegionalPriceChange("Quinua", location, (3.0f + (lat % 10)).toFloat())
        repository.simulateGeoApiChange(
            soil = (0.7f + (lon % 1)).toFloat().coerceIn(0.6f, 1.0f),
            risk = (0.1f + (lat % 5)).toFloat().coerceIn(0.1f, 0.5f),
            alert = location.contains("Lima")
        )
    }

    fun updateNewCycleCrop(crop: String) {
        currentNewCycleData = currentNewCycleData.copy(crop = crop)
        // Simular la actualización de la MarketYieldRate para el cultivo específico
        val volatility = when (crop) { "Quinua" -> 1.25f; "Maíz" -> 0.90f; else -> 1.0f }
        repository.simulateMarketApiChange(
            rate = (marketRate?.basePricePerUnit ?: 1.5f) * 1.05f,
            volatility = volatility,
            currency = "USD"
        )
    }

    // --- Funciones de Simulación de APIs ---
    fun simulateMarketApiChange(rate: Float, volatility: Float, currency: String) = repository.simulateMarketApiChange(rate, volatility, currency)
    fun simulateGeoApiChange(soil: Float, risk: Float, alert: Boolean) = repository.simulateGeoApiChange(soil, risk, alert)
    fun simulateRegionalPriceChange(product: String, region: String, price: Float) = repository.simulateRegionalPriceChange(product, region, price)

    // Limpieza de recursos al destruir el ViewModel
    override fun onCleared() {
        super.onCleared()
        stopDataListeners()
    }
}

// Factory para inyectar dependencias (SIN CAMBIOS)
class GeoYieldViewModelFactory(
    private val repository: GeoYieldRepository,
    private val userId: String,
    private val auth: FirebaseAuth
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GeoYieldViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GeoYieldViewModel(repository, userId, auth) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}