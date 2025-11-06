package com.example.geoyield

import android.app.Activity
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState

import com.example.geoyield.data.GeoYieldRepository
import com.example.geoyield.viewmodel.GeoYieldViewModel
import com.example.geoyield.data.CropCycle
import com.example.geoyield.data.UserProfile
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.android.gms.tasks.Task
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import kotlinx.coroutines.launch
import kotlin.text.toFloatOrNull


sealed class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    object Dashboard : Screen("dashboard", "Dashboard", Icons.Filled.Home)
    object Cycles : Screen("cycles", "Ciclos", Icons.AutoMirrored.Filled.ListAlt)
    object Analysis : Screen("analysis", "Análisis", Icons.AutoMirrored.Filled.TrendingUp)
    object Settings : Screen("settings", "Configuración", Icons.Filled.Settings)

    object Auth : Screen("auth", "Iniciar Sesión")
    object NewCycle : Screen("new_cycle", "Nuevo Ciclo")
    object CycleDetail : Screen("cycle_detail/{cycleId}", "Detalle Ciclo")
    object MarketData : Screen("analysis_market", "Datos Mercado")
    object GeoData : Screen("analysis_geo", "Datos Geo")
    object Summary : Screen("reports_summary", "Reporte Financiero")
    object Help : Screen("help", "Ayuda")
    object PhoneAuth : Screen("phone_auth", "Verificación por Celular")

    object MapSelection : Screen("map_selection", "Elegir Ubicación")
    object CropSelection : Screen("crop_selection", "Elegir Cultivo")
}

