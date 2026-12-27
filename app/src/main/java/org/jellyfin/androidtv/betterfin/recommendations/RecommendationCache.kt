package org.jellyfin.androidtv.betterfin.recommendations

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import java.util.UUID

@Serializable
data class CachedRecommendedItem(
	val id: String,
	val name: String,
	val type: String,
	val year: Int? = null,
	val reason: String,
	val primaryImageTag: String? = null,
	val thumbImageTag: String? = null,
	val backdropImageTag: String? = null,
	val seriesPrimaryImageTag: String? = null,
)

interface RecommendationCacheStore {
	fun read(key: String): String?
	fun write(key: String, value: String)
}

class SharedPreferencesRecommendationCacheStore(
	context: Context,
) : RecommendationCacheStore {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	override fun read(key: String): String? = prefs.getString(key, null)

	override fun write(key: String, value: String) {
		prefs.edit { putString(key, value) }
	}

	companion object {
		const val PREFS_NAME = "betterfin_recommended_for_you"
	}
}

class MemoryRecommendationCacheStore : RecommendationCacheStore {
	private val values = mutableMapOf<String, String>()

	override fun read(key: String): String? = values[key]

	override fun write(key: String, value: String) {
		values[key] = value
	}
}

object RecommendationCache {
	private val json = Json {
		ignoreUnknownKeys = true
		encodeDefaults = false
	}

	fun cacheKey(serverId: String, userId: String): String =
		"${serverId.trim().lowercase()}|${userId.trim().lowercase()}"

	fun encode(items: List<CachedRecommendedItem>): String = json.encodeToString(items)

	fun decode(raw: String?): List<CachedRecommendedItem> {
		if (raw.isNullOrBlank()) return emptyList()
		return runCatching { json.decodeFromString<List<CachedRecommendedItem>>(raw) }.getOrDefault(emptyList())
	}

	fun fromRecommended(item: RecommendedItem): CachedRecommendedItem = CachedRecommendedItem(
		id = item.item.id.toString(),
		name = item.item.name.orEmpty(),
		type = item.item.type?.serialName ?: item.item.type?.name.orEmpty(),
		year = item.item.productionYear,
		reason = item.reason,
		primaryImageTag = item.item.imageTags?.get(ImageType.PRIMARY),
		thumbImageTag = item.item.imageTags?.get(ImageType.THUMB),
		backdropImageTag = item.item.backdropImageTags?.firstOrNull(),
		seriesPrimaryImageTag = item.item.seriesPrimaryImageTag,
	)

	fun toRecommended(cached: CachedRecommendedItem): RecommendedItem? {
		val id = runCatching { UUID.fromString(cached.id) }.getOrNull() ?: return null
		val imageTags = buildMap {
			cached.primaryImageTag?.takeIf { it.isNotBlank() }?.let { put(ImageType.PRIMARY, it) }
			cached.thumbImageTag?.takeIf { it.isNotBlank() }?.let { put(ImageType.THUMB, it) }
		}
		val item = BaseItemDto(
			id = id,
			name = cached.name,
			type = if (cached.type.equals("series", ignoreCase = true)) BaseItemKind.SERIES else BaseItemKind.MOVIE,
			productionYear = cached.year,
			imageTags = imageTags.ifEmpty { null },
			backdropImageTags = cached.backdropImageTag?.let { listOf(it) },
			seriesPrimaryImageTag = cached.seriesPrimaryImageTag,
		)
		return RecommendedItem(item, cached.reason)
	}
}

class RecommendationCacheRepository(
	private val store: RecommendationCacheStore,
) {
	fun load(serverId: String?, userId: String?): List<RecommendedItem> {
		if (serverId.isNullOrBlank() || userId.isNullOrBlank()) return emptyList()
		return RecommendationCache.decode(store.read(RecommendationCache.cacheKey(serverId, userId)))
			.mapNotNull(RecommendationCache::toRecommended)
	}

	fun save(serverId: String?, userId: String?, items: List<RecommendedItem>) {
		if (serverId.isNullOrBlank() || userId.isNullOrBlank() || items.isEmpty()) return
		store.write(
			RecommendationCache.cacheKey(serverId, userId),
			RecommendationCache.encode(items.map(RecommendationCache::fromRecommended)),
		)
	}
}
