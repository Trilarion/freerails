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

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * Draws the industries with their details, for the closer zoom levels. Each is drawn around the
 * origin and is a tile large.
 */
final class Industries {

    private static final int BRIGHT_TANK = 0xeeeae0;
    private static final int WIDE_TANK = 0xe0dccf;
    private static final int SILO = 0xece4d0;
    private static final int LOG = 0xa87a48;

    private final Pen pen;
    private final Palette palette;
    private final boolean vintage;
    private final int wall;
    private final int dark;
    private final int dirt;
    private final int fence;

    /**
     * Prepares the colors.
     *
     * @param pen draws the industries
     */
    Industries(Pen pen) {
        this.pen = pen;
        palette = pen.palette();
        vintage = palette.vintage();
        wall = vintage ? 0xd9c4a0 : 0xc9c4ba;
        dark = vintage ? 0x9b8468 : 0x77747a;
        dirt = vintage ? 0xddc79c : Colors.mix(palette.desert(), 0xa88a5c, 0.35);
        fence = vintage ? Palette.INK : 0x7a5a3a;
    }

    /**
     * Draws an industry.
     *
     * @param kind the kind of the tile; others than industries are not drawn
     * @param seed tells tiles of the same kind apart
     */
    void draw(TerrainKind kind, int seed) {
        switch (kind) {
            case FACTORY -> drawFactory();
            case REFINERY -> drawRefinery();
            case STOCK_YARD -> drawStockYard(seed);
            case FOOD_PLANT -> drawFoodPlant();
            case CATTLE_RANCH -> drawCattleRanch(seed);
            case GRAIN_ELEVATOR -> drawGrainElevator();
            case OIL_WELL -> drawOilWell(seed);
            case LUMBER_MILL -> drawLumberMill(seed);
            case SUGAR_PLANT -> drawSugarPlant();
            case TERMINAL -> drawTerminal();
            default -> {
                // the other kinds have no industry
            }
        }
    }

    /**
     * Draws paved ground.
     *
     * @param share how much darker than the streets it is, from 0 to 1
     */
    private void pave(double share) {
        pen.yard(Colors.mix(palette.street(), 0x9a948c, share), 0.95, 23);
    }

    /** Draws a hall with a saw-tooth roof and two chimneys. */
    private void drawFactory() {
        pave(0.3);
        for (int i = 0; i < 4; i++) {
            pen.roof(-20 + i * 8, -14, 8, 20, Colors.scale(palette.roof(0), i % 2 == 0 ? 0.95 : 1.02),
                    i == 3 ? 4 : 0, true);
        }
        pen.roof(-20, 10, 16, 9, dark, 3, false);
        pen.roof(2, 10, 17, 8, palette.roof(3), 3, true);
        int chimney = Colors.scale(palette.roof(2), 0.8);
        pen.tank(17, -15, 3, chimney, 7);
        pen.tank(17, -6, 3, chimney, 7);
        pen.smoke(17, -15);
        pen.smoke(17, -6);
    }

    /** Draws tanks that are connected by pipes. */
    private void drawRefinery() {
        pave(0.35);
        pen.line(1.8, dark, 1, -14, -12, -14, 12, 14, 12);
        pen.line(1.8, dark, 1, -3, -12, -3, 12);
        pen.tank(-14, -13, 7.5, BRIGHT_TANK, 4);
        pen.tank(3, -13, 7.5, BRIGHT_TANK, 4);
        pen.tank(-14, 5, 7.5, WIDE_TANK, 4);
        pen.tank(2, 4, 5, WIDE_TANK, 4);
        pen.roof(12, -2, 9, 17, Colors.scale(palette.roof(4), 0.9), 4, false);
        pen.tank(17, -16, 2.4, dark, 9);
        pen.smoke(17, -16);
        pen.roof(-8, 15, 16, 6, palette.roof(0), 2, true);
    }

