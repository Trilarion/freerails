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
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.ArrayList;
import java.util.List;

/**
 * The rivers of a block: strokes from tile to tile, which widen to lakes and split into a delta at
 * the sea, bent by noise.
 */
final class Rivers {

    /** The horizontal and vertical steps to the neighbors in the north, east, south, and west. */
    static final int[][] SIDES = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private static final int TILE = BlockFrame.TILE;
    /** The width and height of the squares in which empty parts are skipped. */
    private static final int SQUARE = 16;

    private final TerrainSnapshot terrain;
    private final BlockFrame frame;
    private final List<Mouth> mouths = new ArrayList<>();
    /** How much the strokes are widened to stay visible from far away. */
    private final double widening;
    private final BufferedImage mask;

    /**
     * Where a river meets the sea.
     *
     * @param x the horizontal position on the map in units
     * @param y the vertical position on the map in units
     * @param towardsX the horizontal step to the sea
     * @param towardsY the vertical step to the sea
     */
    record Mouth(double x, double y, int towardsX, int towardsY) {}

    /**
     * Draws the strokes of the rivers of a block.
     *
     * @param terrain the terrain
     * @param frame the block
     * @param vintage whether the block looks like an old map
     */
    Rivers(TerrainSnapshot terrain, BlockFrame frame, boolean vintage) {
        this.terrain = terrain;
        this.frame = frame;
        widening = frame.far ? 1.35 : 1;
        mask = new BufferedImage(frame.width, frame.width, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = Pen.smooth(mask.createGraphics());
        try {
            graphics.setTransform(frame.paddedView());
            graphics.setColor(Color.WHITE);
            double strokeWidth = (vintage ? 10 : 13) * widening;
            for (int y = frame.top - 3; y <= frame.top + frame.tiles + 2; y++) {
                for (int x = frame.left - 3; x <= frame.left + frame.tiles + 2; x++) {
                    if (terrain.isOnMap(x, y) && terrain.kindAt(x, y).isRiver()) {
                        drawTile(graphics, x, y, strokeWidth);
                    }
                }
            }
        } finally {
            graphics.dispose();
        }
    }

    /**
     * Returns where the rivers meet the sea.
     *
     * @return the mouths
     */
    List<Mouth> mouths() {
        return mouths;
    }

    /**
     * Draws the river on a tile.
     *
     * @param graphics draws the mask
     * @param x the column
     * @param y the row
     * @param strokeWidth the width of a river away from the sea
     */
    private void drawTile(Graphics2D graphics, int x, int y, double strokeWidth) {
        boolean delta = isNearSea(x, y);
        graphics.setStroke(stroke(delta ? strokeWidth * (0.6 + 0.35 * Noise.at(x, y, 205)) : strokeWidth));
        List<Integer> sides = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            int nextX = x + SIDES[side][0];
            int nextY = y + SIDES[side][1];
            if (nextX >= 0 && nextY >= 0 && isWater(nextX, nextY)) {
                sides.add(side);
            }
        }
        double spread = delta ? 0.5 : 0.3;
        double centerX = (x + 0.5 + (Noise.at(x, y, 203) - 0.5) * spread) * TILE;
        double centerY = (y + 0.5 + (Noise.at(x, y, 204) - 0.5) * spread) * TILE;
        if (sides.isEmpty()) {
            graphics.fill(new Ellipse2D.Double(centerX - 14, centerY - 11, 28, 22));
        } else if (sides.size() == 2) {
            Point2D from = crossing(x, y, sides.get(0));
            Point2D to = crossing(x, y, sides.get(1));
            graphics.draw(new QuadCurve2D.Double(from.getX(), from.getY(), centerX, centerY, to.getX(), to.getY()));
        } else {
            for (int side : sides) {
                Point2D to = crossing(x, y, side);
                double bend = (Noise.at(x * 4 + side, y, 206) - 0.5) * 18;
                graphics.draw(new QuadCurve2D.Double(centerX, centerY,
                        (centerX + to.getX()) / 2 + SIDES[side][1] * bend,
                        (centerY + to.getY()) / 2 + SIDES[side][0] * bend, to.getX(), to.getY()));
            }
        }
        for (int side : sides) {
            if (terrain.kindAt(x + SIDES[side][0], y + SIDES[side][1]).isSea()) {
                drawMouth(graphics, x, y, side);
            }
        }
        if (!delta && terrain.kindAt(x + 1, y).isRiver() && terrain.kindAt(x, y + 1).isRiver()
                && terrain.kindAt(x + 1, y + 1).isRiver()) {
            graphics.fill(lake(x, y));
        }
    }

    /**
     * Draws the arms in which a river flows into the sea.
     *
     * @param graphics draws the mask
     * @param x the column of the river
     * @param y the row of the river
     * @param side the side of the sea
     */
    private void drawMouth(Graphics2D graphics, int x, int y, int side) {
        Point2D start = crossing(x, y, side);
        int towardsX = SIDES[side][0];
        int towardsY = SIDES[side][1];
        mouths.add(new Mouth(start.getX(), start.getY(), towardsX, towardsY));
        for (int arm = -1; arm <= 1; arm++) {
            if (!frame.close && arm != 0) {
                continue;
            }
            double angle = arm * 0.72 + (Noise.at(x * 4 + side, y * 3 + arm, 207) - 0.5) * 0.3;
            double armX = towardsX * Math.cos(angle) - towardsY * Math.sin(angle);
            double armY = towardsX * Math.sin(angle) + towardsY * Math.cos(angle);
            graphics.setStroke(stroke((arm == 0 ? 7 : 5.5) * widening));
            graphics.draw(new QuadCurve2D.Double(start.getX() - towardsX * 9, start.getY() - towardsY * 9,
                    start.getX() + towardsX * 9, start.getY() + towardsY * 9,
                    start.getX() + armX * 46, start.getY() + armY * 46));
        }
    }

