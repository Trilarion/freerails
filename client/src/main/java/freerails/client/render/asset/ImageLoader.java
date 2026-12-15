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

/*
 *
 */
package freerails.client.render.asset;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Loads and caches images from the class path. It returns images that are compatible with
 * the current graphics configuration and whose transparency is set to
 * TRANSLUCENT, the scaled images it returns are rendered with renderingHints
 * set for quality.
 */

public class ImageLoader {

    /** The classpath folder of the graphics. */
    public static final String GRAPHICS_PATH = "/freerails/client/graphics/";
    private final GraphicsConfiguration defaultConfiguration;
    private final Map<String, Image> imageHashMap = new HashMap<>();
    private final RenderingHints renderingHints;
    private final Map<ScaledImageKey, Image> scaledImagesHashMap = new HashMap<>();
    private final String pathToReadFrom;

    /**
     * Creates an image manager that reads resources beneath the given path.
     *
     * @param readPath resource path prefix
     * @throws NullPointerException if {@code readPath} is null
     */
    public ImageLoader(String readPath) {
        pathToReadFrom = Objects.requireNonNull(readPath, "readPath");
        defaultConfiguration = GraphicsEnvironment.isHeadless()
                ? null
                : GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        // Attempt to increase quality...
        renderingHints = new RenderingHints(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
        renderingHints.put(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        renderingHints.put(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    /**
     * Tests whether a filename is a safe relative resource path.
     *
     * @param s path to validate
     * @return {@code true} if the path is non-empty, relative, and contains
     * no parent-directory component or NUL character
     */
    public static boolean isValid(CharSequence s) {
        return s != null && !s.isEmpty() && s.charAt(0) != '/'
                && s.charAt(0) != '\\' && s.toString().indexOf('\0') < 0
                && !hasParentDirectory(s);
    }

    /**
     * Detects parent-directory components in a slash-normalized path.
     *
     * @param path path to inspect
     * @return {@code true} if a component is exactly {@code ..}
     */
    private static boolean hasParentDirectory(CharSequence path) {
        String normalized = path.toString().replace('\\', '/');
        for (String part : normalized.split("/")) {
            if (part.equals("..")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Normalizes and validates a resource filename for cache and lookup use.
     *
     * @param filename filename supplied by the caller
     * @return validated filename with normalized separators
     * @throws NullPointerException if {@code filename} is null
     * @throws IllegalArgumentException if the filename is not a safe relative path
     */
    private static String normalizeFilename(String filename) {
        Objects.requireNonNull(filename, "relativeFilename");
        String normalized = filename.replace(' ', '_').replace('\\', '/');
        if (!isValid(normalized)) {
            throw new IllegalArgumentException(normalized + " must be a relative resource path.");
        }
        return normalized;
    }

    /**
     * Loads and caches an image from the configured classpath resource path.
     *
     * @param relativeFilename relative resource filename
     * @return loaded image
     * @throws IOException if the resource is missing or cannot be decoded
     */
    public Image getImage(String relativeFilename) throws IOException {
        String hashKey = normalizeFilename(relativeFilename);
        Image compatibleImage = imageHashMap.get(hashKey);
        if (compatibleImage != null) {
            return compatibleImage;
        }

        String read = pathToReadFrom + hashKey;
        read = read.replace(File.separatorChar, '/');

        URL url = ImageLoader.class.getResource(read);

        if (null == url) {
            throw new IOException("Couldn't find: " + read);
        }

        Image tempImage = ImageIO.read(url);
        if (null == tempImage) {
            throw new IOException("Unsupported or unreadable image: " + read);
        }
        if (defaultConfiguration == null) {
            compatibleImage = new BufferedImage(tempImage.getWidth(null), tempImage.getHeight(null),
                    BufferedImage.TYPE_INT_ARGB);
        } else {
            compatibleImage = defaultConfiguration.createCompatibleImage(tempImage.getWidth(null),
                    tempImage.getHeight(null), Transparency.TRANSLUCENT);
        }
        Graphics2D g = (Graphics2D) compatibleImage.getGraphics();
        try {
            g.drawImage(tempImage, 0, 0, null);
        } finally {
            g.dispose();
        }
        imageHashMap.put(hashKey, compatibleImage);

        return compatibleImage;
    }

    /**
     * Returns the specified image scaled so that its height is equal to the
     * specified height.
     *
     * @param relativeFilename relative resource filename
     * @param height target image height in pixels
     * @return scaled image preserving the source aspect ratio
     * @throws IOException if the source resource cannot be found or read
     * @throws IllegalArgumentException if {@code height} is not positive
     */
    public Image getScaledImage(String relativeFilename, int height) throws IOException {
        if (height <= 0) {
            throw new IllegalArgumentException("height must be positive: " + height);
        }
        String normalizedFilename = normalizeFilename(relativeFilename);
        ScaledImageKey hashKey = new ScaledImageKey(normalizedFilename, height);
        Image compatibleImage = scaledImagesHashMap.get(hashKey);
        if (compatibleImage != null) {
            return compatibleImage;
        }

        Image i = getImage(normalizedFilename);
        if (i.getHeight(null) == height) {
            scaledImagesHashMap.put(hashKey, i);
            return i;
        }
        compatibleImage = scale(i, height);
        scaledImagesHashMap.put(hashKey, compatibleImage);

        return compatibleImage;
    }

    /**
     * Returns a part of the specified image, such as a tile of a sheet, scaled to the specified
     * height. The image is cached, but the part is not.
     *
     * @param relativeFilename relative resource filename
     * @param region the part of the image, in pixels
     * @param height target height in pixels
     * @return the scaled part
     * @throws IOException if the resource cannot be found or read, or the part is not inside the image
     */
    public Image getScaledRegion(String relativeFilename, Rectangle region, int height) throws IOException {
        Image image = getImage(relativeFilename);
        if (!new Rectangle(image.getWidth(null), image.getHeight(null)).contains(region)) {
            throw new IOException("The image " + relativeFilename + " is too small to hold " + region + '.');
        }
        Image part = newBlankImage(region.height, region.width);
        Graphics g = part.getGraphics();
        try {
            g.drawImage(image, -region.x, -region.y, null);
        } finally {
            g.dispose();
        }
        return region.height == height ? part : scale(part, height);
    }

    /**
     * Loads a strip of square tiles that are side by side in one image and cuts it into its tiles.
     *
     * @param relativeFilename relative resource filename
     * @return the tiles from left to right
     * @throws IOException if the resource cannot be found or read, or its width is not a multiple
     *                     of its height
     */
    public Image[] getStrip(String relativeFilename) throws IOException {
        return getTiles(relativeFilename, getImage(relativeFilename).getHeight(null))[0];
    }

    /**
     * Loads an image that consists of rows of square tiles and cuts it into its tiles.
     *
     * @param relativeFilename relative resource filename
     * @param size the width and height of a tile in pixels
     * @return the tiles by row from top to bottom and, in a row, from left to right
     * @throws IOException if the resource cannot be found or read, or its width or height is not a
     *                     multiple of the tile size
     */
    public Image[][] getTiles(String relativeFilename, int size) throws IOException {
        Image image = getImage(relativeFilename);
        int width = image.getWidth(null);
        int height = image.getHeight(null);
        if (width % size != 0 || height % size != 0) {
            throw new IOException("The image " + relativeFilename + " does not consist of square tiles of " + size
                    + " pixels: " + width + " x " + height + " pixels.");
        }
        Image[][] tiles = new Image[height / size][width / size];
        for (int row = 0; row < tiles.length; row++) {
            for (int column = 0; column < tiles[row].length; column++) {
                tiles[row][column] = getScaledRegion(relativeFilename,
                        new Rectangle(column * size, row * size, size, size), size);
            }
        }
        return tiles;
    }

    /**
     * Scales an image, keeping its aspect ratio.
     *
     * @param image the image
     * @param height target height in pixels
     * @return the scaled image
     */
    private Image scale(Image image, int height) {
        int width = Math.max(1, (int) ((long) image.getWidth(null) * height / image.getHeight(null)));
        Image scaled = newBlankImage(height, width);
        Graphics2D g = (Graphics2D) scaled.getGraphics();
        try {
            g.setRenderingHints(renderingHints);
            g.drawImage(image, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return scaled;
    }

    /**
     * Creates a blank translucent image.
     *
     * @param height image height in pixels
     * @param width image width in pixels
     * @return blank image compatible with the current graphics configuration,
     * or an ARGB image in headless mode
     * @throws IllegalArgumentException if either dimension is not positive
     */
    public Image newBlankImage(int height, int width) {
        if (height <= 0 || width <= 0) {
            throw new IllegalArgumentException("Image dimensions must be positive.");
        }
        return defaultConfiguration == null
                ? new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
                : defaultConfiguration.createCompatibleImage(width, height, Transparency.TRANSLUCENT);
    }

    /**
     * Stores an image in the cache and invalidates its scaled variants.
     *
     * @param relativeFilename relative resource filename
     * @param i image to cache
     * @throws NullPointerException if either argument is null
     * @throws IllegalArgumentException if the image has non-positive dimensions
     */
    public void setImage(String relativeFilename, Image i) {
        String key = normalizeFilename(relativeFilename);
        Image image = Objects.requireNonNull(i, "image");
        if (image.getWidth(null) <= 0 || image.getHeight(null) <= 0) {
            throw new IllegalArgumentException("Image must have positive dimensions.");
        }
        imageHashMap.put(key, image);
        scaledImagesHashMap.keySet().removeIf(scaledKey -> scaledKey.filename.equals(key));
    }

    /**
     * Cache key identifying a source image and target scaled height.
     *
     * @param filename normalized source filename
     * @param height target image height
     */
    private record ScaledImageKey(String filename, int height) {
    }
}