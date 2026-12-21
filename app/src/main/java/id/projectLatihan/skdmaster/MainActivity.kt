package id.projectLatihan.skdmaster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import id.projectLatihan.skdmaster.ui.nav.SkdMasterNavRoot
import id.projectLatihan.skdmaster.ui.theme.SKDMasterTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SKDMasterTheme {
                SkdMasterNavRoot()
            }
        }
    }
}
