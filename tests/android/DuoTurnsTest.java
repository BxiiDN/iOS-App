// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

public final class DuoTurnsTest {
    public static void main(String[] args) {
        // Unfolded and folded screens: shorter side in pixels, pixels an inch (the panel's own,
        // as Android reports xdpi), the device's own density.
        if (!DuoTurns.unfoldedScreen(1672, 381.9f, 440)) throw new AssertionError("Xiaomi 18 Fold, unfolded");
        if (DuoTurns.unfoldedScreen(1168, 385.3f, 440)) throw new AssertionError("Xiaomi 18 Fold, folded");
        if (!DuoTurns.unfoldedScreen(2224, 418f, 480)) throw new AssertionError("MIX Fold 4, unfolded");
        if (DuoTurns.unfoldedScreen(1080, 418f, 480)) throw new AssertionError("MIX Fold 4, folded");
        if (!DuoTurns.unfoldedScreen(2076, 373f, 420)) throw new AssertionError("Pixel 10 Pro Fold, unfolded");
        if (DuoTurns.unfoldedScreen(1080, 422f, 420)) throw new AssertionError("Pixel 10 Pro Fold, folded");
        // Without pixels an inch, the device's own density. The density Android's display size
        // sets is no input: at a logical 480 dpi the Xiaomi 18 Fold's unfolded screen would be
        // 557 points, under the 567.5 between the panels, and taken for the folded one.
        if (!DuoTurns.unfoldedScreen(1672, 0f, 440)) throw new AssertionError("Xiaomi 18 Fold, unfolded, no dpi");
        if (DuoTurns.unfoldedScreen(1168, 0f, 440)) throw new AssertionError("Xiaomi 18 Fold, folded, no dpi");
        if (DuoTurns.unfoldedScreen(1672, 0f, 0)) throw new AssertionError("nothing known");

        // The unfolded screen's sides its own way up and the folded screen's longer side, in
        // inches (pixels over pixels an inch).
        int xiaomi18 = DuoTurns.bookTurns(1672 / 440f, 2364 / 440f, 1712 / 440f);  // Xiaomi 18 Fold
        int mixFold4 = DuoTurns.bookTurns(2224 / 418f, 2488 / 418f, 2520 / 418f);  // Xiaomi MIX Fold 4
        int pixel10 = DuoTurns.bookTurns(2076 / 390f, 2152 / 390f, 2364 / 390f);   // Pixel 10 Pro Fold
        // The 2023 Pixel Fold: its unfolded screen's own way up is landscape (PanelView counts
        // that as a quarter turn), and it is held so.
        int pixelFold = DuoTurns.bookTurns(2208 / 380f, 1840 / 380f, 2092 / 408f);
        // iOS App: a 16:10 tablet with one screen (the Xiaomi Pad 6: 1800 x 2880 at 309 pixels an
        // inch) shows the inner panel, its picture the way the screen lies, as an iPad's does.
        if (!DuoTurns.unfoldedScreen(1800, 309f, 360)) throw new AssertionError("Xiaomi Pad 6");
        if (!DuoTurns.unfoldedScreen(1800, 0f, 360)) throw new AssertionError("Xiaomi Pad 6, no dpi");
        if (!DuoTurns.tabletScreen(false, 0f, 1800 / 309f, 2880 / 309f)) throw new AssertionError("Xiaomi Pad 6, tablet");
        if (DuoTurns.tabletScreen(true, 0f, 1672 / 440f, 2364 / 440f)) throw new AssertionError("Xiaomi 18 Fold, tablet");
        if (DuoTurns.tabletScreen(false, 1712 / 440f, 1672 / 440f, 2364 / 440f))
            throw new AssertionError("a foldable without the sensor, folded before");
        if (DuoTurns.tabletScreen(false, 0f, 2224 / 418f, 2488 / 418f)) throw new AssertionError("MIX Fold 4, tablet");
        for (int turns = 0; turns < 4; ++turns) {
            boolean side = (turns & 1) != 0;
            int q = DuoTurns.tabletTurns(turns), told = (q + 1) & 3;
            if (((q & 1) != 0) != side) throw new AssertionError("Xiaomi Pad 6, the picture's shape, turn " + turns);
            if (told != (side ? 0 : 1)) throw new AssertionError("Xiaomi Pad 6, told " + told + ", turn " + turns);
            // The screen is `told` quarter turns from iOS's device frame, that from the sensors' axes.
            if (((DuoTurns.tabletSensorRotation(turns, q) + told) & 3) != turns)
                throw new AssertionError("Xiaomi Pad 6, sensors, turn " + turns);
        }
        // To the edges on its side: within PanelView's DUO_FILL_SLACK (0.15) both ways up.
        float wide = 2853f / 2007f, tall = 1f / wide;
        if (Math.abs(2880f / 1800f - wide) / wide > 0.15f || Math.abs(1800f / 2880f - tall) / tall > 0.15f)
            throw new AssertionError("Xiaomi Pad 6, fill");
        // At 2x (DuoPicture): the same points, and each picture its own panel's still.
        int[] outer = {1398, 2034}, inner = {2007, 2853};
        for (int[] p : new int[][] {outer, inner})
            for (int side : p)
                if (side % 3 != 0 || DuoTurns.half(side) / 2 != side / 3) throw new AssertionError("2x of " + side);
        if (!DuoTurns.ofPanel(inner, 2007, 2853) || !DuoTurns.ofPanel(inner, 1338, 1902)
                || DuoTurns.ofPanel(inner, 1398, 2034) || DuoTurns.ofPanel(inner, 932, 1356)
                || !DuoTurns.ofPanel(outer, 932, 1356)) throw new AssertionError("whose picture");
        if (xiaomi18 != 3) throw new AssertionError("Xiaomi 18 Fold: " + xiaomi18);
        if (mixFold4 != 0) throw new AssertionError("MIX Fold 4: " + mixFold4);
        if (pixel10 != 0) throw new AssertionError("Pixel 10 Pro Fold: " + pixel10);
        if (pixelFold != 1) throw new AssertionError("Pixel Fold: " + pixelFold);

        // The folded screen not seen yet: the unfolded one's shape says the same.
        if (DuoTurns.bookTurns(1672, 2364, 0) != xiaomi18) throw new AssertionError("Xiaomi 18, unseen");
        if (DuoTurns.bookTurns(2224, 2488, 0) != mixFold4) throw new AssertionError("MIX Fold 4, unseen");
        if (DuoTurns.bookTurns(2076, 2152, 0) != pixel10) throw new AssertionError("Pixel 10 Pro, unseen");
        if (DuoTurns.bookTurns(2208, 1840, 0) != pixelFold) throw new AssertionError("Pixel Fold, unseen");

        for (int q = 0; q < 4; q++) {
            // The outer panel on the folded screen: the screen's own turns.
            if (DuoTurns.pictureTurns(q, false, 0) != q) throw new AssertionError("folded " + q);
            // The Xiaomi 18 Fold's, unfolded: the screen's own, as before.
            if (DuoTurns.pictureTurns(q, true, xiaomi18) != q) throw new AssertionError("Xiaomi 18 " + q);
        }
        // Held like a book, iOS is told an upright device: the picture's turns and one more for
        // the inner panel (PanelLink, DuoDisplay.deviceTurns).
        for (int book : new int[]{xiaomi18, mixFold4, pixel10, pixelFold})
            if (((DuoTurns.pictureTurns(book, true, book) + 1) & 3) != 0)
                throw new AssertionError("book " + book);
        // The MIX Fold 4 held like a book, its own way up: the picture a quarter turn.
        if (DuoTurns.pictureTurns(0, true, mixFold4) != 3) throw new AssertionError("MIX Fold 4 book");
        // Turned a quarter from that (rotation 1): the device on its side, the picture upright.
        if (DuoTurns.pictureTurns(1, true, mixFold4) != 0) throw new AssertionError("MIX Fold 4 turned");
    }
}
