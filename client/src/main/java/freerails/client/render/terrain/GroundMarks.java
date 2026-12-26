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

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;

/**
 * Draws small marks on the ground: the crests of waves, and the hachures of the slopes and the
 * dots of the deserts of an old map.
 */
final class GroundMarks {

    private static final int TILE = BlockFrame.TILE;

    private final BlockFrame frame;
    private final TerrainFields fields;
    private final Pen pen;
    private final Grids grids;

    /**
     * Creates the marks of a block.
     *
     * @param frame the block
     * @param fields the properties of the ground
     * @param pen draws them, in units on the map
     * @param grids lends arrays
     */
    GroundMarks(BlockFrame frame, TerrainFields fields, Pen pen, Grids grids) {
        this.frame = frame;
        this.fields = fields;
        this.pen = pen;
        this.grids = grids;
    }

    /**
     * Draws the marks.
     *
     * @param built the pixels something is built on, where there are no waves
     */
    void draw(boolean[] built) {
        boolean vintage = pen.palette().vintage();
        if (vintage && fields.content.high()) {
            drawHachures();
        }
        if (vintage && fields.content.dry()) {
            drawDesertDots();
        }
        if (fields.content.sea()) {
            drawWaves(built);
        }
    }

    /** Draws short strokes that run down the slopes, thicker in the shade. */
    private void drawHachures() {
        int width = frame.width;
        float[] height = grids.blur(fields.height, (int) Math.max(1, 3 * frame.scale), width);
        double spacing = 4.2 / Math.pow(frame.scale, 0.8);
        double lengthening = 1 / Math.pow(frame.scale, 0.6);
        int end = (frame.top + frame.tiles) * TILE;
        int right = (frame.left + frame.tiles) * TILE;
        for (int row = (int) (frame.top * TILE / spacing); row * spacing < end; row++) {
            for (int column = (int) (frame.left * TILE / spacing); column * spacing < right; column++) {
                double x = (column + (Noise.at(column, row, 501) - 0.5) * 0.7) * spacing;
                double y = (row + (Noise.at(column, row, 502) - 0.5) * 0.7) * spacing;
                int i = frame.pixel(x, y);
                int pixelX = i % width;
                int pixelY = i / width;
                boolean hill = fields.hills[i] > 0.5;
                boolean foothill = fields.foothills[i] > 0.5;
                boolean mountain = fields.mountains[i] > 0.5;
                if ((double) fields.hills[i] + fields.foothills[i] + fields.mountains[i] < 0.5 || !fields.isLand(i)
                        || pixelX < 2 || pixelY < 2 || pixelX > width - 3 || pixelY > width - 3) {
                    continue;
                }
                double slopeX = (height[i + 1] - height[i - 1]) / 2 * frame.scale;
                double slopeY = (height[i + width] - height[i - width]) / 2 * frame.scale;
                double slope = Math.hypot(slopeX, slopeY);
                if (slope < (hill ? 0.16 : 0.1) || hill && Noise.at(column, row, 503) < 0.35) {
                    continue;
                }
                boolean shaded = (-slopeX - slopeY) / slope < 0;
                double length = lengthening * (hill ? Math.min(4.5, 2 + slope * 4) : Math.min(8, 3 + slope * 5));
                double thickness = lengthening * (shaded ? 1.15 : mountain ? 0.4 : 0.6)
                        * (hill ? 0.75 : foothill ? Math.min(1.5, 0.4 + slope) : Math.min(2.5, 0.6 + slope * 1.3));
                slopeX /= slope;
                slopeY /= slope;
                pen.fill(Pen.polygon(x - slopeY * thickness / 2, y + slopeX * thickness / 2,
                        x + slopeY * thickness / 2, y - slopeX * thickness / 2,
                        x - slopeX * length, y - slopeY * length),
                        mountain ? 0x2c2628 : hill ? 0x6a6a3c : Palette.INK, shaded ? 0.85 : 0.55);
            }
        }
    }

