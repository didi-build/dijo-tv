package app.dijo.tv.system.tv

/**
 * Switching to an HDMI input. How Sony exposes its inputs to third-party apps is what
 * Spike 004 checks on the TV; the real implementation lands in M5 based on that result.
 */
interface TvInputs {
    /** Switches the TV to HDMI [port]. Returns false if this TV does not allow it. */
    fun switchTo(port: Int): Boolean
}

/** Until Spike 004 reports back: input tiles render and focus, but selecting one does nothing. */
object NotYetSupportedInputs : TvInputs {
    override fun switchTo(port: Int): Boolean = false
}
