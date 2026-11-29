package com.vidiftmax.aibridgebrowser;

/** Pure policy for the native, persistent collective browser tab. */
final class CollectiveWorkspaceTabPolicy {
    static final String ROUTE = "ai-bridge://collective-room";

    private CollectiveWorkspaceTabPolicy() { }

    static boolean isCollectiveRoute(String route) {
        return ROUTE.equals(route);
    }

    static boolean shouldRunPresencePolling(boolean tabSelected, boolean activityResumed) {
        return tabSelected && activityResumed;
    }
}
