package dev.sanastasov.bybon.time

import java.time.Instant

fun interface InstantProvider {
    fun now(): Instant

    companion object {
        val system: InstantProvider = InstantProvider(Instant::now)
    }
}
