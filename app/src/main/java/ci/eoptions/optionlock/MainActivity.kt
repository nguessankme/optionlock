package ci.eoptions.optionlock

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ci.eoptions.optionlock.ui.screens.OptionLockRoot
import ci.eoptions.optionlock.ui.theme.OptionLockTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // RNF-06 : pas de capture d'écran ni de miniature dans les applications récentes.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            OptionLockTheme {
                OptionLockRoot()
            }
        }
    }
}
