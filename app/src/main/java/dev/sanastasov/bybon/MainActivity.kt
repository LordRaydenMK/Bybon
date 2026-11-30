package dev.sanastasov.bybon

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import dev.sanastasov.bybon.ui.theme.BybonTheme
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId

class MainActivity : ComponentActivity() {
    private var openSessionNonce = 0
    private var openAccountNonce = 0
    private var openSessionRequest by mutableStateOf<OpenSessionRequest>(OpenSessionRequest.None)
    private var openAccountRequest by mutableStateOf<OpenAccountRequest>(OpenAccountRequest.None)
    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openAccountNonce = savedInstanceState?.getInt(STATE_ACCOUNT_NONCE) ?: 0
        openSessionRequest = OpenSessionRequest.from(intent, openSessionNonce)
        openAccountRequest = OpenAccountRequest.from(intent, openAccountNonce)
        requestNotificationPermission()
        val module = mainModule
        setContent {
            BybonTheme {
                with(module) {
                    BybonApp(openSessionRequest, openAccountRequest)
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_ACCOUNT_NONCE, openAccountNonce)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSessionNonce++
        openAccountNonce++
        openSessionRequest = OpenSessionRequest.from(intent, openSessionNonce)
        openAccountRequest = OpenAccountRequest.from(intent, openAccountNonce)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    companion object {
        const val EXTRA_PLAN_ID = "dev.sanastasov.bybon.extra.PLAN_ID"
        const val EXTRA_OPEN_ACCOUNT = "dev.sanastasov.bybon.extra.OPEN_ACCOUNT"
        private const val STATE_ACCOUNT_NONCE = "dev.sanastasov.bybon.state.ACCOUNT_NONCE"

        fun create(context: Context, planId: WorkoutPlanId): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = launchFlags()
                putExtra(EXTRA_PLAN_ID, planId.id)
            }

        fun createAccount(context: Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = launchFlags()
                putExtra(EXTRA_OPEN_ACCOUNT, true)
            }

        private fun launchFlags(): Int = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
}
