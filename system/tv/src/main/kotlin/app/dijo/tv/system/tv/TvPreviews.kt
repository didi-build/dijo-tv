package app.dijo.tv.system.tv

import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.media.tv.TvContract
import android.net.Uri
import androidx.core.content.ContextCompat

/**
 * What apps share with the TV's home screen through Android's TV provider: preview rows (the
 * pictures and clips Google TV shows for an app) and Continue watching items. A probe for now, read
 * only by Developer mode, to learn which of Kojo's favorites could show a real preview on Home.
 *
 * Reading other apps' rows needs [READ_TV_LISTINGS], a permission the TV asks Kojo about. With it,
 * the provider returns every row an app has left searchable (the default); without it, none.
 */
interface TvPreviews {
    /** Whether Kojo has allowed dijo-tv to read TV listings. */
    fun allowed(): Boolean

    /** What each of [packages] shares. Slow (queries and file opens): call off the main thread. */
    fun probe(packages: Collection<String>): PreviewProbe
}

/** The Android permission that lets a launcher read other apps' searchable preview rows. */
const val READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS"

sealed interface PreviewProbe {
    /** Kojo has not allowed reading TV listings (or said no). */
    data object NotAllowed : PreviewProbe

    /** Allowed, but the TV refused or failed the query; [reason] is the exception's short name. */
    data class Failed(val reason: String) : PreviewProbe

    /** One entry per package asked about, in the order asked, including apps that share nothing. */
    data class Read(val apps: Map<String, Shared>) : PreviewProbe
}

/** What one app shares. [picture] says whether dijo-tv could load the first picture it offers. */
data class Shared(
    val previews: Int,
    val watchNext: Int,
    val withPicture: Int,
    val withVideo: Int,
    val picture: PictureAccess,
) {
    val isEmpty: Boolean get() = previews == 0 && watchNext == 0
}

enum class PictureAccess {
    /** No row offers a picture. */
    NONE,

    /** An https address: would be downloaded like any web image. */
    WEB,

    /** A file inside the app or the TV that dijo-tv was able to open. */
    OPENS,

    /** A file inside the app that dijo-tv is not allowed to open. */
    BLOCKED,
}

/** One row from the provider, reduced to what the probe counts. */
data class PreviewRow(val packageName: String, val picture: String?, val video: String?, val watchNext: Boolean)

/**
 * Counts [rows] for each of [packages]. [canOpen] tries a non-web picture address (only the first
 * picture of each app is tried, so a slow or broken app costs one attempt).
 */
fun countShared(rows: List<PreviewRow>, packages: Collection<String>, canOpen: (String) -> Boolean): Map<String, Shared> {
    val byPackage = rows.groupBy { it.packageName }
    return packages.associateWith { pkg ->
        val mine = byPackage[pkg].orEmpty()
        val firstPicture = mine.firstNotNullOfOrNull { it.picture?.takeIf(String::isNotBlank) }
        Shared(
            previews = mine.count { !it.watchNext },
            watchNext = mine.count { it.watchNext },
            withPicture = mine.count { !it.picture.isNullOrBlank() },
            withVideo = mine.count { !it.video.isNullOrBlank() },
            picture = when {
                firstPicture == null -> PictureAccess.NONE
                firstPicture.startsWith("https://") || firstPicture.startsWith("http://") -> PictureAccess.WEB
                canOpen(firstPicture) -> PictureAccess.OPENS
                else -> PictureAccess.BLOCKED
            },
        )
    }
}

class ContentResolverTvPreviews(private val context: Context) : TvPreviews {
    private val resolver: ContentResolver get() = context.contentResolver

    override fun allowed(): Boolean =
        ContextCompat.checkSelfPermission(context, READ_TV_LISTINGS) == PackageManager.PERMISSION_GRANTED

    override fun probe(packages: Collection<String>): PreviewProbe {
        if (!allowed()) return PreviewProbe.NotAllowed
        return try {
            val rows = read(TvContract.PreviewPrograms.CONTENT_URI, watchNext = false) +
                read(TvContract.WatchNextPrograms.CONTENT_URI, watchNext = true)
            PreviewProbe.Read(countShared(rows, packages, ::canOpen))
        } catch (e: SecurityException) {
            PreviewProbe.Failed(e.javaClass.simpleName)
        } catch (e: IllegalArgumentException) {
            PreviewProbe.Failed(e.javaClass.simpleName)
        }
    }

    // The provider refuses any selection from an app without full access, so every visible row is
    // read and filtered here. Columns: the app, its poster (or thumbnail) and its preview clip.
    private fun read(uri: Uri, watchNext: Boolean): List<PreviewRow> {
        val columns = arrayOf(
            TvContract.BaseTvColumns.COLUMN_PACKAGE_NAME,
            TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI,
            TvContract.PreviewPrograms.COLUMN_THUMBNAIL_URI,
            TvContract.PreviewPrograms.COLUMN_PREVIEW_VIDEO_URI,
        )
        val rows = mutableListOf<PreviewRow>()
        resolver.query(uri, columns, null, null, null)?.use { c ->
            while (c.moveToNext() && rows.size < MAX_ROWS) {
                val pkg = c.getString(0) ?: continue
                rows += PreviewRow(pkg, picture = c.getString(1) ?: c.getString(2), video = c.getString(3), watchNext = watchNext)
            }
        }
        return rows
    }

    private fun canOpen(address: String): Boolean = try {
        resolver.openInputStream(Uri.parse(address))?.use { it.read() >= 0 } ?: false
    } catch (e: SecurityException) {
        false
    } catch (e: java.io.IOException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    }

    private companion object {
        /** Enough for any real TV; guards against an app that floods the provider. */
        const val MAX_ROWS = 2000
    }
}