val bottomNavItems = listOf(Screen.Dashboard, Screen.Cycles, Screen.Analysis, Screen.Settings)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeoYieldApp(navController: NavHostController, viewModel: GeoYieldViewModel) {
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val isAuthRoute = currentRoute == Screen.Auth.route || currentRoute == Screen.PhoneAuth.route
    val showBottomBar = viewModel.isAuthenticated && bottomNavItems.any { it.route == currentRoute }
    val userProfile = viewModel.userProfile // UserProfile es nullable

    Scaffold(
        topBar = {
            if (viewModel.isAuthenticated && !isAuthRoute) {
                TopAppBar(
                    title = { Text("GeoYield") },
                    actions = {
                        IconButton(onClick = { navController.navigate(Screen.Help.route) }) {
                            Icon(Icons.AutoMirrored.Filled.Help, contentDescription = "Ayuda")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                BottomNavigationBar(navController)
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            if (viewModel.isAuthenticated && !isAuthRoute) {
                // 🔥 FIX NULIDAD: Acceso seguro al email
                Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)).padding(4.dp)) {
                    Text("Conectado: ${userProfile?.email ?: "Cargando..."}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }

            if (viewModel.isLoading) {
                LoadingScreen()
            } else if (!viewModel.isAuthenticated) {
                AppNavHost(navController, viewModel, startDestination = Screen.Auth.route)
            } else {
                AppNavHost(navController, viewModel, startDestination = Screen.Dashboard.route)
            }
        }
    }
}

@Composable
fun AppNavHost(navController: NavHostController, viewModel: GeoYieldViewModel, startDestination: String) {
    NavHost(navController = navController, startDestination = startDestination) {
        composable(Screen.Auth.route) { AuthScreen(navController, viewModel) }
        composable(Screen.Dashboard.route) { HomeScreen(navController, viewModel) }
        composable(Screen.Cycles.route) { CycleListScreen(navController, viewModel) }
        composable(Screen.NewCycle.route) { NewCycleScreen(navController, viewModel) }
        composable(Screen.CycleDetail.route) { CycleDetailScreen() }
        composable(Screen.Analysis.route) { YieldAnalysisScreen(navController, viewModel) }
        composable(Screen.MarketData.route) { MarketDataScreen(viewModel) }
        composable(Screen.GeoData.route) { GeoDataScreen(viewModel) }
        composable(Screen.Summary.route) { SummaryScreen() }
        composable(Screen.Settings.route) { FarmSettingsScreen(navController, viewModel) }
        composable(Screen.Help.route) { HelpScreen() }
        composable(Screen.PhoneAuth.route) { PhoneAuthScreen() }
        composable(Screen.MapSelection.route) { MapSelectionScreen(navController, viewModel) }
        composable(Screen.CropSelection.route) { CropSelectionScreen(navController, viewModel) }
    }
}


@Composable
fun HomeScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {

    val userProfile = viewModel.userProfile
    val marketRate = viewModel.marketRate
    val geoData = viewModel.geoEnvironmentData

    val userName = userProfile?.username ?: "Agricultor"
    val cyclesCount = viewModel.cropCycles.size


    val marketVol = marketRate?.marketVolatility ?: 0f
    val weatherRisk = geoData?.weatherRiskFactor ?: 0f

    val totalRisk = marketVol + weatherRisk
    val riskColor = when {
        totalRisk > 1.5f -> MaterialTheme.colorScheme.error
        totalRisk > 0.8f -> Color(0xFFFFA500) // Naranja
        else -> Color(0xFF00C853) // Verde
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Hola, $userName", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Tu Panel de Control Financiero Agrícola", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(24.dp))

        // 1. Tarjeta de Riesgo Predictivo (Foco principal de la app)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Riesgo Global Actual", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.Warning, contentDescription = "Riesgo", tint = riskColor, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(8.dp))

                // 🔥 FIX ESTILO: Usar HorizontalDivider en lugar de Divider
                HorizontalDivider(thickness = 1.dp, color = riskColor.copy(alpha = 0.5f))
                Spacer(Modifier.height(8.dp))

                Text("Nivel de Riesgo: ${"%.1f".format(totalRisk)}", style = MaterialTheme.typography.headlineSmall, color = riskColor)
                Text("Detalle del Riesgo: Mercado (%.1f) y Clima (%.1f)".format(marketVol, weatherRisk), style = MaterialTheme.typography.bodyMedium)

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = { navController.navigate(Screen.Analysis.route) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Análisis Completo")
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // 2. Resumen de Inversiones (Tarjetas de datos)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            InfoCard(
                title = "Ciclos Activos",
                value = cyclesCount.toString(),
                icon = Icons.Default.Inventory,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(16.dp))
            InfoCard(
                title = "Invertido Total", // Renombrado para reflejar totalInvested
                // 🔥 FIX NULIDAD: Usar totalInvested con valor por defecto
                value = "$%.2f".format(userProfile?.totalInvested ?: 0f),
                icon = Icons.Default.AttachMoney,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(24.dp))


        Button(
            onClick = { navController.navigate(Screen.NewCycle.route) },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("💰 Iniciar Nuevo Ciclo de Inversión", style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            QuickActionButton(
                text = "Reporte Financiero",
                icon = Icons.Default.Summarize,
                onClick = { navController.navigate(Screen.Summary.route) },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(16.dp))
            QuickActionButton(
                text = "Datos Geo",
                icon = Icons.Default.LocationOn,
                onClick = { navController.navigate(Screen.GeoData.route) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun NewCycleScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {
    var budget by remember { mutableStateOf("") }
    var units by remember { mutableStateOf("") }
    val selectedCrop = viewModel.currentNewCycleData.crop
    val selectedLocation = viewModel.currentNewCycleData.locationName

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Planificación del Ciclo", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 16.dp))

        OutlinedCard(
            onClick = { navController.navigate(Screen.MapSelection.route) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        ) {
            ListItem(
                headlineContent = { Text("Ubicación del Cultivo") },
                supportingContent = { Text(selectedLocation.ifEmpty { "Toca para elegir en el mapa" }) },
                leadingContent = { Icon(Icons.Default.Place, null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }
            )
        }

        OutlinedCard(
            onClick = {
                if (selectedLocation.isNotEmpty()) {
                    navController.navigate(Screen.CropSelection.route)
                }
            },
            enabled = selectedLocation.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        ) {
            ListItem(
                headlineContent = { Text("Cultivo y Previsión") },
                supportingContent = { Text(selectedCrop.ifEmpty { "Selecciona un cultivo (basado en Geo/Mercado)" }) },
                leadingContent = { Icon(Icons.Default.Agriculture, null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }
            )
        }

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("Presupuesto Inicial ($)") }, leadingIcon = { Icon(Icons.Filled.AttachMoney, null) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = units, onValueChange = { units = it }, label = { Text("Unidades Estimadas (kg/ton)") }, leadingIcon = { Icon(Icons.Filled.Numbers, null) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))

        val predictedValue = remember(budget, units, selectedCrop) {
            val b = budget.toFloatOrNull() ?: 0f
            val u = units.toFloatOrNull() ?: 0f
            if (b > 0 && u > 0 && selectedCrop.isNotEmpty()) {
                viewModel.calculatePredictedValue(u, b)
            } else 0f
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Rendimiento Esperado (Neto):", style = MaterialTheme.typography.titleMedium)
                Text("\$${"%.2f".format(predictedValue)}", style = MaterialTheme.typography.displaySmall, color = if (predictedValue > 0) Color(0xFF00C853) else MaterialTheme.colorScheme.error)
            }
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                if (budget.toFloatOrNull() != null && units.toFloatOrNull() != null && selectedCrop.isNotEmpty()) {
                    // Llama al método final de guardado con la data del ViewModel
                    viewModel.saveNewCycle(budget.toFloatOrNull()!!, units.toFloatOrNull()!!)
                    navController.popBackStack()
                }
            },
            enabled = budget.isNotEmpty() && units.isNotEmpty() && selectedCrop.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Guardar Ciclo")
        }
    }
}

@Composable
fun MapSelectionScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {
    var selectedLocation by remember { mutableStateOf("Lat: 40.7, Lon: -74.0 (Nueva York)") }

    Column(modifier = Modifier.fillMaxSize()) {
        Text("Selecciona la Ubicación de la Granja", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(16.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text("", color = Color.Gray)
            }
        }

        Text("Ubicación Seleccionada: $selectedLocation", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
        Text("El análisis de riesgo y los cultivos sugeridos se actualizarán automáticamente.", style = MaterialTheme.typography.labelMedium, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                viewModel.updateNewCycleLocation(selectedLocation)
                navController.popBackStack()
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Text("Confirmar Ubicación")
        }
    }
}

@Composable
fun CropSelectionScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {
    // 🔥 FIX NULIDAD: Obtener datos del ViewModel de forma segura
    val marketVol = viewModel.marketRate?.marketVolatility ?: 0f
    val weatherRisk = viewModel.geoEnvironmentData?.weatherRiskFactor ?: 0f
    //val weatherCondition = viewModel.geoEnvironmentData?.weatherCondition ?: "Cambios"

    val recommendedCrops = listOf(
        "Maíz" to "Alto potencial (Riesgo Mercado: %.1f)".format(marketVol),
        "Trigo" to "Rendimiento estable (Riesgo Clima: %.1f)".format(weatherRisk),
        //"Soja" to "Potencial medio, alto riesgo de $weatherCondition"
    )
    var selectedCrop by remember { mutableStateOf(viewModel.currentNewCycleData.crop) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text("Cultivos Sugeridos (Análisis Geo/Mercado)", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(16.dp))
        Text("Basado en: ${viewModel.currentNewCycleData.locationName}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))

        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), modifier = Modifier.weight(1f)) {
            items(recommendedCrops) { (cropName, recommendation) ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { selectedCrop = cropName },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selectedCrop == cropName) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Row(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cropName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(recommendation, style = MaterialTheme.typography.bodySmall)
                        }
                        RadioButton(selected = selectedCrop == cropName, onClick = { selectedCrop = cropName })
                    }
                }
            }
        }

        Button(
            onClick = {
                if (selectedCrop.isNotEmpty()) {
                    viewModel.updateNewCycleCrop(selectedCrop)
                    navController.popBackStack()
                }
            },
            enabled = selectedCrop.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Text("Confirmar Cultivo ($selectedCrop)")
        }
    }
}

// --- Análisis (Muestra datos de APIs) ---

@Composable
fun MarketDataScreen(viewModel: GeoYieldViewModel) {
    // 🔥 FIX NULIDAD
    val marketRate = viewModel.marketRate
    val lastUpdate = "2025-11-05 10:30 AM"

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("📈 Datos de Mercado en Tiempo Real", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Última Actualización: $lastUpdate", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Volatilidad Global", style = MaterialTheme.typography.titleLarge)
                Text("${marketRate?.marketVolatility ?: "N/A"}", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.error)
                //Text("El mercado ha experimentado fluctuaciones por ${marketRate?.reason ?: "datos no disponibles"}." , style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(24.dp))

        Text("Precios Promedio por Producto", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        // Simulación de Tabla de Precios con LazyColumn
        LazyColumn(modifier = Modifier.height(200.dp)) {
            items(listOf("Maíz" to "0.35 USD/kg (🔻 -1.2%)", "Trigo" to "0.28 USD/kg (▲ +0.5%)", "Soja" to "0.51 USD/kg (— 0.0%)")) { (product, price) ->
                ListItem(
                    headlineContent = { Text(product) },
                    supportingContent = { Text(price) },
                    leadingContent = { Icon(Icons.Default.TrendingUp, null) }
                )
            }
        }
    }
}

@Composable
fun GeoDataScreen(viewModel: GeoYieldViewModel) {
    // 🔥 FIX NULIDAD
    val geoData = viewModel.geoEnvironmentData
    val location = viewModel.userProfile?.farmLocation ?: "N/A"

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("☁️ Datos Geográficos y Ambientales", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Localidad: $location", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Factor de Riesgo Climático", style = MaterialTheme.typography.titleLarge)
                Text("${geoData?.weatherRiskFactor ?: "N/A"}", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                //Text("Previsión de ${geoData?.weatherCondition ?: "condición desconocida"} y su impacto en el suelo.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(24.dp))

        Text("Alertas Geo Específicas", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        ListItem(
            headlineContent = { Text("Alerta de Plagas Nivel 2") },
            supportingContent = { Text("Riesgo de pulgón en la próxima semana. Recomendación: Preparar pesticidas.") },
            leadingContent = { Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.error) }
        )
        HorizontalDivider()
        ListItem(
            headlineContent = { Text("Condición del Suelo: Óptima") },
            supportingContent = { Text("pH 6.5, Nitrógeno Alto. Ideal para el próximo ciclo.") },
            leadingContent = { Icon(Icons.Default.Layers, null, tint = Color(0xFF00C853)) }
        )
    }
}

// ===========================================================================
// === 4. RESTO DE PANTALLAS Y COMPONENTES
// ===========================================================================

@Composable
fun CycleListScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {
    // FIX: Asumimos que viewModel.cropCycles es List<CropCycle> en la versión final
    val cycles: List<CropCycle> = viewModel.cropCycles.filterIsInstance<CropCycle>()
    Column(modifier = Modifier.fillMaxSize()) {
        Text(text = "Mis Ciclos de Cultivo", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(16.dp))
        if (cycles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Info, contentDescription = "No hay ciclos", modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Aún no tienes ciclos registrados.", color = Color.Gray)
                    Button(onClick = { navController.navigate(Screen.NewCycle.route) }, modifier = Modifier.padding(top = 16.dp)) { Text("Crear Nuevo Ciclo") }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                items(cycles) { cycle ->
                    CycleListItem(cycle) { id ->
                        navController.navigate(Screen.CycleDetail.route.replace("{cycleId}", id))
                    }
                }
            }
        }
    }
}

@Composable
fun CycleListItem(cycle: CropCycle, onClick: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable { onClick(cycle.id) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Agriculture, contentDescription = "Cultivo", tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(cycle.cropType, style = MaterialTheme.typography.titleMedium)
                Text("Presupuesto: $%.0f | Rendimiento Estimado: $%.0f".format(cycle.initialBudget, cycle.predictedYieldValue), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Detalle")
        }
    }
}

@Composable
fun YieldAnalysisScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {
    // FIX NULIDAD: Valores seguros
    val marketVol = viewModel.marketRate?.marketVolatility ?: 0f
    val weatherRisk = viewModel.geoEnvironmentData?.weatherRiskFactor ?: 0f

    val currentRisk = marketVol + weatherRisk
    val riskStatus = when {
        currentRisk > 1.5f -> "ALTO"
        currentRisk > 0.8f -> "MEDIO"
        else -> "BAJO"
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Análisis Predictivo Detallado", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("RIESGO ACTUAL: $riskStatus", style = MaterialTheme.typography.titleLarge)
                Text("Riesgo Total Agregado: ${"%.2f".format(currentRisk)}", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Tendencia Histórica de Rendimiento (Datos Reales)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth().height(200.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text("Gráfico: Proyección de Rendimiento (Esperando datos)", color = Color.Gray)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Factores de Riesgo", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedCard(onClick = { navController.navigate(Screen.MarketData.route) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            ListItem(
                headlineContent = { Text("Datos de Mercado") },
                supportingContent = { Text("Volatilidad, Precios Históricos") },
                leadingContent = { Icon(Icons.Default.TrendingUp, contentDescription = "Mercado") },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) }
            )
        }
        OutlinedCard(onClick = { navController.navigate(Screen.GeoData.route) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            ListItem(
                headlineContent = { Text("Datos Geográficos") },
                supportingContent = { Text("Clima, Suelo, Plagas") },
                leadingContent = { Icon(Icons.Default.Cloud, contentDescription = "Geo") },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) }
            )
        }
    }
}

@Composable
fun FarmSettingsScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {
    // FIX NULIDAD
    val userProfile = viewModel.userProfile
    val username = userProfile?.username ?: "N/A"
    val email = userProfile?.email ?: "N/A"
    val farmLocation = userProfile?.farmLocation ?: "No establecida"

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Configuración", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Perfil de Usuario", style = MaterialTheme.typography.titleLarge)
                Divider(modifier = Modifier.padding(vertical = 8.dp))
                ListItem(
                    headlineContent = { Text(username) },
                    supportingContent = { Text(email) },
                    leadingContent = { Icon(Icons.Default.AccountCircle, contentDescription = "Usuario") }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Datos de la Granja", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            ListItem(
                headlineContent = { Text("Ubicación Principal") },
                supportingContent = { Text(farmLocation) },
                leadingContent = { Icon(Icons.Default.Place, contentDescription = "Ubicación") },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Editar") },
                modifier = Modifier.clickable { /* Lógica para editar ubicación */ }
            )
        }
        Spacer(Modifier.height(24.dp))
        Text("Opciones de Cuenta", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedCard(onClick = { navController.navigate(Screen.Help.route) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            ListItem(
                headlineContent = { Text("Ayuda y Soporte") },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Help, contentDescription = "Ayuda") },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) }
            )
        }

        OutlinedButton(
            onClick = {
                // Lógica de Cerrar Sesión
                navController.navigate(Screen.Auth.route) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
        ) {
            Text("CERRAR SESIÓN", fontWeight = FontWeight.SemiBold)
        }
    }
}

