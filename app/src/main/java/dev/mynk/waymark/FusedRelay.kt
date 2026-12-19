package dev.mynk.waymark

import android.location.Location

internal interface FusedSignal {
    fun mode(enabled: Boolean, complete: (Boolean) -> Unit)
    fun send(location: Location, complete: (Boolean) -> Unit)
}

// All calls and completions run on the main looper. Mock mode is shared by all
// FLP clients, so a new session must wait for any old disable to finish.
internal class FusedRelay(private val status: (String) -> Unit, private val cleanupError: () -> Unit) {
    private var requested: FusedSignal? = null
    private var enabled: FusedSignal? = null
    private var latest: Location? = null
    private var busy = false
    private var retried = false

    fun start(signal: FusedSignal?) {
        latest = null
        requested = signal
        status(if (signal == null) "Google Play services unavailable" else "Connecting to Google location…")
        pump()
    }

    fun publish(fix: Location) {
        if (requested == null) return
        latest = Location(fix).apply { provider = "fused" }
        pump()
    }

    fun stop() {
        requested = null
        latest = null
        status("")
        pump()
    }

    private fun pump() {
        if (busy) return
        val active = enabled
        val next = requested
        val fix = latest
        when {
            active != null && active !== next -> {
                runTask({ active.mode(false, it) }) { success ->
                    if (!success && !retried) retried = true
                    else {
                        retried = false
                        enabled = null
                        if (!success) cleanupError()
                    }
                }
            }
            next == null -> return
            active == null -> runTask({ next.mode(true, it) }) { success ->
                if (success) enabled = next
                else if (next === requested) fail()
            }
            fix != null -> {
                latest = null
                runTask({ active.send(fix, it) }) { success ->
                    if (active === requested) {
                        if (success) status("Google location live") else fail()
                    }
                }
            }
        }
    }

    private fun fail() {
        requested = null
        latest = null
        status("Google location failed · Android providers only")
    }

    private fun runTask(start: ((Boolean) -> Unit) -> Unit, finish: (Boolean) -> Unit) {
        busy = true
        val complete: (Boolean) -> Unit = { success ->
            busy = false
            finish(success)
            pump()
        }
        try { start(complete) } catch (_: RuntimeException) { complete(false) }
    }
}
