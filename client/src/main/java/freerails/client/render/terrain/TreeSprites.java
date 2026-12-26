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

package freerails.client.render.terrain;

import freerails.client.render.asset.ZoomLevel;

import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;

/**
 * The pictures of the trees at a zoom level, in several sizes and shades. They are drawn once,
 * because a block of jungle has thousands of trees.
 */
final class TreeSprites {

    private static final int SIZES = 6;
    private static final int SHADES = 8;
    private static final double DARKEST = 0.78;
    private static final double SHADE = 0.055;

    private final BufferedImage[] images = new BufferedImage[SIZES * SHADES];
    /** Half the width and height of the pictures in pixels. */
    private final int half;

    /**
     * Draws the trees.
     *
     * @param zoom the zoom level
     * @param palette the colors
     */
    TreeSprites(ZoomLevel zoom, Palette palette) {
        BlockFrame frame = new BlockFrame(zoom, 0, 0);
        half = (int) Math.ceil(16 * frame.treeSize * frame.scale);
        for (int i = 0; i < images.length; i++) {
            images[i] = new BufferedImage(2 * half, 2 * half, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D graphics = Pen.smooth(images[i].createGraphics());
            try {
                graphics.translate(half, half);
                graphics.scale(frame.scale, frame.scale);
                drawTree(new Pen(graphics, palette), 0, 0, (i / SHADES + 0.5) / SIZES,
                        DARKEST + SHADE * (i % SHADES + 0.5), frame.treeSize);
            } finally {
                graphics.dispose();
            }
        }
    }

    /**
     * Returns the number of the picture of a tree.
     *
     * @param size its size, from 0 to 1
     * @param brightness its brightness, about 1
     * @return the number
     */
    static int number(double size, double brightness) {
        return Math.min(SIZES - 1, (int) (size * SIZES)) * SHADES
                + Math.clamp((int) ((brightness - DARKEST) / SHADE), 0, SHADES - 1);
    }

    /**
     * Draws a tree.
     *
     * @param graphics draws on the pixels of a block
     * @param number the number of the picture
     * @param x the center in pixels
     * @param y the center in pixels
     */
    void draw(Graphics2D graphics, int number, int x, int y) {
        graphics.drawImage(images[number], x - half, y - half, null);
    }

    /**
     * Draws a tree with shapes.
     *
     * @param pen draws it
     * @param x the center
     * @param y the center
     * @param size its size, from 0 to 1
     * @param brightness its brightness, about 1
     * @param factor how much larger it is drawn
     */
    static void drawTree(Pen pen, double x, double y, double size, double brightness, double factor) {
        if (pen.palette().vintage()) {
            double radius = (3.4 + size * 1.8) * factor;
            double foot = y + radius + 2.6;
            pen.dot(x, y, radius, 0x8fa070, 0.75);
            pen.draw(new Arc2D.Double(x - radius, y - radius, 2 * radius, 2 * radius, -70, 250, Arc2D.OPEN),
                    0.9, Palette.INK, 0.8);
            pen.draw(new Line2D.Double(x, y + radius - 0.5, x, foot), 0.9, Palette.INK, 0.8);
            pen.draw(new Line2D.Double(x + radius * 0.3, y - radius * 0.2, x + radius * 0.8, y - radius * 0.2),
                    0.7, Palette.INK, 0.8);
            pen.draw(new Line2D.Double(x + radius * 0.2, y + radius * 0.3, x + radius * 0.8, y + radius * 0.3),
                    0.7, Palette.INK, 0.8);
            pen.draw(new Line2D.Double(x, foot, x + 4, foot), 0.7, Palette.INK, 0.8);
            return;
        }
        double radius = (4.2 + size * 3.4) * factor;
        double light = brightness * 1.22;
        pen.dot(x + 2.4, y + 3, radius, 0x1c3218, 0.42);
        pen.dot(x, y, radius, Colors.scale(0x3c672f, light), 1);
        pen.dot(x - radius * 0.22, y - radius * 0.25, radius * 0.72, Colors.scale(0x517f3c, light), 0.9);
        pen.dot(x - radius * 0.38, y - radius * 0.42, radius * 0.38, Colors.scale(0x739f50, light), 0.8);
    }
}
