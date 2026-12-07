import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ModuleGraphTest {
    @Test
    fun `allowed directions pass`() {
        assertNull(ModuleGraph.violation(":app", ":feature:home"))
        assertNull(ModuleGraph.violation(":feature:home", ":data:config"))
        assertNull(ModuleGraph.violation(":feature:settings", ":system:homecapture"))
        assertNull(ModuleGraph.violation(":data:update", ":core:network"))
        assertNull(ModuleGraph.violation(":data:favorites", ":data:config"))
    }

    @Test
    fun `upward and sideways edges fail`() {
        assertNotNull(ModuleGraph.violation(":core:model", ":data:config"))
        assertNotNull(ModuleGraph.violation(":data:config", ":feature:home"))
        assertNotNull(ModuleGraph.violation(":feature:home", ":feature:settings"))
        assertNotNull(ModuleGraph.violation(":data:config", ":data:update"))
        assertNotNull(ModuleGraph.violation(":system:tv", ":data:config"))
        assertNotNull(ModuleGraph.violation(":core:network", ":core:model"))
    }
}
