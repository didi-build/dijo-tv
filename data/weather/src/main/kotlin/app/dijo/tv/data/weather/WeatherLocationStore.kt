package app.dijo.tv.data.weather

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File

interface WeatherLocationStore {
    fun read(): StoredLocation
    fun write(location: StoredLocation)
}

/** One small JSON file next to the weather cache, replaced atomically. */
class FileWeatherLocationStore(private val dir: File) : WeatherLocationStore {
    private val file get() = File(dir, "location.json")

    override fun read(): StoredLocation {
        if (!file.exists()) return StoredLocation()
        return try {
            json.decodeFromString<Stored>(file.readText()).let { s ->
                val device = if (s.latitude != null && s.longitude != null) LatLon(s.latitude, s.longitude).rounded() else null
                StoredLocation(s.useDevice, device, s.place)
            }
        } catch (e: SerializationException) { // Unreadable: the switch starts off.
            StoredLocation()
        }
    }

    override fun write(location: StoredLocation) {
        dir.mkdirs()
        val tmp = File(dir, "location.json.tmp")
        val at = location.device?.rounded()
        tmp.writeText(json.encodeToString(Stored.serializer(), Stored(location.useDevice, at?.latitude, at?.longitude, location.place)))
        check(tmp.renameTo(file)) { "Could not replace location.json" }
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Stored(
        val useDevice: Boolean = false,
        val latitude: Double? = null,
        val longitude: Double? = null,
        val place: String? = null,
    )
}
