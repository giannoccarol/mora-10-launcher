/*
 * Compile-only declaration of a non-SDK framework interface (Android 11).
 * The real class comes from the platform at run time. SPDX-License-Identifier: Apache-2.0
 */
package android.view;

import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

public interface IRemoteAnimationRunner extends IInterface {
    void onAnimationStart(RemoteAnimationTarget[] apps, RemoteAnimationTarget[] wallpapers,
            IRemoteAnimationFinishedCallback finishedCallback) throws RemoteException;

    void onAnimationCancelled() throws RemoteException;

    abstract class Stub extends Binder implements IRemoteAnimationRunner {
        public Stub() {
            throw new RuntimeException("Stub!");
        }

        @Override
        public IBinder asBinder() {
            throw new RuntimeException("Stub!");
        }
    }
}
