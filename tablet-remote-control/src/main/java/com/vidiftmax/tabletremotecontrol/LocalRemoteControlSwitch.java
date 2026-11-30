package com.vidiftmax.tabletremotecontrol;

/** Process-local fail-closed master switch for remote command execution. */
public final class LocalRemoteControlSwitch {
    private static volatile boolean enabled;
    private LocalRemoteControlSwitch() { }
    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean value) { enabled = value; }
}
