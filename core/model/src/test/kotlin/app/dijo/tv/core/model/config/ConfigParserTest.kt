package app.dijo.tv.core.model.config

import app.dijo.tv.core.model.FavoriteRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** The config contract: what the TV accepts, what it skips, and what makes it keep the last good config. */
class ConfigParserTest {
    @Suppress("LongParameterList")
    private fun config(
        schema: Int = 1,
        theme: String = "night",
        seed: String = """{ "app": "com.netflix.ninja" }, { "input": 3 }""",
        inputs: String = """{ "label": "PlayStation", "hdmiPort": 3 }""",
        lat: Double = 43.65,
        weatherUrl: String = "https://api.open-meteo.com/v1/forecast",
        widgets: String = "",
        extra: String = "",
    ) = """
        {
          "schemaVersion": $schema,
          "configVersion": "2026-12-07.1",
          "theme": { "background": "$theme" },
          "favorites": { "favoritesVersion": 1, "seed": [ $seed ] },
          "inputs": [ $inputs ],
          "weather": { "provider": "open-meteo", "url": "$weatherUrl", "lat": $lat, "lon": -79.38,
                       "label": "Home", "units": "celsius", "refreshMinutes": 30 },
          "widgets": [ $widgets ],
          "updates": { "manifestUrl": "https://example.com/update.json", "checkHours": 12 }
          $extra
        }
    """.trimIndent()

    private fun valid(text: String): ConfigResult.Valid = when (val r = ConfigParser.parse(text)) {
        is ConfigResult.Valid -> r
        is ConfigResult.Invalid -> fail("expected valid, got ${r.errors}") as Nothing
    }

    private fun errors(text: String): List<String> = when (val r = ConfigParser.parse(text)) {
        is ConfigResult.Invalid -> r.errors
        is ConfigResult.Valid -> fail("expected invalid, got $r") as Nothing
    }

    @Test fun `reads the seed in order, inputs carry their names`() {
        val c = valid(config()).config
        assertEquals(listOf(FavoriteRef.App("com.netflix.ninja"), FavoriteRef.Input(3, "PlayStation")), c.favorites.refs)
        assertEquals(43.65, c.weather.latitude, 0.0)
    }

    @Test fun `unknown fields are ignored, so a newer config still loads`() {
        valid(config(extra = """, "somethingNew": { "a": 1 }"""))
    }

    @Test fun `unknown theme and widget types are skipped, not fatal`() {
        val r = valid(config(theme = "aurora", widgets = """{ "type": "photo-frame" }"""))
        assertEquals(Theme.NIGHT, r.config.theme)
        assertEquals(2, r.notes.size)
    }

    @Test fun `an unsupported schema version is rejected`() {
        assertTrue(errors(config(schema = 2)).single().contains("schemaVersion 2"))
    }

    @Test fun `broken JSON is rejected, not thrown`() {
        assertTrue(errors("{ \"schemaVersion\": 1, ").single().startsWith("Not a valid config file"))
    }

    @Test fun `a seed input must be one of the configured inputs`() {
        assertTrue(errors(config(seed = """{ "input": 2 }""")).single().contains("HDMI 2 is not in inputs"))
    }

    @Test fun `a seed entry needs exactly one of app or input`() {
        assertTrue(errors(config(seed = """{ "app": "a.b", "input": 3 }""")).single().contains("both"))
        assertTrue(errors(config(seed = """{ }""")).single().contains("needs app or input"))
    }

    @Test fun `duplicates are rejected`() {
        assertTrue(errors(config(seed = """{ "app": "a.b" }, { "app": "a.b" }""")).single().contains("more than once"))
        val twoInputs = """{ "label": "A", "hdmiPort": 3 }, { "label": "B", "hdmiPort": 3 }"""
        assertTrue(errors(config(inputs = twoInputs)).single().contains("HDMI 3 more than once"))
    }

    @Test fun `every problem is reported at once`() {
        val e = errors(config(lat = 120.0, weatherUrl = "http://insecure.example", seed = """{ "app": "not a package" }"""))
        assertEquals(3, e.size)
    }

    /** The file the TV actually fetches must pass the app's own rules. */
    @Test fun `tv-config config_json is valid`() {
        val path = System.getProperty("dijo.configFile") ?: fail("dijo.configFile not set by the build") as Nothing
        val r = valid(File(path).readText())
        assertTrue("config.json should not rely on skipped values: ${r.notes}", r.notes.isEmpty())
    }
}
