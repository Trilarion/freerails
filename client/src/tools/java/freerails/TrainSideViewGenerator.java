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

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static freerails.TrainColors.BRASS;
import static freerails.TrainColors.METAL;
import static freerails.TrainColors.OUTLINE;
import static freerails.TrainColors.shade;

/**
 * Draws the engines and wagons as seen from the side, with their front to the left, in the colors
 * of their overhead views. All images have the same height and a transparent background, and the
 * couplings are at the same height, so that images side by side form a train.
 *
 * <p>The unit of all coordinates is a pixel of the image, with the origin at the upper left.
 */
final class TrainSideViewGenerator {

    /** Draws a vehicle. */
    @FunctionalInterface
    private interface Drawing {
        void draw(TrainSideViewGenerator generator);
    }

    /** The vehicles: their file names, widths, and drawings. */
    private enum Vehicle {
        GRASSHOPPER("Grasshopper", 225, TrainSideViewGenerator::drawGrasshopper),
        NORRIS("Norris", 350, TrainSideViewGenerator::drawNorris),
        COFFEE("Coffee", t -> t.drawBoxcar(TrainColors.COFFEE)),
        FOOD("Food", t -> t.drawBoxcar(TrainColors.FOOD)),
        SUGAR("Sugar", t -> t.drawBoxcar(TrainColors.SUGAR)),
        GRAIN("Grain", TrainSideViewGenerator::drawHopper),
        LIVESTOCK("Livestock", TrainSideViewGenerator::drawStockCar),
        MAIL("Mail", TrainSideViewGenerator::drawMailCoach),
        PASSENGERS("Passengers", TrainSideViewGenerator::drawPassengerCoach),
        OIL("Oil", t -> t.drawTank(TrainColors.OIL)),
        PETROLEUM("Petroleum", t -> t.drawTank(TrainColors.PETROLEUM)),
        EXPORT_GOODS("Export_Goods", t -> t.drawCrates(TrainColors.EXPORT_GOODS)),
        MFG_GOODS("Mfg._Goods", t -> t.drawCrates(TrainColors.MFG_GOODS)),
        WOOD("Wood", TrainSideViewGenerator::drawTimber);

        private final String fileName;
        private final int width;
        private final Drawing drawing;

        Vehicle(String name, Drawing drawing) {
            this(name, 200, drawing);
        }

        Vehicle(String name, int width, Drawing drawing) {
            this.fileName = name + ".png";
            this.width = width;
            this.drawing = drawing;
        }
    }

    private static final int HEIGHT = 100;

    /** Vehicles are drawn this many times larger and then shrunk with averaging, for smooth edges. */
    private static final int SUPERSAMPLING = 8;

    /** The left and right end of the body of a wagon, and its length. */
    private static final double LEFT = 10;
    private static final double RIGHT = 190;
    private static final double LENGTH = RIGHT - LEFT;

    /** The right end of the frame of an engine. */
    private static final double ENGINE_END = 218;

    /** The height of the axles of small wheels, and the radius of the wheels. */
    private static final double SMALL_AXLE = 90;
    private static final double SMALL_WHEEL = 9.5;

    private static final Color GLASS = new Color(0x3c4650);
    private static final Color TYRE = new Color(0x85858c);
    private static final Color WHEEL = new Color(0x5a5a60);
    private static final Color STEEL = new Color(0xc8c8d0);
    private static final Color COAL = new Color(0x46464a);

    private final Graphics2D g;

    private TrainSideViewGenerator(Graphics2D g) {
        this.g = g;
    }

