import java.time.Instant
import java.time.OffsetDateTime

plugins {
	alias(libs.plugins.aboutlibraries)
	alias(libs.plugins.android.application)
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.kotlin.serialization)
}

fun reproducibleBuildTimeUtc(): String {
	val sourceDateEpoch = providers.environmentVariable("SOURCE_DATE_EPOCH").orNull?.toLongOrNull()
	val instant = if (sourceDateEpoch != null) {
		Instant.ofEpochSecond(sourceDateEpoch)
	} else {
		val commitTime = providers.exec {
			commandLine("git", "log", "-1", "--format=%cI")
		}.standardOutput.asText.get().trim()
		OffsetDateTime.parse(commitTime).toInstant()
	}
	return instant.toString()
}

android {
	namespace = "org.jellyfin.androidtv"

	compileSdk {
		fromVersionCatalog(libs.versions.android.compileSdk)
	}

	defaultConfig {
		minSdk = libs.versions.android.minSdk.get().toInt()
		targetSdk = libs.versions.android.targetSdk.get().toInt()

		// Release version
		applicationId = "org.betterfin.androidtv"
		versionName = project.getVersionName()
		versionCode = 10052
		buildConfigField("String", "BUILD_TIME_UTC", "\"${reproducibleBuildTimeUtc()}\"")
	}

	buildFeatures {
		buildConfig = true
		viewBinding = true
		compose = true
		resValues = true
	}

	compileOptions {
		isCoreLibraryDesugaringEnabled = true
	}

	signingConfigs {
		val keystoreFile = getProperty("keystore.file")
		val keystorePassword = getProperty("keystore.password")
		val signingKeyAlias = getProperty("signing.key.alias")
		val signingKeyPassword = getProperty("signing.key.password")

		if (keystoreFile != null && keystorePassword != null && signingKeyAlias != null && signingKeyPassword != null) {
			create("release") {
				storeFile = file(keystoreFile)
				storePassword = keystorePassword
				keyAlias = signingKeyAlias
				keyPassword = signingKeyPassword
			}
		}
	}

	dependenciesInfo {
		includeInBundle = false
		includeInApk = false
	}

	buildTypes {
		release {
			isMinifyEnabled = true
			isShrinkResources = true
			proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

			// Set package names used in various XML files
			resValue("string", "app_id", namespace!!)
			resValue("string", "app_search_suggest_authority", "${namespace}.content")
			resValue("string", "app_search_suggest_intent_data", "content://${namespace}.content/intent")

			// Set flavored application name
			resValue("string", "app_name", "@string/app_name_release")

			buildConfigField("boolean", "DEVELOPMENT", "false")

			signingConfig = signingConfigs.findByName("release")
		}

		debug {
			// Use different application id to run release and debug at the same time
			applicationIdSuffix = ".debug"

			// Set package names used in various XML files
			resValue("string", "app_id", namespace + applicationIdSuffix)
			resValue("string", "app_search_suggest_authority", "${namespace + applicationIdSuffix}.content")
			resValue("string", "app_search_suggest_intent_data", "content://${namespace + applicationIdSuffix}.content/intent")

			// Set flavored application name
			resValue("string", "app_name", "@string/app_name_debug")

			buildConfigField("boolean", "DEVELOPMENT", (defaultConfig.versionCode!! < 100).toString())
		}
	}

	flavorDimensions += "store"
	productFlavors {
		create("amazon") {
			dimension = "store"
			buildConfigField("String", "BETTERFIN_PLATFORM", "\"firetv\"")
			buildConfigField("boolean", "TRIAL_GATE", "true")
			buildConfigField("boolean", "IN_APP_SCREENSAVER", "true")
			buildConfigField("String", "DEFAULT_MAX_BITRATE", "\"100\"")
			buildConfigField("boolean", "SHIELD_TUNING", "false")
		}
		create("google") {
			dimension = "store"
			buildConfigField("String", "BETTERFIN_PLATFORM", "\"androidtv\"")
			buildConfigField("boolean", "TRIAL_GATE", "false")
			buildConfigField("boolean", "IN_APP_SCREENSAVER", "false")
			buildConfigField("String", "DEFAULT_MAX_BITRATE", "\"120\"")
			buildConfigField("boolean", "SHIELD_TUNING", "true")
		}
	}

	lint {
		lintConfig = file("$rootDir/android-lint.xml")
		abortOnError = false
		checkDependencies = true
	}

	testOptions.unitTests.all {
		it.useJUnitPlatform()
	}
	testOptions.unitTests.isIncludeAndroidResources = true
}

