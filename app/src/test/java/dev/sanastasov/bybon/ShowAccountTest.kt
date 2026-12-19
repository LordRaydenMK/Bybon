package dev.sanastasov.bybon

import android.content.Intent
import org.junit.Test

class ShowAccountTest {

    @Test
    fun `adds account when it is not open`() {
        val backStack = mutableListOf<Screen>(Screen.MainScreen)

        showAccount(backStack)

        assert(backStack == listOf(Screen.MainScreen, Screen.Account))
    }

    @Test
    fun `brings an existing account screen forward`() {
        val backStack = mutableListOf<Screen>(
            Screen.MainScreen,
            Screen.Account,
            Screen.WeightEntryScreen,
        )

        showAccount(backStack)

        assert(backStack == listOf(Screen.MainScreen, Screen.Account))
    }

    @Test
    fun `a new account request opens and a repeat does not`() {
        val opened = accountOpenDecision(OpenAccountRequest.Open(1), Int.MIN_VALUE)
        val again = accountOpenDecision(OpenAccountRequest.Open(1), 1)
        val idle = accountOpenDecision(OpenAccountRequest.None, 1)

        assert(opened == AccountOpenDecision.Open(1))
        assert(again == AccountOpenDecision.None)
        assert(idle == AccountOpenDecision.None)
    }

    @Test
    fun `an account extra opens account and anything else does not`() {
        val open = Intent().putExtra(MainActivity.EXTRA_OPEN_ACCOUNT, true)
        val closed = Intent()

        assert(OpenAccountRequest.from(open, 3) == OpenAccountRequest.Open(3))
        assert(OpenAccountRequest.from(closed, 3) == OpenAccountRequest.None)
    }

    @Test
    fun `leaves the stack alone when account is already showing`() {
        val backStack = mutableListOf<Screen>(Screen.MainScreen, Screen.Account)

        showAccount(backStack)

        assert(backStack == listOf(Screen.MainScreen, Screen.Account))
    }
}