    /**
     * Draws six pens with cattle.
     *
     * @param seed tells the yards apart
     */
    private void drawStockYard(int seed) {
        pen.yard(dirt, 1, 23);
        for (int row = 0; row < 2; row++) {
            for (int column = 0; column < 3; column++) {
                double x = -20 + column * 13.5;
                double y = -20 + row * 13;
                pen.line(1.1, fence, 1, x, y, x + 12.5, y, x + 12.5, y + 12, x, y + 12, x, y);
                for (int i = 0; i < 4; i++) {
                    drawCow(x + 3 + i % 2 * 6, y + 3.5 + i / 2 * 5, seed + column * 7 + row * 3 + i);
                }
            }
        }
        pen.roof(-20, 9, 26, 11, Colors.scale(palette.roof(2), 0.95), 4, true);
        pen.roof(10, 9, 10, 11, wall, 3, true);
    }

    /** Draws two halls and three silos. */
    private void drawFoodPlant() {
        pave(0.2);
        pen.roof(-20, -17, 27, 15, wall, 5, true);
        pen.roof(-20, 3, 18, 14, palette.roof(1), 4, true);
        for (int i = 0; i < 3; i++) {
            pen.tank(14, -13 + i * 10, 4.8, 0xe9e6dd, 6);
        }
        pen.roof(2, 8, 8, 10, dark, 3, false);
        pen.line(1.6, dark, 1, 7, -9, 14, -9);
    }

    /**
     * Draws a pasture with cattle and two barns.
     *
     * @param seed tells the ranches apart
     */
    private void drawCattleRanch(int seed) {
        pen.yard(Colors.mix(palette.grass(), dirt, 0.35), 0.8, 23);
        pen.line(1.2, fence, 1, -21, -20, 20, -18, 21, 6, -2, 8, -20, 5, -21, -20);
        pen.line(1, fence, 1, 2, -19, 0, 8);
        for (int i = 0; i < 8; i++) {
            drawCow(-16 + Noise.at(seed, i, 801) * 32, -15 + Noise.at(seed, i, 802) * 18, seed + i);
        }
        pen.roof(-18, 10, 17, 10, Colors.scale(palette.roof(0), 0.95), 4, true);
        pen.roof(6, 11, 9, 8, palette.roof(3), 2.5, true);
    }

    /** Draws two rows of silos. */
    private void drawGrainElevator() {
        pen.yard(dirt, 0.8, 22);
        for (int i = 0; i < 4; i++) {
            pen.tank(-13 + i * 8.6, -9, 5, SILO, 8);
        }
        for (int i = 0; i < 4; i++) {
            pen.tank(-13 + i * 8.6, 0, 5, 0xe2d9c2, 8);
        }
        pen.roof(-17, -7, 34, 5, dark, 0, false);
        pen.roof(-16, 10, 20, 9, palette.roof(0), 4, true);
    }

    /**
     * Draws two derricks and an oil tank.
     *
     * @param seed tells the wells apart
     */
    private void drawOilWell(int seed) {
        pen.yard(Colors.scale(dirt, 0.86), 0.9, 21);
        if (!vintage) {
            drawPuddle(2, 9, 7, seed);
        }
        int shadow = vintage ? Palette.INK : Pen.SHADOW;
        for (int side = -1; side <= 1; side += 2) {
            double x = side * 10;
            double y = side * -3;
            pen.fill(Pen.polygon(x - 7, y + 7, x + 7, y - 7, x + 17, y + 8, x + 13, y + 12), shadow,
                    vintage ? 0.14 : 0.28);
        }
        drawDerrick(10, -3);
        drawDerrick(-10, 3);
        drawOilTank();
    }

    /**
     * Draws spilled oil.
     *
     * @param x the center
     * @param y the center
     * @param radius the radius
     * @param seed tells the puddles apart
     */
    private void drawPuddle(double x, double y, double radius, int seed) {
        double[] points = new double[18];
        for (int i = 0; i < 9; i++) {
            double angle = i * Math.PI * 2 / 9;
            double distance = radius * (0.75 + 0.5 * Noise.at(i, seed, 5));
            points[2 * i] = x + distance * Math.cos(angle);
            points[2 * i + 1] = y + distance * Math.sin(angle);
        }
        pen.fill(Pen.polygon(points), 0x2a2420, 0.45);
    }

