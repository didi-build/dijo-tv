/**
 * App version from a release tag. `versionCode` must always increase, so it is derived
 * from the semantic version: 1.2.3 -> 1_002_003. Each part is limited to 0..999.
 */
data class AppVersion(val major: Int, val minor: Int, val patch: Int) {
    val name: String get() = "$major.$minor.$patch"
    val code: Int get() = major * 1_000_000 + minor * 1_000 + patch

    companion object {
        private val pattern = Regex("""^v?(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

        fun parse(text: String): AppVersion {
            val m = pattern.matchEntire(text.trim())
                ?: throw IllegalArgumentException("Version '$text' is not X.Y.Z with parts 0..999")
            val (a, b, c) = m.destructured
            return AppVersion(a.toInt(), b.toInt(), c.toInt())
        }
    }
}
