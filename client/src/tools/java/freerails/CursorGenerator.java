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

package freerails;

import freerails.client.render.asset.TileSetMetadata;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Draws the map cursors, one for each mode: brackets in the corners of the tile, which leave the
 * tile visible, and a badge with the symbol of the mode in the lower right corner. A dark outline
 * sets them off from any terrain. They have the size of the game's tiles, so they are not scaled
 * at the normal zoom.
 */
final class CursorGenerator {

    /** The cursors: their file names, colors, and symbols. */
    private enum Cursor {
        BUILD("buildtrack.png", new Color(0xffffff)),
        UPGRADE("upgradetrack.png", new Color(0xffd23f)),
        REMOVE("removetrack.png", new Color(0xff4b3e)),
        INSPECT("infomode.png", new Color(0x7fd0ff));

        private final String fileName;
        private final Color color;

        Cursor(String fileName, Color color) {
            this.fileName = fileName;
            this.color = color;
        }

        /** Returns the lines of the symbol, around the origin. */
        private Shape symbol() {
            Path2D path = new Path2D.Double();
            switch (this) {
                case BUILD -> {
                    line(path, -4.2, 0, 4.2, 0);
                    line(path, 0, -4.2, 0, 4.2);
                }
                case UPGRADE -> {
                    line(path, 0, 4.2, 0, -4.2);
                    line(path, -3.6, -0.8, 0, -4.2);
                    line(path, 3.6, -0.8, 0, -4.2);
                }
                case REMOVE -> {
                    line(path, -3.2, -3.2, 3.2, 3.2);
                    line(path, -3.2, 3.2, 3.2, -3.2);
                }
                case INSPECT -> {
                    // The dot of the "i" is a very short line with round ends.
                    line(path, 0, -4.2, 0, -4.1);
                    line(path, 0, -0.2, 0, 4.4);
                }
            }
            return path;
        }
    }

    /** Edge length of the area a cursor is drawn in, which is then scaled to the tile size. */
    private static final double DRAWING_SIZE = 48;

    /** Cursors are drawn this many times larger and then shrunk with averaging, for smooth edges. */
    private static final int SUPERSAMPLING = 8;

    private static final double BRACKET_INSET = 3.5;
    private static final double BRACKET_LENGTH = 10;
    private static final double BRACKET_ROUNDING = 4;
    private static final double BADGE_CENTER = 37;
    private static final double BADGE_RADIUS = 8.5;
    private static final double OUTLINE_WIDTH = 1.25;
    private static final Color OUTLINE = new Color(20, 20, 20, 190);
    private static final Color SYMBOL = new Color(0x202020);

    private CursorGenerator() {}

    /**
     * Draws the cursors and writes them.
     *
     * @param args the output directory
     * @throws IOException if a cursor cannot be written
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: CursorGenerator <output directory>");
        }
        Path directory = Files.createDirectories(Path.of(args[0]));
        int size = TileSetMetadata.loadDefault().tilePixelSize();
        for (Cursor cursor : Cursor.values()) {
            ImageIO.write(draw(cursor, size), "png", directory.resolve(cursor.fileName).toFile());
        }
    }

    /**
     * Draws a cursor.
     *
     * @param cursor the cursor
     * @param size the edge length in pixels
     * @return the image
     */
    private static BufferedImage draw(Cursor cursor, int size) {
        int largeSize = size * SUPERSAMPLING;
        BufferedImage large = new BufferedImage(largeSize, largeSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = large.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(largeSize / DRAWING_SIZE, largeSize / DRAWING_SIZE);

        Shape brackets = brackets();
        g.setColor(OUTLINE);
        g.setStroke(roundStroke(3 + 2 * OUTLINE_WIDTH));
        g.draw(brackets);
        g.setColor(cursor.color);
        g.setStroke(roundStroke(3));
        g.draw(brackets);

        g.translate(BADGE_CENTER, BADGE_CENTER);
        g.setColor(OUTLINE);
        g.fill(circle(BADGE_RADIUS + OUTLINE_WIDTH));
        g.setColor(cursor.color);
        g.fill(circle(BADGE_RADIUS));
        g.setColor(SYMBOL);
        g.setStroke(roundStroke(2.6));
        g.draw(cursor.symbol());
        g.dispose();
        return TrackTilesGenerator.downsample(large, SUPERSAMPLING);
    }

    /** Returns the brackets of all corners but the lower right one, where the badge is. */
    private static Shape brackets() {
        double inset = BRACKET_INSET;
        Path2D corner = new Path2D.Double();
        corner.moveTo(inset, inset + BRACKET_LENGTH);
        corner.lineTo(inset, inset + BRACKET_ROUNDING);
        corner.quadTo(inset, inset, inset + BRACKET_ROUNDING, inset);
        corner.lineTo(inset + BRACKET_LENGTH, inset);
        Path2D brackets = new Path2D.Double();
        for (int quarterTurns : new int[] {3, 0, 1}) {
            brackets.append(corner.createTransformedShape(AffineTransform.getQuadrantRotateInstance(
                    quarterTurns, DRAWING_SIZE / 2, DRAWING_SIZE / 2)), false);
        }
        return brackets;
    }

    private static void line(Path2D path, double x1, double y1, double x2, double y2) {
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
    }

    private static Shape circle(double radius) {
        return new Ellipse2D.Double(-radius, -radius, 2 * radius, 2 * radius);
    }

    private static BasicStroke roundStroke(double width) {
        return new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }
}
