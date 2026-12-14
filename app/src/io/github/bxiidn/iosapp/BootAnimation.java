// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * What the panel shows while iOS is not there yet: iOS App's logo (assets/ios-app-logo.png,
 * the launcher icon). A glass tile in blue fades in, and its nine app tiles pop in from the
 * middle outwards; the middle one, lit, is the app about to open. While iOS keeps booting the
 * lit tile breathes.
 *
 * The picture is a function of the time alone and is drawn in its own units: it is WIDTH
 * wide, its middle at x = 0, reaching from TOP to BOTTOM; y grows downwards. (PanelView lays
 * it out by these constants.)
 */
final class BootAnimation {
    /** Seconds after which the tiles are all in; from then on the picture only idles. */
    static final float INTRO = 2.0f;
    /** The picture's width and how far it reaches above and below the origin. */
    static final float WIDTH = 232, TOP = -150, BOTTOM = 74;

    private static final int FRAME = 0xFF4A86CF, FRAME_EDGE = 0xFFB9D6F5, TILE_COLOR = 0xFFC9DCF2, LIT = 0xFFFFFFFF;
    private static final float CENTER_Y = (TOP + BOTTOM) / 2, HALF = 108, FRAME_RADIUS = 46;
    private static final float TILE = 52, GAP = 12, RADIUS = 14;
    private static final float POP = 0.5f, BREATH = 2.4f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    BootAnimation() {
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(4);
        edge.setColor(FRAME_EDGE);
    }

    /** Draws the picture at `t` seconds, its origin at (cx, cy), `unit` pixels to a unit. */
    void draw(Canvas c, float cx, float cy, float unit, float t) {
        c.save();
        c.translate(cx, cy);
        c.scale(unit, unit);
        float in = seg(t, 0, 0.5f);
        rect.set(-HALF, CENTER_Y - HALF, HALF, CENTER_Y + HALF);
        fill.setColor(FRAME);
        fill.setAlpha((int) (255 * in));
        c.drawRoundRect(rect, FRAME_RADIUS, FRAME_RADIUS, fill);
        edge.setAlpha((int) (255 * in));
        c.drawRoundRect(rect, FRAME_RADIUS, FRAME_RADIUS, edge);
        for (int row = -1; row <= 1; row++) {
            for (int col = -1; col <= 1; col++) {
                float start = 0.35f + 0.22f * (Math.abs(row) + Math.abs(col));  // the middle first
                float u = seg(t, start, start + POP);
                if (u <= 0) continue;
                boolean lit = row == 0 && col == 0;
                float scale = backOut(u);
                if (lit && t > INTRO) scale *= 1 + 0.05f * (0.5f - 0.5f * (float) Math.cos(2 * Math.PI * (t - INTRO) / BREATH));
                float x = col * (TILE + GAP), y = CENTER_Y + row * (TILE + GAP), half = TILE / 2 * scale;
                rect.set(x - half, y - half, x + half, y + half);
                fill.setColor(lit ? LIT : TILE_COLOR);
                fill.setAlpha((int) (255 * Math.min(1, u * 2)));
                c.drawRoundRect(rect, RADIUS * scale, RADIUS * scale, fill);
            }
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
