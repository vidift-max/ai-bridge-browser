package com.vidiftmax.aibridgebrowser;

import static org.junit.Assert.*;
import org.junit.Test;

public class AgentRosterPolicyTest {
    @Test public void canonicalIdsCoverExactlyTwentyAgents() {
        assertEquals("AI-01", AgentRosterPolicy.canonicalId(1));
        assertEquals("AI-09", AgentRosterPolicy.canonicalId(9));
        assertEquals("AI-10", AgentRosterPolicy.canonicalId(10));
        assertEquals("AI-20", AgentRosterPolicy.canonicalId(20));
    }

    @Test public void canonicalIdRejectsNumbersOutsideSupportedRange() {
        for (int number : new int[] {-1, 0, 21, 100}) {
            try {
                AgentRosterPolicy.canonicalId(number);
                fail("out_of_range_agent_number_must_fail");
            } catch (IllegalArgumentException expected) {
                assertEquals("agent_number_out_of_range", expected.getMessage());
            }
        }
    }

    @Test public void idValidationAcceptsOnlyCanonicalSupportedIds() {
        assertTrue(AgentRosterPolicy.isValidId("AI-01"));
        assertTrue(AgentRosterPolicy.isValidId("AI-20"));
        assertFalse(AgentRosterPolicy.isValidId(null));
        assertFalse(AgentRosterPolicy.isValidId("AI-00"));
        assertFalse(AgentRosterPolicy.isValidId("AI-21"));
        assertFalse(AgentRosterPolicy.isValidId("AI-1"));
        assertFalse(AgentRosterPolicy.isValidId("ai-01"));
        assertFalse(AgentRosterPolicy.isValidId("AI-001"));
    }

    @Test public void rosterCapacityIsLimitedToTwenty() {
        assertTrue(AgentRosterPolicy.canRegister(0));
        assertTrue(AgentRosterPolicy.canRegister(19));
        assertFalse(AgentRosterPolicy.canRegister(20));
        assertFalse(AgentRosterPolicy.canRegister(21));
        assertFalse(AgentRosterPolicy.canRegister(-1));
    }

    @Test public void concurrentProviderSessionLimitIsTwo() {
        assertEquals(2, AgentRosterPolicy.MAX_CONCURRENT_PROVIDER_SESSIONS);
    }
}