    /** Draws a round tank seen from above at an angle, like the derricks. */
    private void drawOilTank() {
        int color = vintage ? 0xd9c4a0 : 0xb9b3a6;
        if (!vintage) {
            pen.fill(Pen.polygon(9, 17, 17, 9, 25, 16, 17, 20), Pen.SHADOW, 0.28);
        }
        Graphics2D graphics = pen.graphics();
        graphics.setPaint(new GradientPaint(7, 0, new Color(Colors.scale(color, 1.12)),
                19, 0, new Color(Colors.scale(color, 0.62))));
        graphics.fill(new Rectangle2D.Double(7, 9, 12, 8));
        graphics.fill(new Ellipse2D.Double(7, 14, 12, 6));
        Ellipse2D top = new Ellipse2D.Double(7, 6, 12, 6);
        pen.fill(top, Colors.scale(color, 1.22), 1);
        pen.ink(top);
        pen.ink(new Arc2D.Double(7, 14, 12, 6, 180, 180, Arc2D.OPEN));
        pen.ink(Pen.polygon(7, 9, 7, 17));
        pen.ink(Pen.polygon(19, 9, 19, 17));
    }

    /**
     * Draws a tower seen from above and from the south, like the bridges: base, legs that approach
     * each other, braces, and platform.
     *
     * @param x the center
     * @param y the center
     */
    private void drawDerrick(double x, double y) {
        int light = vintage ? Palette.INK : 0xb8966a;
        int medium = vintage ? Palette.INK : 0x86684a;
        int darkWood = vintage ? Palette.INK : 0x4e3c2c;
        // the feet and the upper ends of the legs: front left and right, back right and left
        double[][] feet = {{x - 6.5, y + 6}, {x + 6.5, y + 6}, {x + 6.5, y - 4}, {x - 6.5, y - 4}};
        double[][] heads = {{x - 1.6, y - 13}, {x + 1.6, y - 13}, {x + 1.6, y - 15.6}, {x - 1.6, y - 15.6}};
        pen.fill(Pen.polygon(x - 7.5, y + 7, x + 7.5, y + 7, x + 7.5, y - 5, x - 7.5, y - 5),
                vintage ? 0xe2d0a8 : 0xdcc598, 1);
        pen.dot(x, y, 2, 0x201a16, 0.8);

        // from the back to the front
        drawBraces(feet, heads, 2, vintage ? Palette.INK : 0x7c6146, 0.75);
        drawBraces(feet, heads, 3, vintage ? Palette.INK : 0x7c6146, 1);
        drawBraces(feet, heads, 1, vintage ? Palette.INK : 0x44342a, 1);
        drawBraces(feet, heads, 0, vintage ? Palette.INK : 0x5e4630, 1);
        drawLeg(feet, heads, 3, 1.3, medium);
        drawLeg(feet, heads, 2, 1.3, darkWood);
        drawLeg(feet, heads, 0, 1.5, Colors.scale(light, 1.1));
        drawLeg(feet, heads, 1, 1.5, Colors.mix(light, darkWood, 0.45));

        Path2D platform = Pen.polygon(x - 2.3, y - 12.7, x + 2.3, y - 12.7, x + 2.3, y - 16, x - 2.3, y - 16);
        pen.fill(platform, vintage ? 0xe2cfa8 : Colors.scale(light, 1.12), 1);
        pen.draw(platform, 0.8, darkWood, 1);
        pen.dot(x, y - 14.3, 0.8, darkWood, 1);
    }

    /**
     * Draws a leg of a derrick.
     *
     * @param feet the lower ends of the legs
     * @param heads the upper ends of the legs
     * @param leg the number of the leg
     * @param width its width
     * @param color its color
     */
    private void drawLeg(double[][] feet, double[][] heads, int leg, double width, int color) {
        pen.line(width, color, 1, feet[leg][0], feet[leg][1], heads[leg][0], heads[leg][1]);
    }