    /** Draws the dots that stand for sand. */
    private void drawDesertDots() {
        double spacing = 7 / Math.pow(frame.scale, 0.7);
        double radius = 0.75 / Math.pow(frame.scale, 0.6);
        for (int row = (int) (frame.top * TILE / spacing); row * spacing < (frame.top + frame.tiles) * TILE; row++) {
            for (int column = (int) (frame.left * TILE / spacing);
                 column * spacing < (frame.left + frame.tiles) * TILE; column++) {
                double x = (column + Noise.at(column, row, 951)) * spacing;
                double y = (row + Noise.at(column, row, 952)) * spacing;
                int i = frame.pixel(x, y);
                if (fields.desert[i] > 0.6 && fields.isLand(i)) {
                    pen.dot(x, y, radius, Palette.INK, 0.55);
                }
            }
        }
    }

    /**
     * Draws wave crests on the open sea, in loose groups across the wind.
     *
     * @param built the pixels something is built on
     */
    private void drawWaves(boolean[] built) {
        boolean vintage = pen.palette().vintage();
        double spacing = (vintage ? 26 : 15) * (frame.far ? 2.6 : frame.close ? 1 : 1.5);
        double size = frame.far ? 1.9 : frame.close ? 1 : 1.35;
        Graphics2D graphics = pen.graphics();
        for (int row = (int) (frame.top * TILE / spacing) - 1;
             row * spacing < (frame.top + frame.tiles) * TILE; row++) {
            for (int column = (int) (frame.left * TILE / spacing) - 1;
                 column * spacing < (frame.left + frame.tiles) * TILE; column++) {
                double x = (column + Noise.at(column, row, 841)) * spacing;
                double y = (row + Noise.at(column, row, 842)) * spacing;
                int i = frame.pixel(x, y);
                if (fields.sea[i] < 0.6f || fields.toLand[i] < 24 || fields.mud[i] > 0.25 || built[i]) {
                    continue;
                }
                double group = Noise.fractal(x / TILE * 0.55, y / TILE * 0.8, 843, 3);
                if (Noise.at(column, row, 844) > Noise.step(0.42, 0.72, group) * 0.6) {
                    continue;
                }
                double length = (3.5 + 6 * Noise.at(column, row, 845)) * size;
                double bend = (1.6 + 2 * Noise.at(column, row, 846)) * size;
                double opacity = (0.35 + 0.45 * Noise.at(column, row, 847)) * Noise.step(24, 60, fields.toLand[i]);
                AffineTransform before = graphics.getTransform();
                graphics.translate(x, y);
                graphics.rotate(-0.28 + (Noise.at(column, row, 848) - 0.5) * 0.35);
                if (vintage) {
                    double half = length * 0.55;
                    pen.drawRound(new QuadCurve2D.Double(-2 * half, 0, -half, -bend * 1.7, 0, 0),
                            0.8 * size, 0x4c6f78, opacity * 0.75);
                    pen.drawRound(new QuadCurve2D.Double(0, 0, half, -bend * 1.7, 2 * half, 0),
                            0.8 * size, 0x4c6f78, opacity * 0.75);
                } else {
                    drawCrest(length, bend, size, opacity);
                }
                graphics.setTransform(before);
            }
        }
    }

    /**
     * Draws the white crest of a wave and the shadow in front of it, around the origin.
     *
     * @param length half its length
     * @param bend how much it is bent
     * @param size the size of the strokes
     * @param opacity how much it covers
     */
    private void drawCrest(double length, double bend, double size, double opacity) {
        pen.drawRound(new QuadCurve2D.Double(-length, 1.7 * size, 0, -bend + 1.7 * size, length, 1.9 * size),
                1.7 * size, Colors.scale(pen.palette().deepSea(), 0.72), opacity * 0.5);
        Path2D crest = new Path2D.Double();
        crest.moveTo(-length, 0);
        crest.quadTo(0, -bend * 1.5, length, 0.3);
        crest.quadTo(0, -bend * 0.35, -length, 0);
        pen.fill(crest, 0xf4faf9, opacity);
        pen.drawRound(new QuadCurve2D.Double(-length, 0, 0, -bend * 1.4, length, 0.3), 0.7 * size, 0xf4faf9, opacity);
    }
}
