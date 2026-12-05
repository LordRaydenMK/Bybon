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
    fun `a repeated request does not navigate again`() {
        val backStack = mutableListOf<Screen>(
            Screen.MainScreen,
            Screen.Account,
            Screen.WeightEntryScreen,
        )

        val handled = openAccountIfRequested(OpenAccountRequest.Open(1), Int.MIN_VALUE, backStack)
        backStack.add(Screen.WeightEntryScreen)
        val again = openAccountIfRequested(OpenAccountRequest.Open(1), handled, backStack)

        assert(handled == 1)
        assert(again == 1)
        assert(backStack.last() == Screen.WeightEntryScreen)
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
