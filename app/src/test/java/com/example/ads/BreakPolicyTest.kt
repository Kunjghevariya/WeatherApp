package com.example.ads

import org.junit.Assert.*
import org.junit.Test

class BreakPolicyTest {
    @Test fun fourChangesAndCooldownAreBothRequired() {
        val policy = BreakPolicy()
        repeat(3) { policy.changed() }
        assertFalse(policy.due(1_000))
        policy.changed()
        assertTrue(policy.due(1_000))
        policy.shown(1_000)
        assertFalse(policy.due(121_000))
        repeat(4) { policy.changed() }
        assertFalse(policy.due(120_999))
        assertTrue(policy.due(121_000))
    }

    @Test fun skippedOpportunityDoesNotConsumeCounter() {
        val policy = BreakPolicy()
        repeat(20) { policy.changed() }
        assertTrue(policy.due(0))
        assertTrue(policy.due(2_000))
    }

    @Test fun onlyDemoInventoryIsConfigured() {
        assertEquals(7, Format.entries.map { it.id }.distinct().size)
        assertTrue(Format.entries.all { it.id.startsWith("ca-app-pub-3940256099942544/") })
    }
}