base.archivesName.set("betterfin-${project.getVersionName()}-${android.defaultConfig.versionCode}")

androidComponents {
	onVariants { variant ->
		val storeName = if (variant.flavorName == "google") "androidtv" else "firetv"
		val versionName = project.getVersionName()
		val versionCode = android.defaultConfig.versionCode
		val unsigned = variant.buildType == "release" && android.signingConfigs.findByName("release") == null
		val suffix = if (unsigned) "-unsigned" else ""
		variant.outputs.forEach { output ->
			output.outputFileName.set(
				"betterfin-$versionName-$storeName-$versionCode-${variant.buildType}$suffix.apk"
			)
		}
	}
}

tasks.register("versionTxt") {
	val path = layout.buildDirectory.asFile.get().resolve("version.txt")

	doLast {
		val versionString = "v${android.defaultConfig.versionName}=${android.defaultConfig.versionCode}"
		logger.info("Writing [$versionString] to $path")
		path.writeText("$versionString\n")
	}
}

dependencies {
	// Jellyfin
	implementation(projects.design)
	implementation(projects.playback.core)
	implementation(projects.playback.jellyfin)
	implementation(projects.playback.media3.exoplayer)
	implementation(projects.playback.media3.session)
	implementation(projects.preference)
	implementation(libs.jellyfin.sdk) {
		// Change version if desired
		val sdkVersion = findProperty("sdk.version")?.toString()
		when (sdkVersion) {
			"local" -> version { strictly("latest-SNAPSHOT") }
			"snapshot" -> version { strictly("master-SNAPSHOT") }
			"unstable-snapshot" -> version { strictly("openapi-unstable-SNAPSHOT") }
		}
	}

	// Kotlin
	implementation(libs.kotlinx.coroutines)
	implementation(libs.kotlinx.serialization.json)

	// Android(x)
	implementation(libs.androidx.core)
	implementation(libs.androidx.activity)
	implementation(libs.androidx.activity.compose)
	implementation(libs.androidx.fragment)
	implementation(libs.androidx.fragment.compose)
	implementation(libs.androidx.leanback.core)
	implementation(libs.androidx.leanback.preference)
	implementation(libs.androidx.navigation3.ui)
	implementation(libs.androidx.preference)
	implementation(libs.androidx.appcompat)
	implementation(libs.androidx.tvprovider)
	implementation(libs.androidx.constraintlayout)
	implementation(libs.androidx.recyclerview)
	implementation(libs.androidx.work.runtime)
	implementation(libs.bundles.androidx.lifecycle)
	implementation(libs.androidx.window)
	implementation(libs.androidx.cardview)
	implementation(libs.androidx.startup)
	implementation(libs.bundles.androidx.compose)
	implementation(libs.accompanist.permissions)

	// Dependency Injection
	implementation(libs.bundles.koin)

	// Media players
	implementation(libs.androidx.media3.exoplayer)
	implementation(libs.androidx.media3.datasource.okhttp)
	implementation(libs.androidx.media3.exoplayer.hls)
	implementation(libs.androidx.media3.ui)
	implementation(libs.jellyfin.androidx.media3.ffmpeg.decoder)
	implementation(libs.libass.media3)

	// Markdown
	implementation(libs.bundles.markwon)

	// Image utility
	implementation(libs.bundles.coil)

	// Crash Reporting
	implementation(libs.bundles.acra)

	// Licenses
	implementation(libs.aboutlibraries)
	"amazonImplementation"("com.amazon.device:amazon-appstore-sdk:3.0.8")
	implementation("com.google.zxing:core:3.5.3")

	// Logging
	implementation(libs.timber)
	implementation(libs.slf4j.timber)

	// Compatibility (desugaring)
	coreLibraryDesugaring(libs.android.desugar)

	// Testing
	testImplementation(libs.kotest.runner.junit5)
	testImplementation(libs.kotest.assertions)
	testImplementation(libs.mockk)
	testImplementation("org.robolectric:robolectric:4.14.1")
	testImplementation("junit:junit:4.13.2")
	testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.13.4")
}
