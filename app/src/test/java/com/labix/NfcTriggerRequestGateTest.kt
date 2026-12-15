package com.labix

import com.labix.navirom.player.NfcTriggerRequestGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcTriggerRequestGateTest {
    @Test
    fun `accepts a matching request exactly once`() {
        val uid = "04AABBCC"
        val token = NfcTriggerRequestGate.issue(uid)

        assertTrue(NfcTriggerRequestGate.consume(token, uid))
        assertFalse(NfcTriggerRequestGate.consume(token, uid))
    }

    @Test
    fun `rejects a token paired with another tag uid`() {
        val token = NfcTriggerRequestGate.issue("04AABBCC")

        assertFalse(NfcTriggerRequestGate.consume(token, "04DDEEFF"))
        assertFalse(NfcTriggerRequestGate.consume(token, "04AABBCC"))
    }

    @Test
    fun `rejects empty and unknown tokens`() {
        assertFalse(NfcTriggerRequestGate.consume("", "04AABBCC"))
        assertFalse(NfcTriggerRequestGate.consume("not-issued", "04AABBCC"))
    }
}
