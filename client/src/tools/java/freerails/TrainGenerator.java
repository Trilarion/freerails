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
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Draws the engines and wagons as seen from above, in the colors of their side views. The images of
 * a vehicle for the eight directions are side by side in one strip. They have the size of the
 * game's tiles, so they are not scaled on the map.
 *
 * <p>A vehicle is drawn around the origin with its front towards positive x and then turned. The
 * light always comes from the upper left of the map, as for the track tiles.
 */
final class TrainGenerator {

    /** Draws a vehicle that is turned already. */
    @FunctionalInterface
    private interface Drawing {
        void draw(TrainGenerator generator);
    }

    /** The vehicles: their file names and drawings. */
    private enum Vehicle {
        GRASSHOPPER("Grasshopper", TrainGenerator::drawGrasshopper),
        NORRIS("Norris", TrainGenerator::drawNorris),
        COFFEE("Coffee", t -> t.drawBoxcar(new Color(0xb01010))),
        FOOD("Food", t -> t.drawBoxcar(new Color(0xf7e02c))),
        SUGAR("Sugar", t -> t.drawBoxcar(new Color(0x5c5858))),
        GRAIN("Grain", TrainGenerator::drawHopper),
        LIVESTOCK("Livestock", TrainGenerator::drawStockCar),
        MAIL("Mail", t -> t.drawCoach(new Color(0xe01818), false)),
        PASSENGERS("Passengers", t -> t.drawCoach(new Color(0x2030c8), true)),
        OIL("Oil", t -> t.drawTank(new Color(0x55565c))),
        PETROLEUM("Petroleum", t -> t.drawTank(new Color(0xd98a8a))),
        EXPORT_GOODS("Export_Goods", t -> t.drawCrates(new Color(0xb01010))),
        MFG_GOODS("Mfg._Goods", t -> t.drawCrates(new Color(0xf7e02c))),
        WOOD("Wood", TrainGenerator::drawTimber);

        private final String fileName;
        private final Drawing drawing;

        Vehicle(String name, Drawing drawing) {
            this.fileName = name + ".png";
            this.drawing = drawing;
        }
    }

    private static final int DIRECTIONS = 8;

    /** Edge length of the area a vehicle is drawn in, which is then scaled to the tile size. */
    private static final double DRAWING_SIZE = 48;

    /** Vehicles are drawn this many times larger and then shrunk with averaging, for smooth edges. */
    private static final int SUPERSAMPLING = 8;

    private static final double SHADOW_OFFSET = 1.25;
    private static final Color SHADOW = new Color(0, 0, 0, 90);

    /** Half the length and half the width of a vehicle, with its outline. */
    private static final double HALF_LENGTH = 16;
    private static final double HALF_WIDTH = 8;

    private static final Color OUTLINE = new Color(0x1c1a1a);
    private static final Color METAL = new Color(0x3a3a3e);
    private static final Color BRASS = new Color(0xe0b040);
    private static final Color BUFFER_BEAM = new Color(0xc02818);

    private final Graphics2D g;

    /** How much the light comes from the side of positive y, from -1 to 1. */
    private final double sideLight;

    /** How much the light comes from the front, from -1 to 1. */
    private final double frontLight;

    private TrainGenerator(Graphics2D g, double angle) {
        this.g = g;
        double toLight = Math.toRadians(225) - angle;
        frontLight = Math.cos(toLight);
        sideLight = Math.sin(toLight);
    }

