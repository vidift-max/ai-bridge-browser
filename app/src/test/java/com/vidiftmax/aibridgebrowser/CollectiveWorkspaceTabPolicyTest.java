package com.vidiftmax.aibridgebrowser;

import static org.junit.Assert.*;
import org.junit.Test;

public class CollectiveWorkspaceTabPolicyTest {
    @Test public void recognizesOnlyTheInternalCollectiveRoute() {
        assertTrue(CollectiveWorkspaceTabPolicy.isCollectiveRoute(CollectiveWorkspaceTabPolicy.ROUTE));
        assertFalse(CollectiveWorkspaceTabPolicy.isCollectiveRoute("https://chatgpt.com/"));
        assertFalse(CollectiveWorkspaceTabPolicy.isCollectiveRoute(null));
    }

    @Test public void presencePollingRequiresSelectedTabAndResumedActivity() {
        assertTrue(CollectiveWorkspaceTabPolicy.shouldRunPresencePolling(true, true));
        assertFalse(CollectiveWorkspaceTabPolicy.shouldRunPresencePolling(false, true));
        assertFalse(CollectiveWorkspaceTabPolicy.shouldRunPresencePolling(true, false));
        assertFalse(CollectiveWorkspaceTabPolicy.shouldRunPresencePolling(false, false));
    }
}
