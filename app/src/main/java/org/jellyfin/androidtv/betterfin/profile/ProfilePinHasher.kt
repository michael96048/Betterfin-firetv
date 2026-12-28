package org.jellyfin.androidtv.betterfin.profile

import java.security.MessageDigest

object ProfilePinHasher {
	fun hash(userId: String, pin: String): String {
		val digest = MessageDigest.getInstance("SHA-256")
		val bytes = digest.digest("$userId:$pin:betterfin-pin".toByteArray(Charsets.UTF_8))
		return bytes.joinToString("") { "%02x".format(it) }
	}

	fun matches(userId: String, pin: String, storedHash: String?): Boolean {
		if (storedHash.isNullOrBlank()) return true
		return hash(userId, pin) == storedHash
	}

	fun isValidPin(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }
}
