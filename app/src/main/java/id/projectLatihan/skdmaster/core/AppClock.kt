package id.projectLatihan.skdmaster.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

interface AppClock {
    fun nowEpochMs(): Long
    fun today(): LocalDate = Instant.ofEpochMilli(nowEpochMs())
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
}

class SystemAppClock : AppClock {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
}
