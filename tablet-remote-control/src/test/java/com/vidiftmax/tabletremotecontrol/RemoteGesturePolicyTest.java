package com.vidiftmax.tabletremotecontrol;

import org.junit.Test;
import static org.junit.Assert.*;

public class RemoteGesturePolicyTest {
    @Test public void acceptsOnlyFiniteNormalizedCoordinates() {
        assertTrue(RemoteGesturePolicy.validNormalizedPoint(0f, 0f));
        assertTrue(RemoteGesturePolicy.validNormalizedPoint(1f, 1f));
        assertTrue(RemoteGesturePolicy.validNormalizedPoint(0.5f, 0.25f));
        assertFalse(RemoteGesturePolicy.validNormalizedPoint(-0.01f, 0.5f));
        assertFalse(RemoteGesturePolicy.validNormalizedPoint(0.5f, 1.01f));
        assertFalse(RemoteGesturePolicy.validNormalizedPoint(Float.NaN, 0.5f));
        assertFalse(RemoteGesturePolicy.validNormalizedPoint(Float.POSITIVE_INFINITY, 0.5f));
    }

    @Test public void clampsFiniteCoordinatesAndRejectsNonFiniteValues() {
        assertEquals(0f, RemoteGesturePolicy.clampNormalized(-2f), 0f);
        assertEquals(1f, RemoteGesturePolicy.clampNormalized(2f), 0f);
        assertEquals(0.4f, RemoteGesturePolicy.clampNormalized(0.4f), 0f);
        assertTrue(Float.isNaN(RemoteGesturePolicy.clampNormalized(Float.NaN)));
    }
}
