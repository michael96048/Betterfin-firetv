package org.jellyfin.androidtv.betterfin.profile

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ProfilePictureStore(context: Context) {
	private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
	private val _revision = MutableStateFlow(0)
	val revision: StateFlow<Int> = _revision.asStateFlow()

	fun choice(userId: String): String? = prefs.getString(key(userId), null)

	fun setChoice(userId: String, assetPath: String?) {
		prefs.edit {
			if (assetPath.isNullOrBlank()) remove(key(userId))
			else putString(key(userId), assetPath)
		}
		_revision.value = _revision.value + 1
	}

	companion object {
		const val PREFS_NAME = "betterfin_profile_pictures"
		private fun key(userId: String) = "picture_$userId"
	}
}

object ProfilePictureCatalog {
	data class Group(val title: String, val assets: List<String>)

	fun groups(assetNames: (String) -> List<String>): List<Group> = listOf(
		Group("People", assetNames("avatars/people").sorted()),
		Group("Animals", assetNames("avatars/animals").sorted()),
		Group("Planets", assetNames("avatars/planets").sorted()),
	)

	fun load(assets: android.content.res.AssetManager): List<Group> = groups { folder ->
		assets.list(folder).orEmpty().map { "$folder/$it" }
	}
}