    /**
     * Draws the vehicles and writes them.
     *
     * @param args the output directory
     * @throws IOException if an image cannot be written
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: TrainGenerator <output directory>");
        }
        Path directory = Files.createDirectories(Path.of(args[0]));
        int size = TileSetMetadata.loadDefault().tilePixelSize();
        for (Vehicle vehicle : Vehicle.values()) {
            ImageIO.write(drawStrip(vehicle, size), "png", directory.resolve(vehicle.fileName).toFile());
        }
    }

    /**
     * Draws a vehicle in all directions.
     *
     * @param vehicle the vehicle
     * @param size the edge length of a tile in pixels
     * @return the strip of images
     */
    private static BufferedImage drawStrip(Vehicle vehicle, int size) {
        BufferedImage strip = new BufferedImage(DIRECTIONS * size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = strip.createGraphics();
        for (int direction = 0; direction < DIRECTIONS; direction++) {
            g.drawImage(draw(vehicle, direction, size), direction * size, 0, null);
        }
        g.dispose();
        return strip;
    }

    private static BufferedImage draw(Vehicle vehicle, int direction, int size) {
        int largeSize = size * SUPERSAMPLING;
        double scale = largeSize / DRAWING_SIZE;
        // The game looks an image up by the direction from the front of the vehicle to its rear,
        // which starts at north and goes clockwise: the first image heads south.
        double angle = Math.toRadians(90 + 45 * direction);

        BufferedImage turned = new BufferedImage(largeSize, largeSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = turned.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(scale, scale);
        g.translate(DRAWING_SIZE / 2, DRAWING_SIZE / 2);
        g.rotate(angle);
        vehicle.drawing.draw(new TrainGenerator(g, angle));
        g.dispose();

        int offset = (int) Math.round(SHADOW_OFFSET * scale);
        BufferedImage large = new BufferedImage(largeSize, largeSize, BufferedImage.TYPE_INT_ARGB);
        g = large.createGraphics();
        g.drawImage(silhouette(turned), offset, offset, null);
        g.drawImage(turned, 0, 0, null);
        g.dispose();
        return TrackTilesGenerator.downsample(large, SUPERSAMPLING);
    }

    /** Returns the shadow of an image, at the same place as the image. */
    private static BufferedImage silhouette(BufferedImage image) {
        BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(SHADOW);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.dispose();
        return result;
    }

    // Engines

    /** A tank engine: a boiler with chimney and dome, and a large cab roof. */
    private void drawGrasshopper() {
        Color green = new Color(0x1f8a2a);
        drawFrame(-HALF_LENGTH, HALF_LENGTH, 6.5, shade(green, -0.45));
        drawEngine(green, -5, 15);
        drawRoof(-15.5, -4, 8, green);
    }

    /** An engine with a tender full of coal. */
    private void drawNorris() {
        Color black = new Color(0x55585f);
        // the tender
        drawCoupling();
        drawFrame(-HALF_LENGTH, -6.5, 7, black);
        fill(new Color(0x18181a), rectangle(-14, -5, 5.8, 10));
        Color coal = new Color(0x4a4a50);
        fill(coal, circle(-12.2, -2.8, 1.2));
        fill(coal, circle(-10, 0.2, 1.4));
        fill(coal, circle(-12.3, 2.7, 1.3));
        // the engine
        drawFrame(-5, HALF_LENGTH, 6, shade(black, -0.4));
        drawEngine(black, 1, 15);
        drawRoof(-5, 2, 7.5, black);
    }

    private void drawEngine(Color color, double rear, double front) {
        fill(BUFFER_BEAM, rectangle(14, -5.5, 1.5, 11));
        drawCylinder(rear, front - 0.5, 4.5, 2, color);
        // the dark smoke box at the front of the boiler, and a brass band behind it
        drawCylinder(front - 5.5, front - 0.5, 4.5, 2, METAL);
        fill(BRASS, rectangle(front - 6.5, -4.4, 1, 8.8));
        fill(OUTLINE, circle(front - 3.2, 0, 2.5));
        fill(new Color(0x85858c), circle(front - 3.2, 0, 1.7));
        fill(Color.BLACK, circle(front - 3.2, 0, 1));
        double dome = front - 9;
        fill(shade(BRASS, -0.5), circle(dome, 0, 2.1));
        fill(BRASS, circle(dome + 0.4 * frontLight, 0.4 * sideLight, 1.5));
    }

    /** Draws a cab roof with an outline. */
    private void drawRoof(double rear, double front, double halfWidth, Color color) {
        fill(OUTLINE, rounded(rear, -halfWidth, front - rear, 2 * halfWidth, 2));
        drawCylinder(rear + 1, front - 1, halfWidth - 1, 1, color);
    }

    // Wagons

    /** A roof of planks with a walkway along the ridge. */
    private void drawBoxcar(Color color) {
        drawCoupling();
        drawFrame(-HALF_LENGTH, HALF_LENGTH, HALF_WIDTH, color);
        drawGable(color);
        for (double x = -10; x <= 10; x += 5) {
            fill(shade(color, -0.28), rectangle(x - 0.4, -7, 0.8, 14));
        }
        fill(shade(color, -0.5), rectangle(-15, -1.6, 30, 3.2));
        fill(shade(color, 0.3), rectangle(-15, -0.9, 30, 1.8));
    }

    /** A hopper with three loading hatches, which show the grain. */
    private void drawHopper() {
        Color color = new Color(0xc8606a);
        drawCoupling();
        drawFrame(-HALF_LENGTH, HALF_LENGTH, HALF_WIDTH, color);
        drawGable(color);
        for (double x : new double[] {-9.5, 0, 9.5}) {
            fill(shade(color, -0.6), rounded(x - 3.6, -4, 7.2, 8, 1.5));
            fill(new Color(0xf0c8a8), rounded(x - 2.7, -3.1, 5.4, 6.2, 1));
        }
    }

    /** A roof of slats with gaps between them. */
    private void drawStockCar() {
        Color color = new Color(0xd8cc30);
        drawCoupling();
        drawFrame(-HALF_LENGTH, HALF_LENGTH, HALF_WIDTH, color);
        for (double y : new double[] {-4.5, -1, 2.5}) {
            fill(new Color(0x6a2408), rectangle(-13.5, y, 27, 2));
        }
        for (double x : new double[] {-5.2, 4}) {
            fill(color, rectangle(x, -7, 1.2, 14));
        }
    }

    /** A light, round roof between sides in the color of the coach. */
    private void drawCoach(Color color, boolean passengers) {
        drawCoupling();
        drawFrame(-HALF_LENGTH, HALF_LENGTH, HALF_WIDTH, color);
        drawCylinder(-15, 15, 4.8, 1.5, new Color(0xe8e8ea));
        if (passengers) {
            for (double x = -10.5; x <= 10.5; x += 7) {
                fill(new Color(0x707078), rounded(x - 1.5, -1.2, 3, 2.4, 1));
            }
        } else {
            // a band across the roof tells the mail from the passengers
            fill(color, rectangle(-2, -4.8, 4, 9.6));
            fill(new Color(0x707078), rounded(-10.5, -1.2, 3, 2.4, 1));
            fill(new Color(0x707078), rounded(7.5, -1.2, 3, 2.4, 1));
        }
    }

    /** A tank with bands around it and a filler dome. */
    private void drawTank(Color color) {
        drawCoupling();
        fill(OUTLINE, rounded(-HALF_LENGTH, -HALF_WIDTH, 2 * HALF_LENGTH, 2 * HALF_WIDTH, 11));
        drawCylinder(-15, 15, HALF_WIDTH - 1, 9, color);
        fill(shade(color, -0.45), rectangle(-8.5, -7, 1, 14));
        fill(shade(color, -0.45), rectangle(7.5, -7, 1, 14));
        fill(shade(color, -0.6), circle(0, 0, 3.3));
        fill(shade(color, 0.15), circle(0, 0, 2.4));
        fill(shade(color, 0.5), circle(0.8 * frontLight, 0.8 * sideLight, 1));
    }

    /** A flat wagon with crates. */
    private void drawCrates(Color color) {
        drawCoupling();
        drawFrame(-HALF_LENGTH, HALF_LENGTH, HALF_WIDTH, color);
        fill(new Color(0x4a3a1c), rectangle(-13.2, -5.2, 26.4, 10.4));
        drawCrate(-12, -4.2, 7, 8.4, new Color(0x8a6a2c));
        drawCrate(-3.8, -4.4, 8.6, 5.2, new Color(0xb98a3c));
        drawCrate(-2.5, 1.6, 5, 3, new Color(0x8a6a2c));
        drawCrate(6.2, -3.6, 6, 7, new Color(0xd09a3c));
    }

    private void drawCrate(double x, double y, double length, double width, Color color) {
        fill(shade(color, -0.55), rectangle(x, y, length, width));
        fill(shade(color, 0.15), rectangle(x + 0.7, y + 0.7, length - 1.4, width - 1.4));
        fill(shade(color, -0.2), rectangle(x + length / 2 - 0.5, y + 0.7, 1, width - 1.4));
    }

    /** Boards along the wagon, held by straps. */
    private void drawTimber() {
        Color color = new Color(0xeea24c);
        drawCoupling();
        drawFrame(-HALF_LENGTH, HALF_LENGTH, HALF_WIDTH, color);
        for (double y : new double[] {-4.2, -1.4, 1.4, 4.2}) {
            fill(shade(color, -0.35), rectangle(-15, y - 0.4, 30, 0.8));
        }
        for (double x : new double[] {-12, -4, 4, 12}) {
            fill(new Color(0x2c2018), rectangle(x - 1, -7, 2, 14));
        }
    }

    // Parts

    private void drawCoupling() {
        fill(OUTLINE, rectangle(-HALF_LENGTH - 1.5, -1, 2 * HALF_LENGTH + 3, 2));
    }

    /** Draws a body with an outline, and edges that are light or dark depending on the light. */
    private void drawFrame(double rear, double front, double halfWidth, Color color) {
        fill(OUTLINE, rounded(rear, -halfWidth, front - rear, 2 * halfWidth, 2));
        double x = rear + 1;
        double y = -halfWidth + 1;
        double length = front - rear - 2;
        double width = 2 * halfWidth - 2;
        fill(color, rectangle(x, y, length, width));
        fill(shade(color, -0.3 * sideLight), rectangle(x, y, length, 1));
        fill(shade(color, 0.3 * sideLight), rectangle(x, y + width - 1, length, 1));
        fill(shade(color, -0.3 * frontLight), rectangle(x, y, 1, width));
        fill(shade(color, 0.3 * frontLight), rectangle(x + length - 1, y, 1, width));
    }

    /** Draws the two sides of a roof with a ridge, the size of a wagon. */
    private void drawGable(Color color) {
        fill(shade(color, -0.2 * sideLight), rectangle(-15, -7, 30, 7));
        fill(shade(color, 0.2 * sideLight), rectangle(-15, 0, 30, 7));
    }

    /** Draws a shape that is curved across the vehicle, such as a boiler, with its highlight. */
    private void drawCylinder(double rear, double front, double halfWidth, double rounding, Color color) {
        int steps = 16;
        float[] fractions = new float[steps + 1];
        Color[] colors = new Color[steps + 1];
        for (int i = 0; i <= steps; i++) {
            fractions[i] = i / (float) steps;
            double across = 2.0 * i / steps - 1;
            double up = Math.sqrt(1 - across * across);
            // The light comes from above as much as from the side.
            double light = Math.max(0, (across * sideLight + up) * Math.sqrt(0.5));
            colors[i] = shade(color, 0.95 * light - 0.55 + 0.25 * Math.pow(light, 12));
        }
        g.setPaint(new LinearGradientPaint(0, (float) -halfWidth, 0, (float) halfWidth, fractions, colors));
        g.fill(rounded(rear, -halfWidth, front - rear, 2 * halfWidth, rounding));
    }

    private void fill(Color color, Shape shape) {
        g.setColor(color);
        g.fill(shape);
    }

    /** Mixes a color with white for a positive amount, up to 1, or with black for a negative one. */
    private static Color shade(Color color, double amount) {
        int target = amount > 0 ? 255 : 0;
        double part = Math.min(1, Math.abs(amount));
        return new Color(mix(color.getRed(), target, part), mix(color.getGreen(), target, part),
                mix(color.getBlue(), target, part));
    }

    private static int mix(int from, int to, double part) {
        return (int) Math.round(from + (to - from) * part);
    }

    private static Shape rectangle(double x, double y, double length, double width) {
        return new Rectangle2D.Double(x, y, length, width);
    }

    private static Shape rounded(double x, double y, double length, double width, double rounding) {
        return new RoundRectangle2D.Double(x, y, length, width, rounding, rounding);
    }

    private static Shape circle(double x, double y, double radius) {
        return new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius);
    }
}
