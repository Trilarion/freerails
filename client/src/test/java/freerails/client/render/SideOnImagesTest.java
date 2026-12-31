/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.render;

import freerails.client.render.SideOnImages.Pixels;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Tests the shrinking of the side-on pictures. */
public class SideOnImagesTest {

    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;

    /** Every pixel counts, also thin lines between the sampled places. */
    @Test
    public void testShrinkingAveragesAllPixels() {
        int[] argb = new int[16];
        Arrays.fill(argb, WHITE);
        argb[5] = BLACK;
        Pixels small = new Pixels(4, 4, argb).shrunkTo(2);
        assertEquals(2, small.width());
        assertEquals(2, small.height());
        assertPixels(small, 0xffbfbfbf, WHITE, WHITE, WHITE);
    }

    /** Pixels that belong to two new ones count in part for each. */
    @Test
    public void testShrinkingByAFraction() {
        Pixels small = new Pixels(1, 3, new int[] {BLACK, WHITE, BLACK}).shrunkTo(2);
        assertEquals(1, small.width());
        assertPixels(small, 0xff555555, 0xff555555);
    }

    /** Transparent pixels make the result more transparent, but not darker. */
    @Test
    public void testTransparentPixelsDoNotDarken() {
        assertPixels(new Pixels(2, 2, new int[] {0xffff0000, 0, 0xffff0000, 0}).shrunkTo(1), 0x80ff0000);
        assertPixels(new Pixels(2, 2, new int[4]).shrunkTo(1), 0);
    }

    /** The proportions stay the same, and a picture is never enlarged. */
    @Test
    public void testSizes() {
        Pixels picture = new Pixels(200, 100, new int[20000]);
        assertEquals(24, picture.shrunkTo(12).width());
        assertSame(picture, picture.shrunkTo(100));
        assertSame(picture, picture.shrunkTo(150));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> picture.shrunkTo(0));
    }

    private static void assertPixels(Pixels actual, int... expected) {
        assertEquals(Arrays.toString(expected), Arrays.toString(actual.argb()));
    }
}
