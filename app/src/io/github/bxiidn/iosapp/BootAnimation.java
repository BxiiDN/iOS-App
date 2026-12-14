// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * What the panel shows while iOS is not there yet: iOS App's own mark (the launcher icon,
 * app/res/drawable/ic_launcher_foreground.xml). Four app tiles pop in one after another;
 * the last one, lit in blue, is the app about to open. While iOS keeps booting the lit tile
 * breathes.
 *
 * The picture is a function of the time alone and is drawn in its own units: it is WIDTH
 * wide, its middle at x = 0, reaching from TOP to BOTTOM; y grows downwards. (PanelView lays
 * it out by these constants.)
 */
final class BootAnimation {
    /** Seconds after which the tiles are all in; from then on the picture only idles. */
    static final float INTRO = 2.2f;
    /** The picture's width and how far it reaches above and below the origin. */
    static final float WIDTH = 232, TOP = -150, BOTTOM = 74;

    private static final int WHITE = 0xFFF5F5F7, BLUE = 0xFF2F80FF;
    private static final float TILE = 92, GAP = 24, RADIUS = 25;
    private static final float CENTER_Y = (TOP + BOTTOM) / 2;
    private static final float[] START = {0.15f, 0.45f, 0.75f, 1.05f};  // when each tile pops in
    private static final float POP = 0.55f, BREATH = 2.4f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    /** Draws the picture at `t` seconds, its origin at (cx, cy), `unit` pixels to a unit. */
    void draw(Canvas c, float cx, float cy, float unit, float t) {
        c.save();
        c.translate(cx, cy);
        c.scale(unit, unit);
        for (int i = 0; i < 4; i++) {
            float u = seg(t, START[i], START[i] + POP);
            if (u <= 0) continue;
            float x = (i % 2 == 0 ? -1 : 1) * (GAP + TILE) / 2;
            float y = CENTER_Y + (i < 2 ? -1 : 1) * (GAP + TILE) / 2;
            float scale = backOut(u);
            boolean lit = i == 3;
            if (lit && t > INTRO) scale *= 1 + 0.04f * (0.5f - 0.5f * (float) Math.cos(2 * Math.PI * (t - INTRO) / BREATH));
            float half = TILE / 2 * scale;
            rect.set(x - half, y - half, x + half, y + half);
            fill.setColor(lit ? BLUE : WHITE);
            fill.setAlpha((int) (255 * Math.min(1, u * 2)));
            c.drawRoundRect(rect, RADIUS * scale, RADIUS * scale, fill);
        }
        c.restore();
    }

    /** How far `t` is through [from, to], from 0 to 1. */
    private static float seg(float t, float from, float to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    /** Arrives fast, overshoots and settles. */
    private static float backOut(float u) {
        float v = u - 1;
        return 1 + v * v * (2.7f * v + 1.7f);
    }
}
