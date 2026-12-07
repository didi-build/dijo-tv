/**
 * The allowed dependency directions between module layers (ARCHITECTURE.md section 5.1).
 *
 *   app -> feature -> data | system -> core
 *
 * A module may depend on its own layer only where listed in [sameLayerAllowed].
 */
object ModuleGraph {
    enum class Layer { APP, FEATURE, DATA, SYSTEM, CORE }

    private val allowed: Map<Layer, Set<Layer>> = mapOf(
        Layer.APP to setOf(Layer.FEATURE, Layer.DATA, Layer.SYSTEM, Layer.CORE),
        Layer.FEATURE to setOf(Layer.DATA, Layer.SYSTEM, Layer.CORE),
        Layer.DATA to setOf(Layer.CORE),
        Layer.SYSTEM to setOf(Layer.CORE),
        Layer.CORE to emptySet(),
    )

    /** Same-layer edges that the architecture allows. Everything else in one layer stays independent. */
    private val sameLayerAllowed: Set<Pair<String, String>> = setOf(
        ":data:favorites" to ":data:config",
    )

    fun layerOf(path: String): Layer = when {
        path == ":app" -> Layer.APP
        path.startsWith(":feature:") -> Layer.FEATURE
        path.startsWith(":data:") -> Layer.DATA
        path.startsWith(":system:") -> Layer.SYSTEM
        path.startsWith(":core:") -> Layer.CORE
        else -> error("Module $path is not in a known layer (app, feature, data, system, core)")
    }

    /** Returns null when the edge is allowed, otherwise a human-readable reason. */
    fun violation(from: String, to: String): String? {
        val a = layerOf(from)
        val b = layerOf(to)
        if (a == b) {
            return if (from to to in sameLayerAllowed) null
            else "$from -> $to: modules in the ${a.name.lowercase()} layer must not depend on each other"
        }
        return if (b in allowed.getValue(a)) null
        else "$from -> $to: the ${a.name.lowercase()} layer must not depend on the ${b.name.lowercase()} layer"
    }
}
