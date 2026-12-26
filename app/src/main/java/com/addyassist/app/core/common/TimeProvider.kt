package com.addyassist.app.core.common

import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

interface TimeProvider {
    fun nowMillis(): Long
    fun localDateTime(): LocalDateTime
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun localDateTime(): LocalDateTime = LocalDateTime.now()
}

object GreetingHelper {
    fun timeOfDayGreeting(hourOfDay: Int): String = when (hourOfDay) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Working late"
    }
}
