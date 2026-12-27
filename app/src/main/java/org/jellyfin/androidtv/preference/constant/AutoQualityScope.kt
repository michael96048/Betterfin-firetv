package org.jellyfin.androidtv.preference.constant

import org.jellyfin.androidtv.R
import org.jellyfin.preference.PreferenceEnum

enum class AutoQualityScope(
	override val nameRes: Int,
) : PreferenceEnum {
	REMOTE_ONLY(R.string.pref_auto_quality_scope_remote),
	EVERYWHERE(R.string.pref_auto_quality_scope_everywhere),
}
