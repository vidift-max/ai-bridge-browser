package com.vidiftmax.aibridgebrowser;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shared validation and capacity limits for the local logical-agent roster.
 *
 * These limits describe local metadata and queue scheduling only. They do not
 * create provider accounts, sessions, network connections, or paid services.
 */
final class AgentRosterPolicy {
    static final int MAX_LOGICAL_AGENTS = 20;
    static final int MAX_CONCURRENT_PROVIDER_SESSIONS = 2;

    private static final Pattern CANONICAL_ID =
            Pattern.compile("AI-(?:0[1-9]|1[0-9]|20)");

    private AgentRosterPolicy() { }

    static String canonicalId(int number) {
        if (number < 1 || number > MAX_LOGICAL_AGENTS) {
            throw new IllegalArgumentException("agent_number_out_of_range");
        }
        return String.format(Locale.ROOT, "AI-%02d", number);
    }

    static boolean isValidId(String aiId) {
        return aiId != null && CANONICAL_ID.matcher(aiId).matches();
    }

    static boolean canRegister(int currentCount) {
        return currentCount >= 0 && currentCount < MAX_LOGICAL_AGENTS;
    }
}
