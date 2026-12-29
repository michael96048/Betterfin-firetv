package org.jellyfin.androidtv.betterfin.errors

object ErrorReportSanitizer {
	private val urlRegex = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
	private val tokenRegex =
		Regex("""(?i)(api[_-]?key|access[_-]?token|x-emby-token|authorization)\s*[:=]\s*[^&\s]+""")
	private val uuidRegex =
		Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}""")
	private val ipRegex = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")

	fun sanitize(raw: String, maxLength: Int = 1800): String {
		var text = raw
		text = urlRegex.replace(text, "[redacted-url]")
		text = tokenRegex.replace(text, "$1=[redacted]")
		text = uuidRegex.replace(text, "[redacted-id]")
		text = ipRegex.replace(text, "[redacted-ip]")
		text = text.replace(Regex("""(?i)(user(name)?|password)\s*[:=]\s*\S+"""), "$1=[redacted]")
		return text.take(maxLength)
	}

	fun summary(throwable: Throwable): String {
		val stack = throwable.stackTraceToString()
		return sanitize("${throwable::class.java.simpleName}: ${throwable.message.orEmpty()}\n$stack")
	}
}
