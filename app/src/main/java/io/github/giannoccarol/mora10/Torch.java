/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;

/** The phone's light. It needs no permission: it is the camera's flash, switched by the system. */
public final class Torch {
    private Torch() {}

    private static boolean on;

    public static boolean isOn() {
        return on;
    }

    /** Turns the light on if it is off and off if it is on; false when the phone has none, or the camera is in use. */
    public static boolean toggle(Context c) {
        try {
            CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
            for (String id : cm.getCameraIdList()) {
                Boolean flash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash) {
                    on = !on;
                    cm.setTorchMode(id, on);
                    return true;
                }
            }
        } catch (CameraAccessException | RuntimeException ignored) {
            // No light on this phone, or the camera is in use.
        }
        on = false;
        return false;
    }
}
