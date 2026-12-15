package com.labix.navirom.player

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** One-use, process-local capability for the exported playback service's NFC command. */
object NfcTriggerRequestGate {
    private val requests = ConcurrentHashMap<String, String>()

    fun issue(uid: String): String {
        val token = UUID.randomUUID().toString()
        requests[token] = uid
        return token
    }

    fun consume(token: String?, uid: String?): Boolean {
        if (token.isNullOrBlank() || uid.isNullOrBlank()) return false
        return requests.remove(token) == uid
    }
}
