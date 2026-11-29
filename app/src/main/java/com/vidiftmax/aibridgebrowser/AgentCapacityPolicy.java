package com.vidiftmax.aibridgebrowser;

/**
 * Product capacity policy. The architecture can represent up to 20 agents,
 * while the initial operational rollout is intentionally restricted to AI-01
 * and AI-02. This policy does not activate or provision any agent.
 */
final class AgentCapacityPolicy {
    static final int ARCHITECTURAL_MAX_AGENTS = 20;
    static final int INITIAL_ACTIVE_AGENTS = 2;

    private AgentCapacityPolicy() { }

    static boolean isSupportedAgentCount(int count) {
        return count >= 1 && count <= ARCHITECTURAL_MAX_AGENTS;
    }

    static boolean isAllowedForInitialRollout(int count) {
        return count >= 1 && count <= INITIAL_ACTIVE_AGENTS;
    }
}
