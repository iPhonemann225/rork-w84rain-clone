package app.rork.baau7naz5bieoycxje426

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import app.rork.baau7naz5bieoycxje426.ui.AppRoot
import app.rork.baau7naz5bieoycxje426.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val launcher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted -> if (granted) vm.requestLocation() }
            LaunchedEffect(Unit) { launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
            AppTheme {
                AppRoot(vm)
            }
        }
    }
}