// Pantallas Placeholder
@Composable
fun CycleDetailScreen() { Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) { Text("Detalle del Ciclo Seleccionado: Muestra costos, proyecciones y estado.", style = MaterialTheme.typography.headlineSmall, color = Color.Gray) } }
@Composable
fun SummaryScreen() { Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) { Text("REPORTE FINANCIERO: [Aquí se mostrarán ganancias, pérdidas e historial de inversión].", style = MaterialTheme.typography.headlineSmall, color = Color.Gray) } }
@Composable
fun HelpScreen() { Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) { Text("AYUDA Y SOPORTE: Preguntas Frecuentes.", style = MaterialTheme.typography.headlineSmall, color = Color.Gray) } }
@Composable
fun PhoneAuthScreen() { Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) { Text("Implementación de Autenticación OTP por Teléfono.", style = MaterialTheme.typography.headlineSmall, color = Color.Gray) } }

// Autenticación (Código que necesita el Task importado)
@Composable
fun AuthScreen(navController: NavHostController, viewModel: GeoYieldViewModel) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoginMode by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val repository = viewModel.repository
    val context = LocalContext.current
    val activity = context as? Activity

    val gso = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            // Esto asumirá que tienes R.string.default_web_client_id definido.
            .requestIdToken(context.getString(com.example.geoyield.R.string.default_web_client_id))
            .requestEmail()
            .build()
    }
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val intent = result.data
        val task = GoogleSignIn.getSignedInAccountFromIntent(intent)
        try {
            val account = task.getResult(ApiException::class.java)
            if (account != null && account.idToken != null) {
                val googleCredential = GoogleAuthProvider.getCredential(account.idToken!!, null)
                scope.launch {
                    val authResult = repository.signInWithGoogle(googleCredential)
                    // FIX: La firma de signInWithGoogle del repositorio real devuelve Task, no un objeto AuthResult simulado
                    if (!authResult.isSuccessful) {
                        errorMessage = "Error al iniciar sesión con Google: ${authResult.exception?.message}"
                    }
                }
            } else {
                errorMessage = "Error de credenciales de Google."
            }
        } catch (e: ApiException) {
            errorMessage = "Autenticación de Google fallida: Código ${e.statusCode}"
            Log.e("Auth", "Google Sign-In failed: ${e.statusCode}")
        }
    }
    val launchGoogleSignIn: () -> Unit = {
        errorMessage = null
        if (activity != null) {
            val googleSignInClient = GoogleSignIn.getClient(activity, gso)
            googleSignInLauncher.launch(googleSignInClient.signInIntent)
        } else {
            errorMessage = "Error de Activity para Google Sign-In."
        }
    }

    val callbackManager = remember { CallbackManager.Factory.create() }
    DisposableEffect(key1 = repository) {
        LoginManager.getInstance().registerCallback(
            callbackManager,
            object : FacebookCallback<LoginResult> {
                override fun onSuccess(result: LoginResult) {
                    val credential = FacebookAuthProvider.getCredential(result.accessToken.token)
                    scope.launch {
                        repository.signInWithFacebook(credential)
                    }
                }
                override fun onCancel() { errorMessage = "Inicio de sesión con Facebook cancelado." }
                override fun onError(error: FacebookException) {
                    errorMessage = "Error en Facebook: ${error.message}"
                    Log.e("Auth", "Facebook error: ${error.message}")
                }
            }
        )
        onDispose { LoginManager.getInstance().unregisterCallback(callbackManager) }
    }
    val launchFacebookSignIn: () -> Unit = {
        errorMessage = null
        if (activity != null) {
            LoginManager.getInstance().logInWithReadPermissions(activity, listOf("email", "public_profile"))
        } else {
            errorMessage = "Error de Activity para Facebook Login."
        }
    }

    val handleAuth: () -> Unit = {
        scope.launch {
            errorMessage = null
            try {
                // FIX: El repositorio real devuelve Task, que tiene .addOnCompleteListener
                val task = if (isLoginMode) repository.signInWithEmail(email, password) else repository.signUpWithEmail(email, password)
                task.addOnCompleteListener { result ->
                    if (!result.isSuccessful) {
                        errorMessage = handleAuthError(result.exception)
                    }
                }
            } catch (e: Exception) {
                errorMessage = "Error de conexión o datos. Inténtalo de nuevo."
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "GeoYield", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Text(text = if (isLoginMode) "Inicia Sesión" else "Crea una Cuenta", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 32.dp))
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo Electrónico") }, leadingIcon = { Icon(Icons.Filled.Email, null) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), singleLine = true)
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Contraseña") }, visualTransformation = PasswordVisualTransformation(), leadingIcon = { Icon(Icons.Filled.Lock, null) }, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), singleLine = true)
        if (errorMessage != null) {
            Text(errorMessage!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 16.dp))
        }
        Button(onClick = handleAuth, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(if (isLoginMode) "ENTRAR" else "REGISTRAR")
        }
        TextButton(onClick = { isLoginMode = !isLoginMode }, modifier = Modifier.padding(top = 8.dp)) {
            Text(if (isLoginMode) "¿No tienes cuenta? Regístrate." else "¿Ya tienes cuenta? Inicia sesión.")
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 24.dp))
        Text("O usa otros métodos", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 16.dp))
        SocialLoginButton(text = "Google", icon = Icons.Filled.GppGood, containerColor = Color(0xFF4285F4), contentColor = Color.White) { launchGoogleSignIn() }
        Spacer(Modifier.height(16.dp))
        SocialLoginButton(text = "Facebook", icon = Icons.Filled.Facebook, containerColor = Color(0xFF1877F2), contentColor = Color.White) { launchFacebookSignIn() }
        Spacer(Modifier.height(16.dp))
        SocialLoginButton(text = "Celular", icon = Icons.Filled.Phone, containerColor = Color(0xFF4CAF50), contentColor = Color.White) { navController.navigate(Screen.PhoneAuth.route) }
    }
}

