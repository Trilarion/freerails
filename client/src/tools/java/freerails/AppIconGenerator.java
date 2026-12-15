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
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the application icon, a cream locomotive on a green rounded square, after the side view of
 * the Grasshopper engine in the game's graphics.
 *
 * <p>It writes the sizes the windows use as PNG files to one directory, and the icons of the native
 * packages to another: {@code FreeRails.ico} for Windows, {@code FreeRails.icns} for macOS, and
 * {@code FreeRails.png} for Linux.
 */
final class AppIconGenerator {

    /** The sizes of the window icons and of the Windows icon, in pixels. */
    private static final int[] WINDOW_SIZES = {16, 24, 32, 48, 64, 128, 256};

    /** Up to this size only the front of the locomotive is drawn, as the whole one gets too small. */
    private static final int MAX_FRONT_SIZE = 32;

    /** Edge length of the area the icon is drawn in, which is then scaled to the size wanted. */
    private static final double DRAWING_SIZE = 256;

    /** Icons are drawn this many times larger and then shrunk with averaging, for smooth edges. */
    private static final int SUPERSAMPLING = 8;

    /** The part of the area that the square covers on macOS, where icons keep a margin. */
    private static final double MAC_SCALE = 824.0 / 1024;

    private static final Color GREEN_TOP = new Color(0x2c8a3c);
    private static final Color GREEN_BOTTOM = new Color(0x0b4d19);
    private static final Color CREAM = new Color(0xf8efd6);

    private AppIconGenerator() {}

    /**
     * Draws the icons and writes them.
     *
     * @param args the directory of the window icons and the directory of the package icons
     * @throws IOException if an icon cannot be written
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: AppIconGenerator <window icons> <package icons>");
        }
        Path windowIcons = Files.createDirectories(Path.of(args[0]));
        Path packageIcons = Files.createDirectories(Path.of(args[1]));

        Map<Integer, byte[]> images = new LinkedHashMap<>();
        for (int size : WINDOW_SIZES) {
            byte[] png = png(draw(size, 1));
            images.put(size, png);
            Files.write(windowIcons.resolve("app_icon_" + size + ".png"), png);
        }
        Files.write(packageIcons.resolve("FreeRails.ico"), ico(images));
        Files.write(packageIcons.resolve("FreeRails.icns"), icons());
        Files.write(packageIcons.resolve("FreeRails.png"), png(draw(512, 1)));
    }

    /**
     * Draws the icon.
     *
     * @param size the edge length in pixels
     * @param scale the part of the image the square covers
     * @return the icon
     */
    private static BufferedImage draw(int size, double scale) {
        int largeSize = size * SUPERSAMPLING;
        BufferedImage large = new BufferedImage(largeSize, largeSize, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = large.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(largeSize / DRAWING_SIZE, largeSize / DRAWING_SIZE);
        g.translate(DRAWING_SIZE * (1 - scale) / 2, DRAWING_SIZE * (1 - scale) / 2);
        g.scale(scale, scale);

        boolean frontOnly = size <= MAX_FRONT_SIZE;
        double margin = frontOnly ? 0 : 6;
        double edge = DRAWING_SIZE - 2 * margin;
        Area square = new Area(new RoundRectangle2D.Double(margin, margin, edge, edge, 104, 104));
        g.setPaint(new GradientPaint(0, 0, GREEN_TOP, 0, (float) DRAWING_SIZE, GREEN_BOTTOM));
        g.fill(square);

        Area locomotive = frontOnly ? locomotiveFront() : locomotive();
        locomotive.intersect(square);
        g.setPaint(CREAM);
        g.fill(locomotive);
        g.dispose();
        return shrink(large);
    }

    /** Returns the whole locomotive on its rail, facing left. */
    private static Area locomotive() {
        Area shape = new Area();
        // Boiler with the smokebox door, chimney, steam dome, and safety valve.
        add(shape, round(48, 92, 130, 60, 16));
        add(shape, round(41, 106, 14, 32, 8));
        add(shape, rectangle(62, 60, 20, 40));
        add(shape, round(56, 50, 32, 13, 6));
        add(shape, round(100, 68, 30, 40, 26));
        add(shape, round(143, 78, 14, 24, 10));
        // Cab with its roof and window.
        add(shape, rectangle(168, 66, 46, 90));
        add(shape, round(160, 56, 64, 13, 8));
        cut(shape, round(180, 80, 23, 26, 6));
        // Running board and buffer.
        add(shape, rectangle(34, 150, 188, 14));
        add(shape, round(25, 145, 12, 24, 6));
        wheel(shape, 67, 181, 17);
        wheel(shape, 123, 173, 25);
        wheel(shape, 183, 173, 25);
        add(shape, round(24, 204, 208, 9, 6));
        return shape;
    }

    /** Returns the front of the locomotive, which runs out of the icon to the right. */
    private static Area locomotiveFront() {
        Area shape = new Area();
        add(shape, round(48, 88, 260, 76, 24));
        add(shape, rectangle(72, 40, 32, 56));
        add(shape, round(60, 28, 56, 22, 8));
        add(shape, round(144, 50, 52, 60, 44));
        add(shape, rectangle(24, 160, 260, 18));
        wheel(shape, 88, 192, 32);
        wheel(shape, 180, 192, 32);
        return shape;
    }

    /** Adds a wheel with a hub, set off from the shape behind it by a gap. */
    private static void wheel(Area shape, double x, double y, double radius) {
        double gap = radius * 0.22;
        cut(shape, circle(x, y, radius + gap));
        add(shape, circle(x, y, radius));
        cut(shape, circle(x, y, radius * 0.36));
    }

    private static void add(Area shape, Area part) {
        shape.add(part);
    }

    private static void cut(Area shape, Area part) {
        shape.subtract(part);
    }

    private static Area rectangle(double x, double y, double width, double height) {
        return new Area(new Rectangle2D.Double(x, y, width, height));
    }

    private static Area round(double x, double y, double width, double height, double arc) {
        return new Area(new RoundRectangle2D.Double(x, y, width, height, arc, arc));
    }

    private static Area circle(double x, double y, double radius) {
        return new Area(new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius));
    }

