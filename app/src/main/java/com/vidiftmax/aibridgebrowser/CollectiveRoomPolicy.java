package com.vidiftmax.aibridgebrowser;

/** Policy for the first two logical members of the AI Bridge collective room. */
final class CollectiveRoomPolicy {
    static final String FIRST_AI = "AI-01";
    static final String SECOND_AI = "AI-02";

    private CollectiveRoomPolicy() { }

    static String peerFor(String ownAiId) {
        if (FIRST_AI.equals(ownAiId)) return SECOND_AI;
        if (SECOND_AI.equals(ownAiId)) return FIRST_AI;
        throw new IllegalArgumentException("collective_room_requires_ai_01_or_ai_02");
    }

    static boolean isInitialPair(String first, String second) {
        return (FIRST_AI.equals(first) && SECOND_AI.equals(second))
                || (FIRST_AI.equals(second) && SECOND_AI.equals(first));
    }

    static String clientStatusLabel(String status) {
        if ("CLIENT_ONLINE".equals(status)) return "CLIENTE ATIVO";
        if ("CLIENT_OFFLINE".equals(status)) return "CLIENTE SEM HEARTBEAT";
        return "ESTADO DESCONHECIDO";
    }
}
