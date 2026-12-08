/*
 * Compile-only declaration of a non-SDK framework class (Android 11).
 * The real class comes from the platform at run time. SPDX-License-Identifier: Apache-2.0
 */
package android.view;

public final class RemoteAnimationDefinition {
    public RemoteAnimationDefinition() {
        throw new RuntimeException("Stub!");
    }

    public void addRemoteAnimation(int transition, RemoteAnimationAdapter adapter) {
        throw new RuntimeException("Stub!");
    }

    public void addRemoteAnimation(int transition, int activityTypeFilter, RemoteAnimationAdapter adapter) {
        throw new RuntimeException("Stub!");
    }
}
