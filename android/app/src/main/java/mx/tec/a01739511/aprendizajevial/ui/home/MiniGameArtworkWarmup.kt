package mx.tec.a01739511.aprendizajevial.ui.home

import android.content.res.AssetManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import mx.tec.a01739511.aprendizajevial.R
import mx.tec.a01739511.aprendizajevial.core.async.TaskKey
import mx.tec.a01739511.aprendizajevial.core.cache.CacheKey
import mx.tec.a01739511.aprendizajevial.core.cache.ResourceCache
import mx.tec.a01739511.aprendizajevial.core.navigation.AppDestination
import mx.tec.a01739511.aprendizajevial.core.warmup.ScreenWarmupSpec

/**
 * Android-only bridge for decoding the heavy minigame artwork off the UI path.
 * The catalog remains platform-neutral; this class owns only the Android
 * resource mapping and the immutable bitmap values consumed by Compose.
 */
interface MiniGameArtworkProvider {
    fun imageFor(artworkKey: String): ImageBitmap?

    fun supportsArtwork(artworkKey: String): Boolean = false
}

internal class MiniGameArtworkWarmupRepository(
    private val resources: Resources,
    private val cache: ResourceCache<Bitmap>,
    private val assets: AssetManager? = null,
    private val artworkAssetPaths: Map<String, String> = emptyMap()
) : MiniGameArtworkProvider {
    private fun readBitmap(artworkKey: String): Bitmap? =
        cache.get(MiniGameArtworkCacheKey.forArtwork(artworkKey))

    override fun imageFor(artworkKey: String): ImageBitmap? =
        readBitmap(artworkKey)?.asImageBitmap()

    override fun supportsArtwork(artworkKey: String): Boolean =
        artworkKey in artworkAssetPaths || artworkKey in ArtworkResourceIds

    fun warmupSpec(): ScreenWarmupSpec = ScreenWarmupSpec.prepared(
        key = TaskKey(MiniGameArtworkCacheKey.WARMUP.value),
        destination = AppDestination.MINIGAMES,
        prepare = {
            val artworkKeys = (ArtworkResourceIds.keys + artworkAssetPaths.keys).distinct()
            PreparedMiniGameArtwork(
                artworkByKey = artworkKeys.mapNotNull { artworkKey ->
                    val assetBitmap = artworkAssetPaths[artworkKey]?.let(::decodeAsset)
                    val resourceBitmap = ArtworkResourceIds[artworkKey]?.let { resourceId ->
                        BitmapFactory.decodeResource(resources, resourceId)
                    }
                    (assetBitmap ?: resourceBitmap)?.let { bitmap ->
                        artworkKey to bitmap
                    }
                }.toMap()
            )
        },
        publish = { prepared ->
            prepared.artworkByKey.forEach { (artworkKey, bitmap) ->
                cache.put(MiniGameArtworkCacheKey.forArtwork(artworkKey), bitmap)
            }
        }
    )

    private fun decodeAsset(path: String): Bitmap? = runCatching {
        assets?.open(path)?.use { stream -> BitmapFactory.decodeStream(stream) }
    }.getOrNull()

    private companion object {
        val ArtworkResourceIds = linkedMapOf(
            "minigame_memorama" to R.drawable.minigame_memorama,
            // Temporary cover until Carrera de Reacciones receives its own artwork.
            "minigame_carrera_reacciones" to R.drawable.minigame_frena_tiempo
        )
    }
}

internal object MiniGameArtworkCacheKey {
    val WARMUP: CacheKey = CacheKey.of(
        namespace = "minigames",
        resourceId = "artwork",
        variant = "catalog"
    )

    fun forArtwork(artworkKey: String): CacheKey = CacheKey.of(
        namespace = "minigames",
        resourceId = "artwork",
        variant = artworkKey
    )
}

private data class PreparedMiniGameArtwork(
    val artworkByKey: Map<String, Bitmap>
)
