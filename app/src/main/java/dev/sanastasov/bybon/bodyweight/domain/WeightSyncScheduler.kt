package dev.sanastasov.bybon.bodyweight.domain

interface WeightSyncScheduler {
    fun request(start: WeightSyncStart)

    fun cancel()
}