    /**
     * Shrinks an image by {@link #SUPERSAMPLING}, averaging the pixels.
     *
     * @param large the image, with premultiplied alpha
     * @return the smaller image
     */
    private static BufferedImage shrink(BufferedImage large) {
        int size = large.getWidth() / SUPERSAMPLING;
        int count = SUPERSAMPLING * SUPERSAMPLING;
        BufferedImage small = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int[] samples = large.getRaster().getPixels(x * SUPERSAMPLING, y * SUPERSAMPLING,
                        SUPERSAMPLING, SUPERSAMPLING, (int[]) null);
                int[] pixel = new int[4];
                for (int i = 0; i < samples.length; i++) {
                    pixel[i % 4] += samples[i];
                }
                for (int band = 0; band < 4; band++) {
                    pixel[band] = (pixel[band] + count / 2) / count;
                }
                small.getRaster().setPixel(x, y, pixel);
            }
        }
        BufferedImage result = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(small, 0, 0, null);
        g.dispose();
        return result;
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /**
     * Builds a Windows icon file, whose entries are PNG images.
     *
     * @param images the PNG images by their size, at most 256 pixels
     * @return the file's content
     */
    private static byte[] ico(Map<Integer, byte[]> images) {
        int headerSize = 6 + 16 * images.size();
        int length = headerSize + images.values().stream().mapToInt(png -> png.length).sum();
        ByteBuffer out = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN);
        out.putShort((short) 0).putShort((short) 1).putShort((short) images.size());
        int offset = headerSize;
        for (Map.Entry<Integer, byte[]> image : images.entrySet()) {
            // A size of 256 is written as 0, which the cast does.
            byte size = (byte) (int) image.getKey();
            out.put(size).put(size).put((byte) 0).put((byte) 0);
            out.putShort((short) 1).putShort((short) 32);
            out.putInt(image.getValue().length).putInt(offset);
            offset += image.getValue().length;
        }
        images.values().forEach(out::put);
        return out.array();
    }

    /** Builds a macOS icon file, whose entries are PNG images. */
    private static byte[] icons() throws IOException {
        Map<String, Integer> sizes = new LinkedHashMap<>();
        sizes.put("ic11", 32);
        sizes.put("ic12", 64);
        sizes.put("ic07", 128);
        sizes.put("ic08", 256);
        sizes.put("ic09", 512);
        sizes.put("ic10", 1024);
        List<byte[]> images = new ArrayList<>();
        int length = 8;
        for (int size : sizes.values()) {
            byte[] png = png(draw(size, MAC_SCALE));
            images.add(png);
            length += 8 + png.length;
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(length);
        DataOutputStream out = new DataOutputStream(bytes);
        out.write("icns".getBytes(StandardCharsets.US_ASCII));
        out.writeInt(length);
        int index = 0;
        for (String type : sizes.keySet()) {
            byte[] png = images.get(index++);
            out.write(type.getBytes(StandardCharsets.US_ASCII));
            out.writeInt(8 + png.length);
            out.write(png);
        }
        return bytes.toByteArray();
    }
}