// Componentes Auxiliares
@Composable
fun InfoCard(title: String, value: String, icon: ImageVector, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(title, style = MaterialTheme.typography.labelMedium)
        }
    }
}
@Composable
fun QuickActionButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier) {
    OutlinedCard(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = text, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}
@Composable
fun SocialLoginButton(text: String, icon: ImageVector, containerColor: Color, contentColor: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(56.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text("Continuar con $text", fontWeight = FontWeight.SemiBold)
        }
    }
}
fun handleAuthError(exception: Exception?): String {
    return when (exception) {
        is FirebaseAuthWeakPasswordException -> "Contraseña demasiado débil. Mínimo 6 caracteres."
        is FirebaseAuthInvalidCredentialsException -> "Credenciales inválidas. Verifica correo o contraseña."
        is FirebaseAuthUserCollisionException -> "El correo ya está registrado. Usa la opción 'Iniciar Sesión'."
        else -> "Error de autenticación: ${exception?.message ?: "Desconocido"}"
    }
}
@Composable
fun BottomNavigationBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    BottomAppBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        bottomNavItems.forEach { screen ->
            val isSelected = currentRoute?.startsWith(screen.route) ?: false
            NavigationBarItem(
                icon = { Icon(screen.icon!!, contentDescription = screen.title) },
                label = { Text(screen.title) },
                selected = isSelected,
                onClick = {
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}
@Composable
fun LoadingScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}