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

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The side-on pictures of engines and wagons, as plain pixels, so that the user interface can
 * show a train's consist without the drawing library of the map. May be used from any thread.
 */
public final class SideOnImages {

    private final GraphicsAssets assets;
    private final Map<Integer, Pixels> engines = new HashMap<>();
    private final Map<Integer, Pixels> wagons = new HashMap<>();

    /**
     * The pixels of a picture.
     *
     * @param width the width
     * @param height the height
     * @param argb the pixels, row by row, as ARGB
     */
    public record Pixels(int width, int height, int[] argb) {

        /**
         * Shrinks the picture, keeping its proportions. Each new pixel is the average of the area
         * it covers, so that small pictures stay smooth. Colors count by their opacity, so
         * transparent pixels do not darken the edges.
         *
         * @param newHeight the new height, at least 1
         * @return the smaller picture, or this one if it is not higher than the new height
         */
        public Pixels shrunkTo(int newHeight) {
            if (newHeight < 1) {
                throw new IllegalArgumentException("The height is " + newHeight + " instead of at least 1.");
            }
            if (newHeight >= height) {
                return this;
            }
            int newWidth = Math.max(1, (int) Math.round(width * (double) newHeight / height));
            int[] result = new int[newWidth * newHeight];
            for (int y = 0; y < newHeight; y++) {
                for (int x = 0; x < newWidth; x++) {
                    result[y * newWidth + x] = average(
                            x * (double) width / newWidth, (x + 1) * (double) width / newWidth,
                            y * (double) height / newHeight, (y + 1) * (double) height / newHeight);
                }
            }
            return new Pixels(newWidth, newHeight, result);
        }

        /** Returns the average color of an area, in which pixels at the edges count in part. */
        private int average(double left, double right, double top, double bottom) {
            double alpha = 0;
            double red = 0;
            double green = 0;
            double blue = 0;
            for (int y = (int) top; y < Math.min(height, Math.ceil(bottom)); y++) {
                double rows = Math.min(bottom, y + 1) - Math.max(top, y);
                for (int x = (int) left; x < Math.min(width, Math.ceil(right)); x++) {
                    int pixel = argb[y * width + x];
                    double part = rows * (Math.min(right, x + 1) - Math.max(left, x)) * (pixel >>> 24);
                    alpha += part;
                    red += part * (pixel >> 16 & 0xff);
                    green += part * (pixel >> 8 & 0xff);
                    blue += part * (pixel & 0xff);
                }
            }
            if (alpha == 0) {
                return 0;
            }
            return (int) Math.round(alpha / ((right - left) * (bottom - top))) << 24
                    | (int) Math.round(red / alpha) << 16
                    | (int) Math.round(green / alpha) << 8
                    | (int) Math.round(blue / alpha);
        }
    }

    /**
     * Creates the pictures of a game.
     *
     * @param assets the graphics of the game
     */
    public SideOnImages(GraphicsAssets assets) {
        this.assets = Objects.requireNonNull(assets, "assets");
    }

    /**
     * Returns the picture of an engine type.
     *
     * @param engineId the engine type
     * @return the picture
     */
    public synchronized Pixels engine(int engineId) {
        return engines.computeIfAbsent(engineId, id -> pixels(assets.getEngineImages(id).getSideOnImage()));
    }

    /**
     * Returns the picture of a wagon for a cargo type.
     *
     * @param cargoId the cargo type
     * @return the picture
     */
    public synchronized Pixels wagon(int cargoId) {
        return wagons.computeIfAbsent(cargoId, id -> pixels(assets.getWagonImages(id).getSideOnImage()));
    }

    /**
     * Copies the pixels of an image.
     *
     * @param image the image
     * @return the pixels
     */
    private static Pixels pixels(Image image) {
        int width = Math.max(1, image.getWidth(null));
        int height = Math.max(1, image.getHeight(null));
        BufferedImage copy = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        try {
            g.drawImage(image, 0, 0, null);
        } finally {
            g.dispose();
        }
        return new Pixels(width, height, copy.getRGB(0, 0, width, height, null, 0, width));
    }
}
