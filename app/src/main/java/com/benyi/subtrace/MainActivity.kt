package com.benyi.subtrace

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.core.content.ContextCompat
import com.benyi.subtrace.data.Store
import com.benyi.subtrace.notify.Reminders
import com.benyi.subtrace.ui.SubscriptionApp
import com.benyi.subtrace.ui.SubscriptionTheme

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // 每次打开都重新排一遍到期提醒，保证续订/改期后不漏
        Reminders.scheduleAll(this, Store.load(this))

        setContent {
            SubscriptionTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SubscriptionApp()
                }
            }
        }
    }
}
