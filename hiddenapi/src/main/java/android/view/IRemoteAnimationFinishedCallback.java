/*
 * Compile-only declaration of a non-SDK framework interface (Android 11).
 * The real class comes from the platform at run time. SPDX-License-Identifier: Apache-2.0
 */
package android.view;

import android.os.IInterface;
import android.os.RemoteException;

public interface IRemoteAnimationFinishedCallback extends IInterface {
    void onAnimationFinished() throws RemoteException;
}
