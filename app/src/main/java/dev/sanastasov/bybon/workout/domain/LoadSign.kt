package dev.sanastasov.bybon.workout.domain

enum class LoadSign {
    Added,
    Assistance,
    ;

    fun toggled(): LoadSign = when (this) {
        Added -> Assistance
        Assistance -> Added
    }
}

fun Equipment?.defaultLoadSign(): LoadSign = when (this) {
    Equipment.AssistedBodyWeight -> LoadSign.Assistance
    else -> LoadSign.Added
}

val Equipment?.usesBodyWeightLoad: Boolean
    get() = this == Equipment.AssistedBodyWeight || this == Equipment.Bodyweight
