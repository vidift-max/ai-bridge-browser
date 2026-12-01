package com.vidiftmax.tabletremotecontrol;

/**
 * Process-local fail-closed master switch for remote command execution.
 *
 * Reads are public for the remote package; writes are deliberately package-
 * private so only owner-facing components in this app package can change it.
 */
public final class LocalRemoteControlSwitch {
    private static volatile boolean enabled;

    private LocalRemoteControlSwitch() { }

    public static boolean isEnabled() {
        return enabled;
    }

    /** Owner UI only: callers must be in the app package. */
    static void setEnabled(boolean value) {
        enabled = value;
    }

    /** Safety-only public transition: any component may disable, never enable, remote control. */
    public static void disableForSafety() {
        enabled = false;
    }
}
