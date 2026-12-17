// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * The launcher's "open this app" shows the app, not iOS starting: a cover with the app's icon
 * and name lies over the panel while iOS boots (or is already up) and IosApps asks it to open
 * the app; it lifts once iOS says the app opened, after its launch animation. iOS still starts
 * as a whole underneath (an iOS app runs inside iOS), the cover only hides its boot and Home
 * Screen. Where the app could not be opened, the cover lifts and shows iOS with IosApps' toast;
 * a tap on the cover lifts it at any time.
 */
final class OpenCover {
    static final String PREFS = "panel", COVER = "open-cover";
    /** After iOS says the app opened: its launch animation, then the app. */
    private static final long AFTER_OPEN_MS = 900;
    /** The longest the cover stays, a first boot included (IosApps waits 15 minutes). */
    private static final long LONGEST_MS = 15 * 60 * 1000L;
    private static View shown;

    private OpenCover() {}

    /** On by default; Settings can let the boot and Home Screen show instead. */
    static boolean wanted(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(COVER, true);
    }

    static void show(Activity a, IosApps.App app) {
        ViewGroup content = a.findViewById(android.R.id.content);
        if (content == null) return;
        hide();
        float d = a.getResources().getDisplayMetrics().density;
        FrameLayout cover = new FrameLayout(a);
        cover.setBackgroundColor(Color.BLACK);
        cover.setClickable(true);  // the panel underneath gets no touches while it is covered
        cover.setOnClickListener(v -> hide());
        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView icon = new ImageView(a);
        Bitmap b = app != null ? IosApps.icon(a, app) : null;
        if (b != null) icon.setImageBitmap(b);
        else icon.setImageResource(R.drawable.ic_launcher_monochrome);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(24 * d);
        shape.setColor(0xff1c1c1e);
        icon.setBackground(shape);
        icon.setClipToOutline(true);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int size = Math.round(96 * d);
        column.addView(icon, new LinearLayout.LayoutParams(size, size));

        TextView name = new TextView(a);
        name.setText(app != null ? app.label() : a.getString(R.string.launcher_open_app));
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        name.setGravity(Gravity.CENTER_HORIZONTAL);
        name.setPadding(0, Math.round(16 * d), 0, Math.round(20 * d));
        column.addView(name);

        ProgressBar spinner = new ProgressBar(a);
        spinner.setIndeterminate(true);
        int s = Math.round(28 * d);
        column.addView(spinner, new LinearLayout.LayoutParams(s, s));

        TextView hint = new TextView(a);
        hint.setText(R.string.launcher_opening);
        hint.setTextColor(0x99ffffff);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        hint.setPadding(0, Math.round(14 * d), 0, 0);
        column.addView(hint);

        cover.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        content.addView(cover, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        shown = cover;
        Handler main = new Handler(Looper.getMainLooper());
        View mine = cover;
        IosApps.onOpened = ok -> main.postDelayed(() -> { if (shown == mine) hide(); }, ok ? AFTER_OPEN_MS : 0);
        main.postDelayed(() -> { if (shown == mine) hide(); }, LONGEST_MS);
    }

    /** Lifts the cover, if one is up. */
    static void hide() {
        View v = shown;
        shown = null;
        IosApps.onOpened = null;
        if (v == null) return;
        v.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            ViewGroup parent = (ViewGroup) v.getParent();
            if (parent != null) parent.removeView(v);
        }).start();
    }
}
