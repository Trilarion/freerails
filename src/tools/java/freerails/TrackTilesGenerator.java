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
import freerails.client.render.track.TrackPieceRendererImpl;
import freerails.io.scenario.ScenarioJson;
import freerails.model.track.TrackType;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackConfiguration;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SortedSet;

/**
 * Generates track graphic image files to use in the game.
 *
 * <p>The tiles are written as PNG files below an output directory, by default
 * {@code build/track-tiles} relative to the working directory, using the same
 * relative names the game loads from {@code freerails/client/graphics/}. Each
 * image is two tiles of the size set in {@code tile-set.properties}.
 */
final class TrackTilesGenerator {

    /**
     * Edge length of the area {@link TrackRenderer} draws a track piece in.
     */
    private static final int DRAWING_SIZE = 2 * (int) TrackRenderer.TILE_SIZE;
    private static final Path DEFAULT_OUTPUT_DIRECTORY = Path.of("build", "track-tiles");

    /**
     * Tiles are drawn this many times larger and then shrunk with averaging,
     * which gives smoother edges than antialiasing alone.
     */
    private static final int SUPERSAMPLING = 4;

    /**
     * Offset of the shadow to the lower right, in pixels of the written image,
     * and its opacity relative to the shape that casts it.
     */
    private static final int SHADOW_OFFSET = 1;
    private static final double SHADOW_OPACITY = 0.35;

    /**
     * Edge length of the written images: two tiles of the game's tile set, the
     * size the game draws track pieces at.
     */
    private final int imageSize = 2 * TileSetMetadata.loadDefault().tilePixelSize();

    /**
     * Generated tiles keyed by their relative filename.
     */
    private final Map<String, BufferedImage> tiles = new LinkedHashMap<>();

    private final SortedSet<TrackType> rules;

    private final TrackRenderer tr = new TrackRenderer();

