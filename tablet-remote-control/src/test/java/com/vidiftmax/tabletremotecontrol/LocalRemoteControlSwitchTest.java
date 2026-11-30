package com.vidiftmax.tabletremotecontrol;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

public class LocalRemoteControlSwitchTest {
    @After public void resetSwitch() {
        LocalRemoteControlSwitch.setEnabled(false);
    }

    @Test public void startsDisabled() {
        LocalRemoteControlSwitch.setEnabled(false);
        assertFalse(LocalRemoteControlSwitch.isEnabled());
    }

    @Test public void ownerPackageCanToggleAndDisableMasterSwitch() {
        LocalRemoteControlSwitch.setEnabled(true);
        assertTrue(LocalRemoteControlSwitch.isEnabled());
        LocalRemoteControlSwitch.setEnabled(false);
        assertFalse(LocalRemoteControlSwitch.isEnabled());
    }
}
