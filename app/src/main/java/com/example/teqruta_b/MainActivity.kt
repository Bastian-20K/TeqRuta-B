package com.example.teqruta_b

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.repository.RoomViajeRepository
import com.example.teqruta_b.data.repository.ViajeRepository
import com.example.teqruta_b.ui.navigation.AppNavigation
import com.example.teqruta_b.ui.theme.TeqRutaBTheme
import com.example.teqruta_b.viewmodel.ViajeViewModel

class MainActivity : ComponentActivity() {
    companion object {
        // La regla instrumentada lo asigna antes de lanzar la actividad y lo limpia al terminar.
        @Volatile
        internal var repositorioPruebas: ViajeRepository? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val factory = viewModelFactory {
            initializer {
                ViajeViewModel(repositorioPruebas ?: RoomViajeRepository(AppDatabase.obtener(applicationContext)))
            }
        }

        setContent {
            TeqRutaBTheme {
                AppNavigation(viewModel(factory = factory))
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    TeqRutaBTheme {
        Greeting("Android")
    }
}