    /**
     * Loads the track types.
     *
     * @throws IOException if the track types cannot be read
     */
    private TrackTilesGenerator() throws IOException {
        String resource = "/freerails/data/scenario/track_types.json";
        try (InputStream in = TrackTilesGenerator.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Missing resource " + resource);
            }
            rules = ScenarioJson.loadSet(in, TrackType.class);
        }
    }

    /**
     * Generates the track tiles and writes them as PNG files.
     *
     * @param args optionally the output directory; defaults to
     *        {@code build/track-tiles}
     * @throws IOException if the track types cannot be read or a tile cannot
     *         be written
     */
    public static void main(String[] args) throws IOException {
        Path outputDirectory = args.length > 0 ? Path.of(args[0]) : DEFAULT_OUTPUT_DIRECTORY;
        TrackTilesGenerator generator = new TrackTilesGenerator();
        generator.generateTiles();
        generator.writeTiles(outputDirectory);
    }

    /**
     * Generates tile images for every legal track configuration.
     */
    private void generateTiles() {
        for (TrackType rule : rules) {
            tr.style = rule.getCategory() == TrackCategory.TUNNEL ? TrackRenderer.Style.TUNNEL : TrackRenderer.Style.TRACK;
            tr.doubleTrack = rule.isDouble();
            addTiles(rule.getName(), rule);
        }
        generateExtraTiles();
    }

    /**
     * Generates tiles for track types that have graphics but no entry in
     * {@code track_types.json}. Each borrows the legal configurations of an
     * existing type: a ferry-boat route is a lane on the water with the
     * layouts of double track, a signal tower is standard track with a cabin
     * beside it and the layouts of a tunnel.
     */
    private void generateExtraTiles() {
        tr.doubleTrack = false;

        tr.style = TrackRenderer.Style.FERRY;
        addTiles("ferry-boat route", rule("double track"));
        tr.style = TrackRenderer.Style.TRACK;
        addTiles("signal tower", rule("tunnel"));
    }

    /**
     * Returns the track type with the given name.
     *
     * @param name the track type name
     * @return the track type
     * @throws IllegalStateException if there is no such track type
     */
    private TrackType rule(String name) {
        return rules.stream().filter(rule -> rule.getName().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalStateException("No track type " + name));
    }

    /**
     * Draws a tile for every configuration the given track type allows, using
     * the current settings of the track renderer and the structure that goes
     * with the name, such as a bridge or a station.
     *
     * @param name the track type name, also used for the tile files
     * @param layouts the track type whose legal configurations are drawn
     */
    private void addTiles(String name, TrackType layouts) {
        TrackStructures.Structure structure = TrackStructures.Structure.forTrackType(name);
        int largeSize = imageSize * SUPERSAMPLING;
        for (int i = 0; i < 256; i++) {
            if (layouts.testTrackPieceLegality(i)) {
                BufferedImage large = new BufferedImage(largeSize, largeSize, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = large.createGraphics();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                // Draw in the renderer's coordinates, scaled to the supersampled size.
                double scale = largeSize / (double) DRAWING_SIZE;
                g2.scale(scale, scale);
                TrackConfiguration conf = TrackConfiguration.from8bitTemplate(i);
                if (structure != null) {
                    TrackStructures.drawUnder(g2, structure, conf);
                }
                tr.paintTrackConf(g2, conf);
                if (structure != null) {
                    TrackStructures.drawOver(g2, structure, conf);
                }

                g2.dispose();
                tiles.put(tileFilename(i, name), addShadow(downsample(large, SUPERSAMPLING)));
            }
        }
    }

    /**
     * Shrinks an image by an integer factor, averaging each block of pixels.
     * The colors are weighted by their alpha, so transparent pixels do not
     * darken the edges.
     *
     * @param source the image to shrink
     * @param factor the shrink factor
     * @return the shrunken image
     */
    private static BufferedImage downsample(BufferedImage source, int factor) {
        int width = source.getWidth() / factor;
        int height = source.getHeight() / factor;
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                long a = 0, r = 0, g = 0, b = 0;
                for (int dy = 0; dy < factor; dy++) {
                    for (int dx = 0; dx < factor; dx++) {
                        int argb = source.getRGB(x * factor + dx, y * factor + dy);
                        int alpha = argb >>> 24;
                        a += alpha;
                        r += alpha * ((argb >> 16) & 0xff);
                        g += alpha * ((argb >> 8) & 0xff);
                        b += alpha * (argb & 0xff);
                    }
                }
                if (a > 0) {
                    int alpha = (int) Math.round(a / (double) (factor * factor));
                    result.setRGB(x, y, alpha << 24
                            | (int) Math.round(r / (double) a) << 16
                            | (int) Math.round(g / (double) a) << 8
                            | (int) Math.round(b / (double) a));
                }
            }
        }
        return result;
    }

    /**
     * Puts a soft shadow, offset to the lower right, under an image. The
     * shadow is kept inside the tile in the middle of the image: the track of
     * a neighboring tile continues there, and two overlapping shadows would
     * show as a darker seam.
     *
     * @param image the tile image
     * @return a new image with the shadow under the tile image
     */
    private static BufferedImage addShadow(BufferedImage image) {
        int size = image.getWidth();
        BufferedImage result = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        int tileStart = size / 4;
        int tileEnd = size - size / 4;
        for (int y = tileStart; y < tileEnd; y++) {
            for (int x = tileStart; x < tileEnd; x++) {
                // Average the alpha around the offset position (a 3x3 blur).
                int sum = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int sx = x - SHADOW_OFFSET + dx;
                        int sy = y - SHADOW_OFFSET + dy;
                        if (sx >= 0 && sy >= 0 && sx < size && sy < size) {
                            sum += image.getRGB(sx, sy) >>> 24;
                        }
                    }
                }
                int alpha = (int) Math.round(sum / 9.0 * SHADOW_OPACITY);
                result.setRGB(x, y, alpha << 24);
            }
        }
        Graphics2D g = result.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return result;
    }

    /**
     * Returns the relative filename of a tile, normalized the same way the
     * game's image manager normalizes the names it loads.
     *
     * @param trackTemplate the 8-bit track configuration template
     * @param name the track type name
     * @return the relative filename, using {@code /} as separator
     */
    private static String tileFilename(int trackTemplate, String name) {
        return TrackPieceRendererImpl.generateFilename(trackTemplate, name)
                .replace(' ', '_')
                .replace(File.separatorChar, '/');
    }

    /**
     * Writes all generated tiles as PNG files below the output directory.
     *
     * @param outputDirectory the directory the tile images are written to
     * @throws IOException if a directory or an image file cannot be written
     */
    private void writeTiles(Path outputDirectory) throws IOException {
        for (Map.Entry<String, BufferedImage> entry : tiles.entrySet()) {
            Path file = outputDirectory.resolve(entry.getKey());
            Files.createDirectories(file.getParent());
            if (!ImageIO.write(entry.getValue(), "png", file.toFile())) {
                throw new IOException("No PNG writer available for " + file);
            }
        }
        System.out.println("Wrote " + tiles.size() + " track tiles to " + outputDirectory.toAbsolutePath());
    }

}
