package dev.sanastasov.bybon.workout.domain

import kotlin.math.abs
import kotlin.math.roundToInt

@JvmInline
value class LoggedLoad(
    val hundredths: Int,
) : Comparable<LoggedLoad> {

    init {
        require(hundredths != 0) { "Zero load is stored as null" }
    }

    val magnitude: Weight
        get() = Weight.hundredths(abs(hundredths))

    val kilograms: String
        get() = if (hundredths < 0) "-${magnitude.kilograms}" else magnitude.kilograms

    override fun compareTo(other: LoggedLoad): Int = hundredths.compareTo(other.hundredths)

    fun withSign(negative: Boolean): LoggedLoad {
        val magnitude = abs(hundredths)
        return LoggedLoad(if (negative) -magnitude else magnitude)
    }

    companion object {
        fun kilograms(value: Float): LoggedLoad =
            kilogramsOrNull(value) ?: throw IllegalArgumentException("Logged load must be non-zero")

        fun kilogramsOrNull(value: Float): LoggedLoad? {
            val hundredths = (value * 100).roundToInt()
            return if (hundredths == 0) null else LoggedLoad(hundredths)
        }

        fun fromHundredths(value: Int): LoggedLoad? = if (value == 0) null else LoggedLoad(value)
    }
}

fun Weight.toLoggedLoad(): LoggedLoad = LoggedLoad(hundredths)

fun Weight.toLoggedLoad(equipment: Equipment?): LoggedLoad =
    if (equipment == Equipment.AssistedBodyWeight) LoggedLoad(-hundredths) else toLoggedLoad()

fun LoggedLoad?.withSign(negative: Boolean): LoggedLoad? = this?.withSign(negative)
