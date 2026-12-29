/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */

import android.os.Build;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;
import java.lang.reflect.Method;

/**
 * A finger for tools/perf.sh, run on the phone by the shell. "input swipe" cannot stop on its way
 * and "input motionevent" starts a program for every step, so slowly that a swipe turns into a
 * long press. The steps are separated by commas: "down x y", "move x y millis", "wait millis", "up".
 */
public final class Finger {
    private static Object manager;
    private static Method inject;
    private static long down;
    private static float x;
    private static float y;

    private Finger() {}

    private static void send(int action) throws Exception {
        float pressure = action == MotionEvent.ACTION_UP ? 0f : 1f;
        MotionEvent e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, pressure, 1f, 0, 1f, 1f, 0, 0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        inject.invoke(manager, e, 0);
        e.recycle();
    }

    public static void main(String[] args) throws Exception {
        // The class that hands events on has another name from Android 14.
        Class<?> c = Class.forName("android.hardware.input.InputManager"
                + (Build.VERSION.SDK_INT >= 34 ? "Global" : ""));
        manager = c.getMethod("getInstance").invoke(null);
        inject = c.getMethod("injectInputEvent", InputEvent.class, int.class);
        for (String step : String.join(" ", args).split(",")) {
            String[] w = step.trim().split("\\s+");
            switch (w[0]) {
                case "down":
                    x = Float.parseFloat(w[1]);
                    y = Float.parseFloat(w[2]);
                    down = SystemClock.uptimeMillis();
                    send(MotionEvent.ACTION_DOWN);
                    break;
                case "move": {
                    float x0 = x;
                    float y0 = y;
                    long from = SystemClock.uptimeMillis();
                    float k = 0f;
                    while (k < 1f) {
                        SystemClock.sleep(8);
                        k = Math.min(1f, (SystemClock.uptimeMillis() - from) / Float.parseFloat(w[3]));
                        x = x0 + (Float.parseFloat(w[1]) - x0) * k;
                        y = y0 + (Float.parseFloat(w[2]) - y0) * k;
                        send(MotionEvent.ACTION_MOVE);
                    }
                    break;
                }
                case "wait":
                    SystemClock.sleep(Long.parseLong(w[1]));
                    break;
                case "up":
                    send(MotionEvent.ACTION_UP);
                    break;
                default:
                    throw new IllegalArgumentException(step);
            }
        }
    }
}
