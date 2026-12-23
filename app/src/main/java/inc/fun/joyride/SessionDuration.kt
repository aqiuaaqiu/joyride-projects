package inc.`fun`.joyride

/** The limit includes connection time, just like the original foreground-service timer. */
internal object SessionDuration {
    const val DEFAULT_MINUTES = 15
    val validMinutes = 1..1440
    val presets = listOf(10, 15, 30, 60)

    fun parse(input: String): Int? {
        val text = input.trim()
        if (text.isEmpty() || !text.all { it.isDigit() }) return null
        return text.toIntOrNull()?.takeIf { it in validMinutes }
    }

    fun checked(minutes: Int) = minutes.takeIf { it in validMinutes } ?: DEFAULT_MINUTES
    fun millis(minutes: Int) = checked(minutes) * 60_000L
}
