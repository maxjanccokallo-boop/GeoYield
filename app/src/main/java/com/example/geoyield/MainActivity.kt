package com.example.geoyield

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.example.geoyield.data.GeoYieldRepository
import com.example.geoyield.ui.theme.GeoYieldTheme
import com.example.geoyield.viewmodel.GeoYieldViewModel
import com.example.geoyield.viewmodel.GeoYieldViewModelFactory
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.FirebaseApp

// Importación necesaria para Facebook SDK
import com.facebook.CallbackManager

class MainActivity : ComponentActivity() {

    // 1. VARIABLE GLOBAL PARA FACEBOOK SDK: Creamos el CallbackManager aquí.
    private lateinit var callbackManager: CallbackManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inicializar el CallbackManager de Facebook
        callbackManager = CallbackManager.Factory.create()

        // Inicialización de Firebase (Necesaria antes de acceder a Firebase.*)
        FirebaseApp.initializeApp(this)

        setContent {
            GeoYieldTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    GeoYieldHost()
                }
            }
        }
    }

    // 2. SOBRESCRIBIR onActivityResult: VITAL para que el SDK de Facebook reciba el resultado del login.
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        // Primero, permite que el SDK de Facebook procese el resultado
        callbackManager.onActivityResult(requestCode, resultCode, data)

        // Luego, llama a la implementación base
        super.onActivityResult(requestCode, resultCode, data)
    }

}

@Composable
fun GeoYieldHost() {
    // 1. Obtener instancias de Firebase
    val auth = Firebase.auth
    val db = Firebase.firestore

    // 2. Determinar el ID de usuario
    // Nota: current user puede ser null si no ha iniciado sesión, de ahí el "anonymous_user_id"
    val userId = auth.currentUser?.uid ?: "anonymous_user_id"

    // 3. Crear el Repositorio y la Factory del ViewModel
    val repository = remember(userId) { GeoYieldRepository(db, auth, userId) }
    val viewModelFactory = remember(userId) {
        GeoYieldViewModelFactory(repository, userId, auth)
    }

    // 4. Crear el ViewModel
    val viewModel: GeoYieldViewModel = viewModel(factory = viewModelFactory)

    val navController = rememberNavController()

    // Pasar el ViewModel y el NavController a la función principal de la aplicación (Screens.kt)
    GeoYieldApp(navController, viewModel)
}