    /**
     * Draws the crossed braces between two legs of a derrick.
     *
     * @param feet the lower ends of the legs
     * @param heads the upper ends of the legs
     * @param leg the number of the first leg; the other is the next one
     * @param color the color
     * @param opacity how much they cover
     */
    private void drawBraces(double[][] feet, double[][] heads, int leg, int color, double opacity) {
        double[] levels = {0, 0.36, 0.7};
        int next = (leg + 1) % 4;
        for (int i = 0; i < 2; i++) {
            double[] lowerLeft = between(feet[leg], heads[leg], levels[i]);
            double[] lowerRight = between(feet[next], heads[next], levels[i]);
            double[] upperLeft = between(feet[leg], heads[leg], levels[i + 1]);
            double[] upperRight = between(feet[next], heads[next], levels[i + 1]);
            pen.line(0.6, color, opacity * 0.9, lowerLeft[0], lowerLeft[1], upperRight[0], upperRight[1]);
            pen.line(0.6, color, opacity * 0.9, lowerRight[0], lowerRight[1], upperLeft[0], upperLeft[1]);
            pen.line(0.8, color, opacity, upperLeft[0], upperLeft[1], upperRight[0], upperRight[1]);
        }
    }

    /**
     * Returns a point on a line.
     *
     * @param from the start
     * @param to the end
     * @param share how far it is from the start, from 0 to 1
     * @return the point
     */
    private static double[] between(double[] from, double[] to, double share) {
        return new double[]{from[0] + (to[0] - from[0]) * share, from[1] + (to[1] - from[1]) * share};
    }

    /**
     * Draws piles of logs and boards, two halls, and sawdust.
     *
     * @param seed tells the mills apart
     */
    private void drawLumberMill(int seed) {
        pen.yard(dirt, 1, 21);
        for (int i = 0; i < 5; i++) {
            pen.line(2.6, i % 2 == 0 ? LOG : 0xc09058, 1, -18, -17 + i * 3, -3, -17 + i * 3);
        }
        for (int i = 0; i < 4; i++) {
            pen.line(2.6, i % 2 == 0 ? 0xb88850 : 0x9c6c40, 1, 3, 6 + i * 3.2, 18, 6 + i * 3.2);
        }
        pen.roof(-18, 3, 16, 15, palette.roof(1), 4, true);
        pen.roof(4, -15, 12, 11, wall, 3, true);
        for (int i = 0; i < 5; i++) {
            pen.dot(-20 + Noise.at(seed, i, 811) * 40, 20 - Noise.at(seed, i, 812) * 3, 1.5, 0xd8b880, 1);
        }
    }

    /** Draws rows of sugar cane, a hall, and tanks. */
    private void drawSugarPlant() {
        pen.yard(Colors.mix(palette.fields()[1], palette.grass(), 0.3), 0.9, 23);
        for (int i = 0; i < 6; i++) {
            pen.line(2.4, vintage ? 0x8fa070 : Colors.scale(palette.jungle(), 1.12), 1,
                    -20, -20 + i * 4, 2, -20 + i * 4);
        }
        pen.roof(-19, 7, 24, 13, wall, 4, true);
        pen.tank(13, -13, 5.5, SILO, 5);
        pen.tank(13, 0, 5.5, SILO, 5);
        pen.tank(14, 14, 2.8, Colors.scale(palette.roof(2), 0.8), 8);
        pen.smoke(14, 14);
    }

    /** Draws two long sheds with goods between them. */
    private void drawTerminal() {
        pave(0.15);
        pen.roof(-20, -19, 40, 10, palette.roof(3), 4, true);
        pen.roof(-20, 8, 40, 10, palette.roof(1), 4, true);
        int[] goods = {LOG, wall, palette.roof(0), dark, 0xc09058};
        for (int i = 0; i < goods.length; i++) {
            pen.roof(-18 + i * 7.6, -4 + i % 2 * 3, 5, 5, goods[i], 1.8, false);
        }
    }

    /**
     * Draws a cow.
     *
     * @param x the center
     * @param y the center
     * @param seed decides on its color
     */
    private void drawCow(double x, double y, int seed) {
        pen.fill(new Ellipse2D.Double(x - 1.7, y - 1.1, 3.4, 2.2),
                vintage ? Palette.INK : Noise.at(seed, 1, 821) < 0.5 ? 0x6a4430 : 0xf0ebe0, 1);
    }
}
