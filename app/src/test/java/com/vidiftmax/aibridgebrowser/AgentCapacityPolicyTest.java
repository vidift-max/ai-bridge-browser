package com.vidiftmax.aibridgebrowser;

import static org.junit.Assert.*;
import org.junit.Test;

public class AgentCapacityPolicyTest {
    @Test public void architectureSupportsUpToTwentyAgents() {
        assertTrue(AgentCapacityPolicy.isSupportedAgentCount(1));
        assertTrue(AgentCapacityPolicy.isSupportedAgentCount(20));
        assertFalse(AgentCapacityPolicy.isSupportedAgentCount(0));
        assertFalse(AgentCapacityPolicy.isSupportedAgentCount(21));
    }

    @Test public void initialRolloutIsLimitedToAi01AndAi02() {
        assertTrue(AgentCapacityPolicy.isAllowedForInitialRollout(1));
        assertTrue(AgentCapacityPolicy.isAllowedForInitialRollout(2));
        assertFalse(AgentCapacityPolicy.isAllowedForInitialRollout(3));
        assertFalse(AgentCapacityPolicy.isAllowedForInitialRollout(20));
    }
}
