package dev.sanastasov.bybon.bodyweight.domain

import dev.sanastasov.bybon.account.domain.UserId

interface WeightSyncScheduler {
    fun request(uid: UserId, start: WeightSyncStart)

    fun cancel()
}
