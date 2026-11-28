package com.vidiftmax.aibridgebrowser;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shared policy for logical agent identities and provider-session capacity.
 *
 * <p>Logical roster capacity is not a claim that provider accounts or sessions
 * are connected. The current product rollout remains limited to AI-01 and AI-02.</p>
 */
final class AgentRosterPolicy {
    static final int MAX_LOGICAL_AGENTS = 20;
    static final int MAX_CONCURRENT_PROVIDER_SESSIONS = 2;

    private static final Pattern AI_ID =
            Pattern.compile("AI-(0[1-9]|1[0-9]|20)");

    private AgentRosterPolicy() { }

    static boolean isValidId(String aiId) {
        return aiId != null && AI_ID.matcher(aiId).matches();
    }

    static boolean canRegister(int currentCount) {
        return currentCount >= 0 && currentCount < MAX_LOGICAL_AGENTS;
    }

    static String canonicalId(int number) {
        if (number < 1 || number > MAX_LOGICAL_AGENTS) {
            throw new IllegalArgumentException("invalid_agent_number");
        }
        return String.format(Locale.ROOT, "AI-%02d", number);
    }
}
