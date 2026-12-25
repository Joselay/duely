package app.duely

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import app.duely.ui.DuelyTheme
import app.duely.ui.SubscriptionsScreen

class MainActivity : ComponentActivity() {
    private val viewModel: SubscriptionsViewModel by viewModels()
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        syncReminders(this)
        val allowed = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (savedInstanceState == null && !allowed) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            DuelyTheme {
                SubscriptionsScreen(viewModel = viewModel, onExit = { moveTaskToBack(true) })
            }
        }
    }
}
