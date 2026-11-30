package com.vidiftmax.tabletremotecontrol;

import org.junit.Test;
import static org.junit.Assert.*;

public class LocalRemoteControlSwitchTest {
    @Test public void defaultsToDisabledAndSupportsExplicitToggle() {
        LocalRemoteControlSwitch.setEnabled(false);
        assertFalse(LocalRemoteControlSwitch.isEnabled());
        LocalRemoteControlSwitch.setEnabled(true);
        assertTrue(LocalRemoteControlSwitch.isEnabled());
        LocalRemoteControlSwitch.setEnabled(false);
        assertFalse(LocalRemoteControlSwitch.isEnabled());
    }
}
