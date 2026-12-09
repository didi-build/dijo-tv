package app.dijo.tv.feature.home

import org.junit.rules.ExternalResource
import java.util.TimeZone

/** Reads local times in UTC during a test, so time-of-day screenshots match on every machine. */
class UtcTimeZone : ExternalResource() {
    private lateinit var saved: TimeZone

    override fun before() {
        saved = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    override fun after() = TimeZone.setDefault(saved)
}
