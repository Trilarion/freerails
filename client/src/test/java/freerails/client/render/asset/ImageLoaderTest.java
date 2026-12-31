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

package freerails.client.render.asset;

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.awt.Image;
import java.awt.Graphics;
import java.awt.image.ImageObserver;
import java.awt.image.ImageProducer;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests image manager impl behavior.
 */
public class ImageLoaderTest {

    /**
     * Tests normalized cache and replacement invalidation behavior.
     * @throws Exception if the test normalized cache and replacement invalidation operation fails.
     */
    @Test
    public void testNormalizedCacheAndReplacementInvalidation() throws Exception {
        ImageLoader manager = new ImageLoader("");
        Image first = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
        Image replacement = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);

        manager.setImage("a picture.png", first);
        assertSame(first, manager.getImage("a picture.png"));
        assertSame(first, manager.getScaledImage("a picture.png", 4));

        manager.setImage("a_picture.png", replacement);

        assertSame(replacement, manager.getImage("a picture.png"));
        assertSame(replacement, manager.getScaledImage("a picture.png", 2));
    }

    /**
     * Tests rejects parent directory and invalid scale behavior.
     */
    @Test
    public void testRejectsParentDirectoryAndInvalidScale() {
        ImageLoader manager = new ImageLoader("");

        assertFalse(ImageLoader.isValid("../image.png"));
        assertFalse(ImageLoader.isValid("folder/../image.png"));
        assertFalse(ImageLoader.isValid(""));
        assertFalse(ImageLoader.isValid(null));
        assertFalse(ImageLoader.isValid("/image.png"));
        assertFalse(ImageLoader.isValid("\\image.png"));
        assertFalse(ImageLoader.isValid("image\u0000.png"));
        assertTrue(ImageLoader.isValid("folder/image.png"));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> manager.getScaledImage("image.png", 0));
    }

    /**
     * Tests loads and caches image and scaled variants behavior.
     * @throws Exception if the test loads and caches image and scaled variants operation fails.
     */
    @Test
    public void testLoadsAndCachesImageAndScaledVariants() throws Exception {
        ImageLoader manager = new ImageLoader("/freerails/client/graphics/");

        Image image = manager.getImage("cursor/infomode.png");

        assertTrue(image.getWidth(null) > 0);
        assertTrue(image.getHeight(null) > 0);
        assertSame(image, manager.getImage("cursor/infomode.png"));
        assertSame(image, manager.getScaledImage("cursor/infomode.png", image.getHeight(null)));

        int scaledHeight = image.getHeight(null) * 2;
        Image scaled = manager.getScaledImage("cursor/infomode.png", scaledHeight);
        assertEquals(scaledHeight, scaled.getHeight(null));
        assertEquals(image.getWidth(null) * 2, scaled.getWidth(null));
        assertSame(scaled, manager.getScaledImage("cursor/infomode.png", scaledHeight));
    }

    /** An image that gets much smaller keeps traces of all its lines, also of thin ones. */
    @Test
    public void testShrinkingSkipsNoPixels() throws Exception {
        for (int line = 0; line < 8; line++) {
            BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    image.setRGB(x, y, x == line ? 0xff000000 : 0xffffffff);
                }
            }
            ImageLoader manager = new ImageLoader("");
            manager.setImage("line.png", image);

            BufferedImage copy = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics g = copy.getGraphics();
            g.drawImage(manager.getScaledImage("line.png", 1), 0, 0, null);
            g.dispose();

            // one of eight columns is black
            assertEquals(255 * 7 / 8.0, copy.getRGB(0, 0) & 0xff, 3, "line " + line);
        }
    }

    /**
     * Tests rejects missing images and invalid image arguments behavior.
     */
    @Test
    public void testRejectsMissingImagesAndInvalidImageArguments() {
        ImageLoader manager = new ImageLoader("/freerails/client/graphics/");

        TestUtils.assertThrows(java.io.IOException.class, () -> manager.getImage("missing.png"));
        assertInvalidImagePath(manager, "../cursor/infomode.png");
        TestUtils.assertThrows(NullPointerException.class, () -> manager.getImage(null));
        assertInvalidBlankImageDimensions(manager, 0, 1);
        assertInvalidBlankImageDimensions(manager, 1, 0);
        TestUtils.assertThrows(NullPointerException.class, () -> manager.setImage("cursor/infomode.png", null));
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> manager.setImage("cursor/infomode.png", new ZeroSizedImage()));
    }

    /**
     * Asserts invalid image path.
     * @param manager the manager to use in the test.
     * @param path the path to use in the test.
     */
    private void assertInvalidImagePath(ImageLoader manager, String path) {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> manager.getImage(path));
    }

    /**
     * Asserts invalid blank image dimensions.
     * @param manager the manager to use in the test.
     * @param height the height to use in the test.
     * @param width the width to use in the test.
     */
    private void assertInvalidBlankImageDimensions(ImageLoader manager, int height, int width) {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> manager.newBlankImage(height, width));
    }

    /**
     * Provides test support for zero sized image.
     */
    private static final class ZeroSizedImage extends Image {
        /**
         * Provides test support for zero sized image.
         */
        @Override
        public int getWidth(ImageObserver observer) {
            return 0;
        }

        /**
         * Returns height.
         * @param observer the observer used by this test.
         * @return the result of get height.
         */
        @Override
        public int getHeight(ImageObserver observer) {
            return 0;
        }

        /**
         * Returns source.
         * @return the result of get source.
         */
        @Override
        public ImageProducer getSource() {
            return null;
        }

        /**
         * Returns graphics.
         * @return the result of get graphics.
         */
        @Override
        public Graphics getGraphics() {
            return null;
        }

        /**
         * Returns property.
         * @param name the name used by this test.
         * @param observer the observer used by this test.
         * @return the result of get property.
         */
        @Override
        public Object getProperty(String name, ImageObserver observer) {
            return UndefinedProperty;
        }
    }
}
