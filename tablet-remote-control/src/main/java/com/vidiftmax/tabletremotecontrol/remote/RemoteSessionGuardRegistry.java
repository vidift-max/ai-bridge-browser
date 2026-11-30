package com.vidiftmax.tabletremotecontrol.remote;

/** Process-local shared session guard used by the activity and foreground media service. */
public final class RemoteSessionGuardRegistry {
    private static final RemoteSessionGuard INSTANCE = new RemoteSessionGuard();
    private RemoteSessionGuardRegistry() { }
    public static RemoteSessionGuard shared() { return INSTANCE; }
}