    /**
     * Draws the vehicles and writes them.
     *
     * @param args the output directory
     * @throws IOException if an image cannot be written
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: TrainSideViewGenerator <output directory>");
        }
        Path directory = Files.createDirectories(Path.of(args[0]));
        for (Vehicle vehicle : Vehicle.values()) {
            ImageIO.write(draw(vehicle), "png", directory.resolve(vehicle.fileName).toFile());
        }
    }

    /** Draws a vehicle in its final size. */
    private static BufferedImage draw(Vehicle vehicle) {
        BufferedImage large = new BufferedImage(vehicle.width * SUPERSAMPLING, HEIGHT * SUPERSAMPLING,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = large.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(SUPERSAMPLING, SUPERSAMPLING);
        vehicle.drawing.draw(new TrainSideViewGenerator(g));
        g.dispose();
        return TrackTilesGenerator.downsample(large, SUPERSAMPLING);
    }

    // Engines

    /** A tank engine: the water is in a long tank beside the boiler. */
    private void drawGrasshopper() {
        Color color = TrainColors.GRASSHOPPER;
        drawEngine(color, 158);
        fill(OUTLINE, rectangle(215, 68, 10, 4));
        fill(OUTLINE, rounded(58, 42, 96, 26, 3));
        fill(vertical(44, shade(color, 0.2), 66, shade(color, -0.2)), rounded(60, 44, 92, 22, 2));
        line(BRASS, 1.2, rounded(64, 47, 84, 16, 4));
    }

    /** An engine with a tender. */
    private void drawNorris() {
        drawEngine(TrainColors.NORRIS, 162);
        drawTender(TrainColors.NORRIS, 230, 344);
    }

    /**
     * Draws an engine without its tank or tender.
     *
     * @param color the color of the engine
     * @param cab the left end of the cab
     */
    private void drawEngine(Color color, double cab) {
        // the frame with the buffer beam and the front coupling
        fill(OUTLINE, rectangle(8, 66, ENGINE_END - 8, 9));
        fill(shade(color, -0.25), rectangle(9.5, 67.5, ENGINE_END - 11, 6));
        fill(OUTLINE, rectangle(4, 63, 6, 13));
        fill(TrainColors.BUFFER_BEAM, rectangle(5.2, 64.2, 3.6, 10.6));
        fill(OUTLINE, rectangle(0, 68, 5, 4));

        // the chimney, the dome, and the whistle
        drawUprightCylinder(28, 12, 14, 25, METAL);
        fill(OUTLINE, rounded(24.5, 6, 21, 8, 3));
        fill(METAL, rounded(26, 7.5, 18, 5, 2));
        drawDome(82, 17, 22, 18);
        fill(OUTLINE, rectangle(cab - 21, 20, 6, 14));
        fill(BRASS, rectangle(cab - 19.7, 21.3, 3.4, 12));

        // the boiler with brass bands, and the riveted smoke box at its front
        drawCylinder(18, 31, cab - 8, 36, color, 6);
        drawCylinder(16, 30, 32, 38, METAL, 5);
        fill(BRASS, rectangle(51, 32, 2.6, 34));
        fill(BRASS, rectangle(100, 32, 2.6, 34));
        for (double y = 35; y < 66; y += 5) {
            fill(shade(METAL, 0.4), circle(45, y, 0.9));
            fill(shade(METAL, 0.4), circle(19.5, y, 0.9));
        }

        drawCab(color, cab);
        drawEngineWheels(color);
    }

    private void drawCab(Color color, double cab) {
        double width = ENGINE_END - cab;
        fill(OUTLINE, rectangle(cab, 14, width - 6, 54));
        fill(vertical(16, shade(color, 0.15), 66, shade(color, -0.25)), rectangle(cab + 2, 16, width - 10, 50));
        line(BRASS, 1.1, rectangle(cab + 5, 47, width - 16, 16));
        drawWindow(cab + 8, 22, width - 22, 18);
        fill(OUTLINE, rounded(cab - 5, 8, width + 4, 8, 5));
        fill(shade(color, -0.4), rounded(cab - 3.4, 9.6, width + 0.8, 4.8, 3));
    }

    /** Draws a small wheel at the front, three driving wheels with their rods, and a wheel below the cab. */
    private void drawEngineWheels(Color color) {
        // The frame reaches down behind the driving wheels and the wheel below the cab to their axles.
        fill(OUTLINE, rectangle(40, 74, 168, 10));
        fill(shade(color, -0.45), rectangle(41.5, 74, 165, 8.5));
        for (double x : new double[] {54, 92, 130}) {
            drawDrivingWheel(x, 83, 16.5, shade(color, -0.05));
        }
        drawSmallWheel(24, SMALL_AXLE, SMALL_WHEEL);
        drawAxleGuard(24, 74, SMALL_AXLE, color);
        drawSmallWheel(182, 86, 13.5);
        drawAxleGuard(182, 74, 86, color);
        // the cylinder and the rods
        fill(OUTLINE, rectangle(14, 68, 25, 14));
        fill(shade(color, 0.1), rectangle(15.5, 69.5, 22, 11));
        line(OUTLINE, 5.5, new Line2D.Double(54, 88, 130, 88));
        line(STEEL, 3, new Line2D.Double(54, 88, 130, 88));
        line(STEEL, 3, new Line2D.Double(39, 76, 92, 88));
    }

    /** Draws a tender full of coal. */
    private void drawTender(Color color, double left, double right) {
        double length = right - left;
        fill(OUTLINE, rectangle(left - 14, 69, length + 20, 4));
        for (int i = 0; i < 7; i++) {
            double x = left + 14 + i * (length - 28) / 6;
            double radius = 7 + (i * 5) % 4;
            fill(OUTLINE, circle(x, 34, radius));
            fill(COAL, circle(x, 34, radius - 1.5));
        }
        drawPanel(left, 36, length, 37, color, 3);
        line(BRASS, 1.3, rounded(left + 6, 42, length - 12, 24, 5));
        fill(OUTLINE, rectangle(left - 2, 71, length + 4, 6));
        fill(shade(color, -0.3), rectangle(left - 0.5, 72.4, length + 1, 3));
        for (int i = 0; i < 4; i++) {
            double x = left + length * (i + 0.5) / 4;
            drawSmallWheel(x, 89, 10.5);
            drawAxleGuard(x, 75, 89, color);
        }
    }

    // Wagons

    /** A closed wagon of upright planks, with a sliding door. */
    private void drawBoxcar(Color color) {
        drawRunningGear();
        double top = 26;
        drawPanel(LEFT, top, LENGTH, 48, color, 1);
        Color gap = shade(color, -0.3);
        for (double x = LEFT + 7; x < RIGHT - 3; x += 7) {
            fill(gap, rectangle(x, top + 2, 1, 44));
            fill(shade(color, 0.3), rectangle(x + 1, top + 2, 0.7, 44));
        }
        // the door with its braces
        fill(OUTLINE, rectangle(76, top, 48, 48));
        fill(shade(color, 0.12), rectangle(78, top + 2, 44, 44));
        line(gap, 2.6, new Line2D.Double(81, top + 5, 119, 69));
        line(gap, 2.6, new Line2D.Double(119, top + 5, 81, 69));
        line(gap, 2.6, rectangle(80, top + 4, 40, 40));
        drawRivets(LEFT + 3.5, top + 6, 70, color);
        drawRivets(RIGHT - 3.5, top + 6, 70, color);
        drawRoof(top - 5, shade(color, -0.4));
    }

    /** An open hopper, with the grain just visible above its edge. */
    private void drawHopper() {
        drawRunningGear();
        Color color = TrainColors.GRAIN_WAGON;
        fill(OUTLINE, polygon(LEFT, 26, RIGHT, 26, RIGHT, 58, RIGHT - 26, 76, LEFT + 26, 76, LEFT, 58));
        fill(vertical(28, shade(color, 0.2), 74, shade(color, -0.25)), polygon(LEFT + 2, 28, RIGHT - 2, 28,
                RIGHT - 2, 57, RIGHT - 26.6, 74, LEFT + 26.6, 74, LEFT + 2, 57));
        fill(shade(color, -0.4), rectangle(LEFT + 2, 57, LENGTH - 4, 1.4));
        fill(TrainColors.GRAIN, rectangle(LEFT + 5, 23, LENGTH - 10, 3.5));
        for (int i = 1; i < 6; i++) {
            double x = LEFT + i * LENGTH / 6;
            fill(shade(color, -0.5), rectangle(x - 1.7, 27, 3.4, 30));
            drawRivets(x, 32, 55, color);
        }
    }

    /** A wagon of slats, with the cattle visible between them. */
    private void drawStockCar() {
        drawRunningGear();
        Color color = TrainColors.LIVESTOCK;
        Color cattle = new Color(0x9a4a1c);
        fill(OUTLINE, rectangle(LEFT, 28, LENGTH, 46));
        fill(new Color(0x4a1c08), rectangle(LEFT + 2, 30, LENGTH - 4, 42));
        for (double x = LEFT + 12; x < RIGHT - 28; x += 34) {
            fill(cattle, rounded(x, 43, 24, 16, 8));
            fill(shade(cattle, 0.15), rounded(x - 6, 38, 11, 9, 5));
        }
        for (double y : new double[] {30, 41, 52, 63}) {
            fill(shade(color, -0.55), rectangle(LEFT + 2, y, LENGTH - 4, 6.4));
            fill(color, rectangle(LEFT + 2, y, LENGTH - 4, 5.2));
            fill(shade(color, 0.45), rectangle(LEFT + 2, y, LENGTH - 4, 1.2));
        }
        for (int i = 0; i <= 4; i++) {
            double x = LEFT + i * (LENGTH - 6) / 4;
            fill(OUTLINE, rectangle(x, 28, 6, 46));
            fill(shade(color, -0.12), rectangle(x + 1.3, 29.5, 3.4, 43));
        }
        drawRoof(22, shade(color, -0.35));
    }

    /** A coach with a row of windows. */
    private void drawPassengerCoach() {
        drawCoachBody(TrainColors.PASSENGERS);
        for (double x = LEFT + 25; x < RIGHT - 35; x += 22) {
            drawWindow(x, 35, 15, 16);
        }
        drawCoachEnds(TrainColors.PASSENGERS);
    }

    /** A coach with a wide door for the mail in the middle. */
    private void drawMailCoach() {
        Color color = TrainColors.MAIL;
        drawCoachBody(color);
        drawWindow(LEFT + 26, 35, 15, 16);
        drawWindow(RIGHT - 41, 35, 15, 16);
        fill(OUTLINE, rectangle(80, 32, 40, 42));
        fill(color, rectangle(82, 34, 36, 38));
        fill(shade(color, -0.4), rectangle(99.3, 34, 1.5, 38));
        drawCoachEnds(color);
    }

    /** Draws a coach without its windows, doors, and roof: light above and in its color below. */
    private void drawCoachBody(Color color) {
        drawRunningGear();
        Color light = TrainColors.COACH_ROOF;
        drawPanel(LEFT, 27, LENGTH, 47, color, 3);
        fill(light, rectangle(LEFT + 2, 32, LENGTH - 4, 22));
        fill(shade(light, -0.18), rectangle(LEFT + 2, 32, LENGTH - 4, 2));
        fill(BRASS, rectangle(LEFT + 2, 54, LENGTH - 4, 1.5));
    }

    /** Draws the doors at both ends of a coach, and the roof with its ventilators. */
    private void drawCoachEnds(Color color) {
        for (double x : new double[] {LEFT + 4, RIGHT - 18}) {
            fill(OUTLINE, rectangle(x, 33, 14, 40));
            fill(shade(color, -0.1), rectangle(x + 1.5, 34.5, 11, 37));
            drawWindow(x + 3, 37, 8, 13);
        }
        fill(OUTLINE, rounded(LEFT - 3, 20, LENGTH + 6, 10, 9));
        fill(shade(TrainColors.COACH_ROOF, -0.1), rounded(LEFT - 1.4, 21.5, LENGTH + 2.8, 6.6, 6));
        fill(Color.WHITE, rectangle(LEFT + 4, 22.6, LENGTH - 8, 1.4));
        for (double x = 40; x < 170; x += 38) {
            fill(OUTLINE, rectangle(x, 16.5, 10, 5));
            fill(new Color(0x9a9aa2), rectangle(x + 1.3, 17.8, 7.4, 3.6));
        }
    }

    /** A tank on supports, with a filler dome and a ladder. */
    private void drawTank(Color color) {
        drawRunningGear();
        for (double x : new double[] {40, 100, 160}) {
            fill(shade(color, -0.5), polygon(x - 12, 76, x + 12, 76, x + 8, 64, x - 8, 64));
        }
        fill(OUTLINE, rounded(88, 18, 24, 16, 6));
        fill(shade(color, 0.1), rounded(89.6, 19.6, 20.8, 12, 4));
        fill(OUTLINE, rectangle(85, 16, 30, 4));
        drawCylinder(LEFT, 27, LENGTH, 44, color, 22);
        // the bands around the tank and the riveted seams
        fill(shade(color, -0.6), rectangle(48, 28, 3, 42));
        fill(shade(color, -0.6), rectangle(149, 28, 3, 42));
        for (double x : new double[] {82, 117}) {
            fill(shade(color, -0.45), rectangle(x, 28, 1, 42));
            for (double y = 32; y < 69; y += 5) {
                fill(shade(color, -0.6), circle(x + 3, y, 0.9));
            }
        }
        line(METAL, 1.6, new Line2D.Double(95, 34, 95, 75));
        line(METAL, 1.6, new Line2D.Double(105, 34, 105, 75));
        for (double y = 38; y < 75; y += 6) {
            line(METAL, 1.6, new Line2D.Double(95, y, 105, y));
        }
    }

    /** A flat wagon with low sides, loaded with crates. */
    private void drawCrates(Color color) {
        drawRunningGear();
        drawCrate(LEFT + 12, 40, 30, 26);
        drawCrate(LEFT + 46, 33, 36, 33);
        drawCrate(LEFT + 86, 45, 24, 21);
        drawCrate(LEFT + 114, 36, 40, 30);
        drawCrate(LEFT + 52, 21, 24, 13);
        drawPanel(LEFT, 60, LENGTH, 15, color, 1);
        fill(shade(color, -0.4), rectangle(LEFT + 2, 66.6, LENGTH - 4, 1.4));
        for (int i = 1; i < 6; i++) {
            fill(shade(color, -0.6), rectangle(LEFT + i * LENGTH / 6 - 1.2, 61.5, 2.4, 12));
        }
    }

    private void drawCrate(double x, double y, double width, double height) {
        Color color = TrainColors.CRATE;
        fill(OUTLINE, rectangle(x, y, width, height));
        fill(color, rectangle(x + 1.5, y + 1.5, width - 3, height - 3));
        for (double gap = y + 6; gap < y + height - 2; gap += 5) {
            fill(shade(color, -0.35), rectangle(x + 1.5, gap, width - 3, 0.9));
        }
        fill(shade(color, 0.2), rectangle(x + 1.5, y + 1.5, 3.4, height - 3));
        fill(shade(color, 0.2), rectangle(x + width - 4.9, y + 1.5, 3.4, height - 3));
        fill(shade(color, 0.35), rectangle(x + 1.5, y + 1.5, width - 3, 1.2));
    }

    /** A flat wagon with a stack of boards between stakes. */
    private void drawTimber() {
        drawRunningGear();
        Color color = TrainColors.WOOD;
        fill(OUTLINE, rectangle(LEFT + 2, 33, LENGTH - 4, 42));
        for (int i = 0; i < 5; i++) {
            double y = 34.5 + i * 8;
            fill(shade(color, i % 2 == 0 ? 0 : -0.1), rectangle(LEFT + 3.5, y, LENGTH - 7, 7));
            fill(shade(color, 0.35), rectangle(LEFT + 3.5, y, LENGTH - 7, 1.3));
            // a line of the grain, elsewhere on each board
            fill(shade(color, -0.25), rectangle(LEFT + 20 + i * 27 % 90, y + 3.6, 34, 0.8));
        }
        for (double x : new double[] {25, 73, 121, 169}) {
            fill(TrainColors.WOOD_STRAP, rectangle(x, 29, 5, 47));
            fill(new Color(0x6a5238), rectangle(x + 1.2, 30, 1.2, 40));
        }
    }

    // Parts

    /** Draws the couplings, the frame, and the wheels of a wagon. */
    private void drawRunningGear() {
        fill(OUTLINE, rectangle(2, 76, 196, 3));
        fill(OUTLINE, rectangle(1, 73, 3, 9));
        fill(OUTLINE, rectangle(196, 73, 3, 9));
        for (double x : new double[] {45, 155}) {
            fill(METAL, polygon(x - 24, 79, x + 24, 79, x + 18, 87, x - 18, 87));
            drawSmallWheel(x - 14, SMALL_AXLE, SMALL_WHEEL);
            drawSmallWheel(x + 14, SMALL_AXLE, SMALL_WHEEL);
            fill(shade(METAL, 0.35), rectangle(x - 20, 84, 40, 2));
        }
        fill(OUTLINE, rectangle(LEFT - 2, 73, LENGTH + 4, 6));
        fill(METAL, rectangle(LEFT - 1, 74, LENGTH + 2, 4));
    }

    private void drawSmallWheel(double x, double y, double radius) {
        fill(OUTLINE, circle(x, y, radius));
        fill(TYRE, circle(x, y, radius - 2.5));
        fill(WHEEL, circle(x, y, radius - 4));
        fill(OUTLINE, circle(x, y, 2));
    }

    /** Draws a large wheel with spokes, between which the background is visible. */
    private void drawDrivingWheel(double x, double y, double radius, Color color) {
        fill(OUTLINE, ring(x, y, radius, radius - 4));
        fill(color, ring(x, y, radius - 1, radius - 2.6));
        int spokes = 10;
        for (int i = 0; i < spokes; i++) {
            double angle = 2 * Math.PI * (i + 0.5) / spokes;
            line(color, 1.7, new Line2D.Double(x, y, x + (radius - 2) * Math.cos(angle),
                    y + (radius - 2) * Math.sin(angle)));
        }
        fill(OUTLINE, circle(x, y, 3.2));
        fill(shade(color, 0.35), circle(x, y, 1.6));
    }

    /** Draws the part that holds the axle of a small wheel to the frame. */
    private void drawAxleGuard(double x, double top, double axle, Color color) {
        fill(OUTLINE, polygon(x - 9, top, x + 9, top, x + 4.5, axle + 4, x - 4.5, axle + 4));
        fill(shade(color, -0.2), polygon(x - 7, top, x + 7, top, x + 3.2, axle + 2.7, x - 3.2, axle + 2.7));
        fill(OUTLINE, circle(x, axle, 2.2));
        fill(STEEL, circle(x, axle, 1.2));
    }

    /** Draws a flat side with an outline, lighter at the top. */
    private void drawPanel(double x, double y, double width, double height, Color color, double rounding) {
        fill(OUTLINE, rounded(x, y, width, height, rounding));
        fill(vertical(y, shade(color, 0.18), y + height, shade(color, -0.22)),
                rounded(x + 1.5, y + 1.5, width - 3, height - 3, rounding));
    }

    private void drawRoof(double y, Color color) {
        fill(OUTLINE, rounded(LEFT - 3, y, LENGTH + 6, 8, 5));
        fill(color, rounded(LEFT - 1, y + 1.6, LENGTH + 2, 4.8, 3));
    }

    private void drawRivets(double x, double from, double to, Color color) {
        for (double y = from; y <= to; y += 7) {
            fill(shade(color, -0.6), circle(x, y, 1));
        }
    }

    /** Draws a window with a reflection. */
    private void drawWindow(double x, double y, double width, double height) {
        fill(OUTLINE, rectangle(x - 1, y - 1, width + 2, height + 2));
        fill(GLASS, rectangle(x, y, width, height));
        fill(shade(GLASS, 0.35), polygon(x, y + height * 0.6, x, y, x + width * 0.7, y));
    }

    private void drawDome(double x, double y, double width, double height) {
        Shape visible = rectangle(x - width, y, 2 * width, height);
        fill(OUTLINE, intersection(rounded(x - width / 2, y, width, height * 1.6, width), visible));
        visible = rectangle(x - width, y, 2 * width, height - 1);
        fill(BRASS, intersection(rounded(x - width / 2 + 1.6, y + 1.6, width - 3.2, height * 1.6, width - 3), visible));
        fill(shade(BRASS, 0.6), new Ellipse2D.Double(x - width * 0.25, y + 4, width * 0.2, height * 0.45));
    }

    /** Draws a lying cylinder, such as a boiler or a tank, with its highlight. */
    private void drawCylinder(double x, double y, double width, double height, Color color, double rounding) {
        fill(OUTLINE, rounded(x, y, width, height, rounding));
        fill(new LinearGradientPaint(0, (float) y, 0, (float) (y + height), new float[] {0, 0.25f, 0.6f, 1},
                new Color[] {shade(color, -0.05), shade(color, 0.55), shade(color, -0.1), shade(color, -0.6)}),
                rounded(x + 1.5, y + 1.5, width - 3, height - 3, rounding));
    }

    private void drawUprightCylinder(double x, double y, double width, double height, Color color) {
        fill(OUTLINE, rectangle(x, y, width, height));
        fill(new LinearGradientPaint((float) x, 0, (float) (x + width), 0, new float[] {0, 0.3f, 0.65f, 1},
                new Color[] {shade(color, -0.2), shade(color, 0.5), shade(color, -0.1), shade(color, -0.55)}),
                rectangle(x + 1.4, y + 1.4, width - 2.8, height - 2.8));
    }

    private void fill(Paint paint, Shape shape) {
        g.setPaint(paint);
        g.fill(shape);
    }

    private void line(Color color, double width, Shape shape) {
        g.setPaint(color);
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
    }

    /** Returns a paint that changes from the top to the bottom. */
    private static Paint vertical(double top, Color topColor, double bottom, Color bottomColor) {
        return new GradientPaint(0, (float) top, topColor, 0, (float) bottom, bottomColor);
    }

    private static Shape rectangle(double x, double y, double width, double height) {
        return new Rectangle2D.Double(x, y, width, height);
    }

    private static Shape rounded(double x, double y, double width, double height, double rounding) {
        return new RoundRectangle2D.Double(x, y, width, height, rounding, rounding);
    }

    private static Shape circle(double x, double y, double radius) {
        return new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius);
    }

    private static Shape ring(double x, double y, double outer, double inner) {
        Area ring = new Area(circle(x, y, outer));
        ring.subtract(new Area(circle(x, y, inner)));
        return ring;
    }

    private static Shape intersection(Shape first, Shape second) {
        Area area = new Area(first);
        area.intersect(new Area(second));
        return area;
    }

    /** Returns a polygon from the x and y coordinates of its corners, in turn. */
    private static Shape polygon(double... coordinates) {
        Path2D path = new Path2D.Double();
        path.moveTo(coordinates[0], coordinates[1]);
        for (int i = 2; i < coordinates.length; i += 2) {
            path.lineTo(coordinates[i], coordinates[i + 1]);
        }
        path.closePath();
        return path;
    }
}
