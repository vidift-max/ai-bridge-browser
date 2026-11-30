package com.vidiftmax.tabletremotecontrol.remote;

import android.app.Activity;
import android.content.Intent;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One-use capability minted only from a successful Android MediaProjection
 * consent result. It authorizes one screen-frame upload attempt.
 */
public final class OwnerApprovedScreenCapture {
    private final AtomicBoolean consumed = new AtomicBoolean(false);

    private OwnerApprovedScreenCapture() { }

    public static OwnerApprovedScreenCapture fromMediaProjectionConsent(
            int resultCode, Intent resultData) {
        if (resultCode != Activity.RESULT_OK || resultData == null) {
            throw new SecurityException("explicit Android screen-capture consent required");
        }
        return new OwnerApprovedScreenCapture();
    }

    boolean consume() {
        return consumed.compareAndSet(false, true);
    }
}
