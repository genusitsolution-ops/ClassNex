package `in`.classnex.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * App-wide "data changed" signal.
 *
 * Every successful write to the API (POST / PUT / PATCH / DELETE) bumps [version]. Screens remember the
 * version their data was loaded at; when they are shown again (or while they are on screen) and the
 * version has moved on, they reload quietly in the background. This keeps dashboard counts, lists,
 * details and reports in step without restarting the app, and without each screen knowing which other
 * screens show the same data.
 */
object DataSync {
    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version

    /** Path of each successful write (relative to the API base, e.g. "students/12/parents/4"). */
    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val changes: SharedFlow<String> = _changes

    /** Calls that write but do not change academy data (sign-in, read receipts, OCR, share links …). */
    private val ignored = listOf("auth/login", "auth/logout", "auth/forgot", "auth/refresh", "public/", "devices", "notifications/read", "ocr/parse", "/share")

    /** Called by the HTTP client for every response. */
    fun onResponse(method: String, path: String, success: Boolean) {
        if (!success || method == "GET" || method == "HEAD") return
        if (ignored.any { path.contains(it) }) return
        changed(path)
    }

    /** Marks data as changed (also usable for local changes that do not go through the API). */
    fun changed(path: String = "local") {
        _version.update { it + 1 }
        _changes.tryEmit(path)
    }

    /** Writes that change what the signed-in account itself shows (academy name, plan, features, settings). */
    fun affectsAccount(path: String): Boolean = accountPaths.any { path.startsWith(it) }
    private val accountPaths = listOf("academy", "notification-settings", "payment-gateway", "subscription", "profile", "auth/change-password", "settings", "branches")
}

/**
 * Remembers when a screen's data was loaded. Data is stale when something was saved since then,
 * or when it is older than [maxAgeMs] (covers changes made on another device or in the web panel).
 */
class Freshness(private val maxAgeMs: Long = 30_000) {
    private var version = -1L
    private var at = 0L
    /** Call when a load starts. */
    fun mark() { version = DataSync.version.value; at = System.nanoTime() / 1_000_000 }
    val loaded get() = version >= 0
    fun isStale(current: Long): Boolean = loaded && (current > version || System.nanoTime() / 1_000_000 - at > maxAgeMs)
}
