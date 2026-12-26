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

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Draws simple shapes and the parts of buildings in the way of a look: with shadows, or with ink
 * lines like on an old map.
 */
final class Pen {

    /** The color of shadows. */
    static final int SHADOW = 0x1e2420;
    private static final float INK_WIDTH = 0.8f;

    private final Graphics2D graphics;
    private final Palette palette;

    /**
     * Creates a pen.
     *
     * @param graphics draws the shapes
     * @param palette the colors of the look
     */
    Pen(Graphics2D graphics, Palette palette) {
        this.graphics = graphics;
        this.palette = palette;
    }

    /**
     * Switches a graphics context to smooth and exact edges.
     *
     * @param graphics the context
     * @return the same context
     */
    static Graphics2D smooth(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return graphics;
    }

    /**
     * Returns the graphics context, for transformations.
     *
     * @return the context
     */
    Graphics2D graphics() {
        return graphics;
    }

    /**
     * Returns the colors.
     *
     * @return the palette
     */
    Palette palette() {
        return palette;
    }

    /**
     * Fills a shape.
     *
     * @param shape the shape
     * @param color its color
     * @param opacity how much it covers
     */
    void fill(Shape shape, int color, double opacity) {
        graphics.setColor(Colors.of(color, opacity));
        graphics.fill(shape);
    }

    /**
     * Draws the outline of a shape.
     *
     * @param shape the shape
     * @param width the width of the line
     * @param color its color
     * @param opacity how much it covers
     */
    void draw(Shape shape, double width, int color, double opacity) {
        graphics.setStroke(new BasicStroke((float) width));
        graphics.setColor(Colors.of(color, opacity));
        graphics.draw(shape);
    }

    /**
     * Draws a shape's outline with round ends.
     *
     * @param shape the shape
     * @param width the width of the line
     * @param color its color
     * @param opacity how much it covers
     */
    void drawRound(Shape shape, double width, int color, double opacity) {
        graphics.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.setColor(Colors.of(color, opacity));
        graphics.draw(shape);
    }

    /**
     * Draws the ink outline of a shape if the look has one.
     *
     * @param shape the shape
     */
    void ink(Shape shape) {
        if (palette.vintage()) {
            draw(shape, INK_WIDTH, Palette.INK, 1);
        }
    }

    /**
     * Fills a circle.
     *
     * @param x the center
     * @param y the center
     * @param radius the radius
     * @param color its color
     * @param opacity how much it covers
     */
    void dot(double x, double y, double radius, int color, double opacity) {
        fill(circle(x, y, radius), color, opacity);
    }

    /**
     * Draws lines from point to point.
     *
     * @param width the width of the lines
     * @param color their color
     * @param opacity how much they cover
     * @param points the horizontal and vertical positions in turn
     */
    void line(double width, int color, double opacity, double... points) {
        drawRound(path(false, points), width, color, opacity);
    }

    /**
     * Returns a polygon.
     *
     * @param points the horizontal and vertical positions of the corners in turn
     * @return the polygon
     */
    static Path2D polygon(double... points) {
        return path(true, points);
    }

    /**
     * Returns a path from point to point.
     *
     * @param closed whether it returns to the start
     * @param points the horizontal and vertical positions in turn
     * @return the path
     */
    private static Path2D path(boolean closed, double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        if (closed) {
            path.closePath();
        }
        return path;
    }

    /**
     * Returns a circle.
     *
     * @param x the center
     * @param y the center
     * @param radius the radius
     * @return the circle
     */
    static Shape circle(double x, double y, double radius) {
        return new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius);
    }

    /**
     * Draws a building seen from above.
     *
     * @param x the left edge
     * @param y the upper edge
     * @param width the width
     * @param depth the depth
     * @param color the color of the roof
     * @param height the length of the shadow
     * @param gabled whether the roof has a ridge along the longer side, or else is flat
     */
    void roof(double x, double y, double width, double depth, int color, double height, boolean gabled) {
        boolean vintage = palette.vintage();
        if (!vintage) {
            fill(polygon(x, y + depth, x + height, y + depth + height, x + width + height, y + depth + height,
                    x + width + height, y + height, x + width, y, x + width, y + depth), SHADOW, 0.33);
        }
        Rectangle2D outline = new Rectangle2D.Double(x, y, width, depth);
        fill(outline, color, 1);
        boolean wide = width >= depth;
        if (gabled) {
            fill(wide ? new Rectangle2D.Double(x, y + depth / 2, width, depth / 2)
                    : new Rectangle2D.Double(x + width / 2, y, width / 2, depth),
                    Colors.scale(color, vintage ? 0.86 : 0.78), 1);
            if (!vintage) {
                draw(wide ? new Line2D.Double(x, y + depth / 2, x + width, y + depth / 2)
                        : new Line2D.Double(x + width / 2, y, x + width / 2, y + depth), 0.8, Colors.scale(color, 1.18), 1);
            }
        } else {
            draw(new Rectangle2D.Double(x + 1, y + 1, width - 2, depth - 2), 0.9, Colors.scale(color, 1.12), 1);
        }
        ink(outline);
    }

    /**
     * Draws a round tank, silo, or chimney seen from above.
     *
     * @param x the center
     * @param y the center
     * @param radius the radius
     * @param color the color
     * @param height the length of the shadow
     */
    void tank(double x, double y, double radius, int color, double height) {
        if (!palette.vintage()) {
            line(2 * radius, SHADOW, 0.3, x, y, x + height, y + height);
        }
        dot(x, y, radius, color, 1);
        dot(x - radius * 0.2, y - radius * 0.2, radius * 0.6, Colors.scale(color, 1.12), 1);
        ink(circle(x, y, radius));
    }

    /**
     * Draws the worked ground below buildings, around the origin.
     *
     * @param color the color
     * @param opacity how much it covers
     * @param size half the width and height
     */
    void yard(int color, double opacity, double size) {
        if (palette.vintage()) {
            fill(rounded(size, 12), Colors.mix(color, palette.grass(), 0.5), 0.8);
            return;
        }
        // several layers give a soft edge
        for (int i = 0; i < 4; i++) {
            fill(rounded(size + 2 - i * 1.6, 16), color, opacity * 0.32);
        }
        fill(rounded(size - 4, 12), color, opacity * 0.4);
    }

    /**
     * Returns a square around the origin with round corners.
     *
     * @param size half the width and height
     * @param arc the diameter of the corners
     * @return the shape
     */
    private static Shape rounded(double size, double arc) {
        return new RoundRectangle2D.Double(-size, -size, 2 * size, 2 * size, arc, arc);
    }

    /**
     * Draws smoke that drifts to the north-east.
     *
     * @param x where it starts
     * @param y where it starts
     */
    void smoke(double x, double y) {
        if (palette.vintage()) {
            line(0.9, Palette.INK, 0.6, x, y, x + 3, y - 4, x + 7, y - 5, x + 10, y - 9);
            return;
        }
        for (int i = 0; i < 5; i++) {
            dot(x + i * 3.2, y - i * 2.8, 2 + i * 0.9, 0xf2f2f0, 0.5 - 0.08 * i);
        }
    }
}
