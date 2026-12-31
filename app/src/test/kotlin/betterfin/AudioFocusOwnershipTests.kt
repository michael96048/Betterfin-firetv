package org.jellyfin.androidtv.betterfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.io.File

class AudioFocusOwnershipTests : FunSpec({
	fun read(vararg paths: String) = paths
		.flatMap { path -> listOf(File(path), File("app/$path"), File("../$path")) }
		.first { it.isFile }
		.readText()

	test("legacy overlay leaves audio focus to ExoPlayer") {
		val fragment = read("src/main/java/org/jellyfin/androidtv/ui/playback/CustomPlaybackOverlayFragment.java")
		fragment.contains("requestAudioFocus") shouldBe false
		fragment.contains("abandonAudioFocus") shouldBe false
		fragment.contains("OnAudioFocusChangeListener") shouldBe false
		fragment.contains("AUDIOFOCUS_LOSS") shouldBe false
	}

	test("legacy VideoManager is the audio-focus owner") {
		val videoManager = read("src/main/java/org/jellyfin/androidtv/ui/playback/VideoManager.java")
		videoManager.shouldContain("setUsage(C.USAGE_MEDIA)")
		videoManager.shouldContain("setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)")
		videoManager.shouldContain(".build(), true)")
	}

	test("rewrite player also has a single ExoPlayer focus owner") {
		val backend = read("playback/media3/exoplayer/src/main/kotlin/ExoPlayerBackend.kt")
		backend.shouldContain("exoPlayer.setAudioAttributes(audioAttributes, true)")
		read("src/main/java/org/jellyfin/androidtv/ui/player/video/VideoPlayerFragment.kt")
			.contains("requestAudioFocus") shouldBe false
	}

	test("ExoPlayer audio attributes request permanent media focus") {
		val videoManager = read("src/main/java/org/jellyfin/androidtv/ui/playback/VideoManager.java")
		videoManager.shouldContain("setAudioAttributes")
		videoManager.contains("setWillPauseWhenDucked(true)") shouldBe false
		val backend = read("playback/media3/exoplayer/src/main/kotlin/ExoPlayerBackend.kt")
		backend.shouldContain("setUsage(C.USAGE_MEDIA)")
		backend.contains("setWillPauseWhenDucked(true)") shouldBe false
	}

	test("audio-focus pause syncs play state and clears keep-screen-on") {
		val videoManager = read("src/main/java/org/jellyfin/androidtv/ui/playback/VideoManager.java")
		videoManager.shouldContain("onPlayWhenReadyChanged")
		val controller = read("src/main/java/org/jellyfin/androidtv/ui/playback/PlaybackController.java")
		controller.shouldContain("onPlayWhenReadyChanged")
		controller.shouldContain("PlaybackWakeState.setVideoPlaying(false)")
	}

	test("stereo AAC stays copyable when the server remuxes or transcodes") {
		val profile = read("src/main/java/org/jellyfin/androidtv/util/profile/deviceProfile.kt")
		profile.shouldContain("Codec.Audio.AAC")
		read("src/main/java/org/jellyfin/androidtv/ui/playback/PlaybackManager.kt")
			.shouldContain("allowAudioStreamCopy = true")
	}

	test("HDMI disconnect and becoming noisy still pause playback") {
		val activity = read("src/main/java/org/jellyfin/androidtv/ui/browsing/MainActivity.kt")
		activity.shouldContain("ACTION_AUDIO_BECOMING_NOISY")
		activity.shouldContain("ACTION_HDMI_AUDIO_PLUG")
		activity.shouldContain("pauseActivePlayback()")
	}
})