    /**
     * Returns the lake where four river tiles form a square.
     *
     * @param x the left column
     * @param y the upper row
     * @return the outline
     */
    private static Path2D lake(int x, int y) {
        Path2D outline = new Path2D.Double();
        for (int i = 0; i <= 40; i++) {
            double angle = i * Math.PI / 20;
            double radius = 32 + 13 * Noise.fractal(3 + Math.cos(angle) * 1.3 + x * 7,
                    3 + Math.sin(angle) * 1.3 + y * 7, 208, 2);
            double pointX = (x + 1) * TILE + Math.cos(angle) * radius * 1.12;
            double pointY = (y + 1) * TILE + Math.sin(angle) * radius * 0.95;
            if (i == 0) {
                outline.moveTo(pointX, pointY);
            } else {
                outline.lineTo(pointX, pointY);
            }
        }
        return outline;
    }

    /**
     * Bends the strokes.
     *
     * @param shiftX how far each pixel is shifted horizontally
     * @param shiftY how far each pixel is shifted vertically
     * @param grids lends the arrays
     * @return how much of each pixel is river, from 0 to 1
     */
    float[] bent(float[] shiftX, float[] shiftY, Grids grids) {
        byte[] strokes = ((DataBufferByte) mask.getRaster().getDataBuffer()).getData();
        int width = frame.width;
        float[] result = grids.zeros(width * width);
        int reach = (int) Math.ceil(8 * frame.scale) + 2;
        for (int top = 0; top < width; top += SQUARE) {
            for (int left = 0; left < width; left += SQUARE) {
                if (!hasRiver(strokes, left, top, reach)) {
                    continue;
                }
                for (int y = top; y < Math.min(width, top + SQUARE); y++) {
                    for (int x = left; x < Math.min(width, left + SQUARE); x++) {
                        int pixel = y * width + x;
                        float fromX = Math.clamp(x + shiftX[pixel], 0, width - 1.01f);
                        float fromY = Math.clamp(y + shiftY[pixel], 0, width - 1.01f);
                        int column = (int) fromX;
                        int row = (int) fromY;
                        int from = row * width + column;
                        float a = fromX - column;
                        float b = fromY - row;
                        result[pixel] = (((strokes[from] & 255) * (1 - a) + (strokes[from + 1] & 255) * a) * (1 - b)
                                + ((strokes[from + width] & 255) * (1 - a) + (strokes[from + width + 1] & 255) * a) * b)
                                / 255f;
                    }
                }
            }
        }
        return result;
    }

    /**
     * Returns whether there is a stroke in or near a square.
     *
     * @param strokes the mask
     * @param left the left edge of the square
     * @param top the upper edge of the square
     * @param reach how far around the square matters
     * @return whether there is a stroke
     */
    private boolean hasRiver(byte[] strokes, int left, int top, int reach) {
        int width = frame.width;
        // every second pixel is enough, because the strokes are wider
        for (int y = Math.max(0, top - reach); y < Math.min(width, top + SQUARE + reach); y += 2) {
            for (int x = Math.max(0, left - reach); x < Math.min(width, left + SQUARE + reach); x += 2) {
                if (strokes[y * width + x] != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns where rivers cross the edge between two tiles; both tiles get the same place.
     *
     * @param x the column of a tile
     * @param y the row of a tile
     * @param side the side of the other tile
     * @return the position on the map in units
     */
    private static Point2D crossing(int x, int y, int side) {
        int otherX = x + SIDES[side][0];
        int otherY = y + SIDES[side][1];
        boolean vertical = side % 2 == 0;
        double shift = (Noise.at(Math.min(x, otherX), Math.min(y, otherY), vertical ? 201 : 202) - 0.5) * 0.5;
        return new Point2D.Double(((x + otherX) / 2.0 + 0.5 + (vertical ? shift : 0)) * TILE,
                ((y + otherY) / 2.0 + 0.5 + (vertical ? 0 : shift)) * TILE);
    }

    /**
     * Returns whether the sea is at most two tiles away.
     *
     * @param x the column
     * @param y the row
     * @return whether the river is narrower and winds more here
     */
    private boolean isNearSea(int x, int y) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                if (terrain.kindAt(x + dx, y + dy).isSea()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns whether a tile is a river or sea.
     *
     * @param x the column
     * @param y the row
     * @return whether a river continues there
     */
    private boolean isWater(int x, int y) {
        TerrainKind kind = terrain.kindAt(x, y);
        return kind.isRiver() || kind.isSea();
    }

    /**
     * Returns a stroke with round ends.
     *
     * @param width the width in units
     * @return the stroke
     */
    private static BasicStroke stroke(double width) {
        return new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }
}
