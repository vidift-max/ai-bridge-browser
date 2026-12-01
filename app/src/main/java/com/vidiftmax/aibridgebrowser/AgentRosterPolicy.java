package com.vidiftmax.aibridgebrowser;

/**
 * Shared validation and capacity rules for the local logical-agent roster.
 *
 * This policy only defines local identities and scheduler limits. It does not
 * create provider accounts, credentials, sessions, or network connections.
 */
final class AgentRosterPolicy {
    static final int MAX_LOGICAL_AGENTS = 20;
    static final int MAX_CONCURRENT_PROVIDER_SESSIONS = 2;

    private AgentRosterPolicy() { }

    /**
     * Returns the canonical local identifier for an agent numbered 1 through 20.
     */
    static String canonicalId(int number) {
        if (number < 1 || number > MAX_LOGICAL_AGENTS) {
            throw new IllegalArgumentException("agent_number_out_of_range");
        }
        return number < 10 ? "AI-0" + number : "AI-" + number;
    }

    /**
     * Accepts only canonical IDs AI-01 through AI-20.
     */
    static boolean isValidId(String aiId) {
        if (aiId == null || aiId.length() != 5
                || !aiId.startsWith("AI-")) {
            return false;
        }
        char tens = aiId.charAt(3);
        char ones = aiId.charAt(4);
        if (tens < '0' || tens > '9' || ones < '0' || ones > '9') {
            return false;
        }
        int number = (tens - '0') * 10 + (ones - '0');
        return number >= 1 && number <= MAX_LOGICAL_AGENTS;
    }

    /**
     * Allows registration while the roster remains below its fixed capacity.
     */
    static boolean canRegister(int currentAgentCount) {
        return currentAgentCount >= 0 && currentAgentCount < MAX_LOGICAL_AGENTS;
    }
}
