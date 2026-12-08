/*
 * Compile-only declaration of a non-SDK framework class (Android 11).
 * The real class comes from the platform at run time. SPDX-License-Identifier: Apache-2.0
 */
package android.view;

public final class RemoteAnimationAdapter {
    public RemoteAnimationAdapter(IRemoteAnimationRunner runner, long duration, long statusBarTransitionDelay) {
        throw new RuntimeException("Stub!");
    }
}
