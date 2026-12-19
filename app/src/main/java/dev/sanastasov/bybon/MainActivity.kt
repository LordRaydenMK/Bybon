package dev.sanastasov.bybon

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.sanastasov.bybon.ui.theme.BybonTheme
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId

class MainActivity : ComponentActivity() {
    private val openSession = PendingOpen(
        owner = this,
        key = "openSessionNonce",
        none = OpenSessionRequest.None,
        fromIntent = OpenSessionRequest::from,
    )
    private val openAccount = PendingOpen(
        owner = this,
        key = "openAccountNonce",
        none = OpenAccountRequest.None,
        fromIntent = OpenAccountRequest::from,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openSession.restore(intent)
        openAccount.restore(intent)
        val module = mainModule
        setContent {
            BybonTheme {
                with(module) {
                    BybonApp(openSession.request, openAccount.request)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSession.deliver(intent)
        openAccount.deliver(intent)
    }

    companion object {
        const val EXTRA_PLAN_ID = "dev.sanastasov.bybon.extra.PLAN_ID"
        const val EXTRA_OPEN_ACCOUNT = "dev.sanastasov.bybon.extra.OPEN_ACCOUNT"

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
