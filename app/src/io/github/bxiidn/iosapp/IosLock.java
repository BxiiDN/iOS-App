// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

/**
 * Locks iOS on the screen: Android's own app pinning (Activity.startLockTask) holds the task,
 * so the swipe up from the bottom (Android's Home), Recents and the notification shade do not
 * leave iOS, and a back from the edges stays with iOS (MainActivity). A movable padlock button
 * locks and unlocks; Android's own way out of a pinned app (swipe up and hold, or Back and
 * Overview held together) still works as well, so iOS App can never be a trap.
 *
 * <p>An app that is not a device owner can only ask: Android shows its "Pin app?" prompt, and
 * nothing happens where the system has app pinning turned off. Neither is faked here; the
 * button shows whether Android says the task is locked.
 */
final class IosLock {
    static final String PREFS = "panel", BUTTON = "ios-lock-button";
    private static final long NO_PROMPT_MS = 1500;
    private final MainActivity activity;
    private final SharedPreferences prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, key) -> {
        if (BUTTON.equals(key)) update();
    };
    private QuickButton button;
    private boolean active, asking, shownLocked;

    IosLock(MainActivity activity) {
        this.activity = activity;
        prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean buttonShown(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(BUTTON, true);
    }

    /** Whether Android has this task pinned (by the user or by this button). */
    boolean locked() {
        ActivityManager am = activity.getSystemService(ActivityManager.class);
        return am != null && am.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
    }

    void setActive(boolean active) {
        if (this.active == active) { update(); return; }
        this.active = active;
        if (active) prefs.registerOnSharedPreferenceChangeListener(changed);
        else prefs.unregisterOnSharedPreferenceChangeListener(changed);
        update();
    }

    /** The button follows the setting and what Android says now (after its prompt, say). */
    void update() {
        boolean locked = locked();
        // Locked, the button stays even with the setting off: it is the way out.
        boolean show = active && (locked || buttonShown(activity));
        if (show && button == null) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xbc586273, 0xcc19212d});
            g.setCornerRadius(24 * activity.getResources().getDisplayMetrics().density);
            g.setStroke(Math.round(activity.getResources().getDisplayMetrics().density), 0x88ffffff);
            button = new QuickButton(activity, prefs, "ios-lock", false, .2f, R.drawable.ic_lock_open,
                    activity.getString(R.string.lock_lock), g, this::toggle, null);
            button.setAlpha(.75f);
            button.attach((ViewGroup) activity.findViewById(android.R.id.content));
            shownLocked = false;
        }
        if (button == null) return;
        button.setVisibility(show ? View.VISIBLE : View.GONE);
        if (locked != shownLocked) {
            shownLocked = locked;
            button.setIcon(locked ? R.drawable.ic_lock_closed : R.drawable.ic_lock_open,
                    activity.getString(locked ? R.string.lock_unlock : R.string.lock_lock));
        }
    }

    /** The window lost focus: Android's prompt is up, so it did answer. */
    void onFocusLost() {
        asking = false;
    }

    private void toggle() {
        if (locked()) {
            new AlertDialog.Builder(activity, R.style.Idroid_Dialog)
                    .setTitle(Device.current(activity).words(activity.getString(R.string.lock_unlock_title)))
                    .setMessage(Device.current(activity).words(activity.getString(R.string.lock_unlock_text)))
                    .setPositiveButton(R.string.lock_unlock, (d, w) -> unlock())
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            return;
        }
        try {
            activity.startLockTask();
        } catch (RuntimeException e) {  // refused outright: say so, as for no prompt
            android.util.Log.w("iOSApp", "startLockTask refused", e);
            failed();
            return;
        }
        asking = true;
        // Android's prompt takes the focus. With neither the prompt nor the lock, pinning is off.
        View v = activity.getWindow().getDecorView();
        v.postDelayed(() -> {
            update();
            if (asking && !locked() && activity.hasWindowFocus()) failed();
            asking = false;
        }, NO_PROMPT_MS);
    }

    private void unlock() {
        try {
            activity.stopLockTask();
        } catch (RuntimeException e) {
            android.util.Log.w("iOSApp", "stopLockTask refused", e);
        }
        activity.getWindow().getDecorView().postDelayed(this::update, 300);
    }

    private void failed() {
        Toast.makeText(activity, R.string.lock_unavailable, Toast.LENGTH_LONG).show();
    }
}
