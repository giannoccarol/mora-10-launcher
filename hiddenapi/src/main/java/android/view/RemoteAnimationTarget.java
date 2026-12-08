/*
 * Compile-only declaration of a non-SDK framework class (Android 11).
 * Its fields are read by reflection, so none is declared here.
 * The real class comes from the platform at run time. SPDX-License-Identifier: Apache-2.0
 */
package android.view;

public final class RemoteAnimationTarget {
    private RemoteAnimationTarget() {
        throw new RuntimeException("Stub!");
    }
}
