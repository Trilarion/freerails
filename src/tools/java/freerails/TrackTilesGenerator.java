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

import freerails.client.renderer.track.TrackPieceRendererImpl;
import freerails.io.GsonManager;
import freerails.model.track.TrackType;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackConfiguration;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.Serial;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;

/**
 * Generates track graphic image files to use in the game.
 *
 * <p>The tiles are written as PNG files below an output directory, by default
 * {@code build/track-tiles} relative to the working directory, using the same
 * relative names the game loads from {@code freerails/client/graphics/}.
 */
class TrackTilesGenerator extends JPanel {

    @Serial
    private static final long serialVersionUID = 3618982273966487859L;
    private static final int TILE_SIZE = 60;
    private static final Path DEFAULT_OUTPUT_DIRECTORY = Path.of("build", "track-tiles");

    /**
     * Generated tiles keyed by their relative filename.
     */
    private final Map<String, BufferedImage> tiles = new LinkedHashMap<>();

    /**
     * Generated tiles per track type name, in display order.
     */
    private final Map<String, List<BufferedImage>> rows = new LinkedHashMap<>();

    private final Path outputDirectory;

    private final SortedSet<TrackType> rules;

    private final TrackRenderer tr;

    /**
     * Loads the track types, generates their tile images and writes them.
     *
     * @param outputDirectory the directory the tile images are written to
     */
    private TrackTilesGenerator(Path outputDirectory) {
        this.outputDirectory = outputDirectory;
        tr = new TrackRenderer();

        // load track types
        URL url = TrackTilesGenerator.class.getResource("/freerails/data/scenario/track_types.json");
        try {
            File file = new File(url.toURI());
            rules = GsonManager.loadTrackTypes(file);
        } catch (URISyntaxException | IOException e) {
            throw new RuntimeException(e);
        }

        generateTiles();
    }

    /**
     * Generates and writes the track tiles and opens a window displaying them.
     *
     * @param args optionally the output directory; defaults to
     *        {@code build/track-tiles}
     */
    public static void main(String[] args) {
        Path outputDirectory = args.length > 0 ? Path.of(args[0]) : DEFAULT_OUTPUT_DIRECTORY;

        JFrame frame = new JFrame();
        JScrollPane scrollPane = new JScrollPane();
        frame.add(scrollPane);
        TrackTilesGenerator trackTilesGenerator = new TrackTilesGenerator(outputDirectory);
        trackTilesGenerator.setPreferredSize(trackTilesGenerator.getSize4Panel());
        scrollPane.setViewportView(trackTilesGenerator);
        frame.setSize(500, 500);

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);
    }

    /**
     * Generates and writes tile images for every legal track configuration.
     */
    private void generateTiles() {

        for (TrackType rule : rules) {
            TrackCategory category = rule.getCategory();
            Image icon;
            if (category == TrackCategory.BRIDGE || category == TrackCategory.STATION) {
                tr.setIcon(rule.getName());
                icon = tr.icon;
            } else {
                icon = null;
            }
            tr.tunnel = category == TrackCategory.TUNNEL;
            tr.doubleTrack = rule.isDouble();
            addTiles(rule.getName(), rule, icon);
        }
        generateExtraTiles();
        try {
            writeTiles();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Generates tiles for track types that have graphics but no entry in
     * {@code track_types.json}. Each borrows the legal configurations of an
     * existing type: a ferry-boat route is single track drawn in blue with the
     * layouts of double track, a signal tower is standard track with a label
     * and the layouts of a tunnel.
     */
    private void generateExtraTiles() {
        tr.tunnel = false;
        tr.doubleTrack = false;

        tr.sleepersColor = new Color(72, 30, 77);
        tr.railsColor = new Color(119, 133, 192);
        addTiles("ferry-boat route", rule("double track"), null);
        tr.sleepersColor = TrackRenderer.SLEEPERS_COLOR;
        tr.railsColor = TrackRenderer.RAILS_COLOR;

        BufferedImage label = new BufferedImage(27, 21, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = label.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, label.getWidth(), label.getHeight());
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 9));
        g.drawString("Signal", 1, 9);
        g.drawString("Tower", 1, 19);
        g.dispose();
        addTiles("signal tower", rule("tunnel"), label);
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
     * the current settings of the track renderer.
     *
     * @param name the name used for the tile files and the display row
     * @param layouts the track type whose legal configurations are drawn
     * @param icon the image drawn in the center of each tile, or {@code null}
     */
    private void addTiles(String name, TrackType layouts, Image icon) {
        List<BufferedImage> row = new ArrayList<>();
        for (int i = 0; i < 256; i++) {
            if (layouts.testTrackPieceLegality(i)) {
                BufferedImage tile = new BufferedImage(TILE_SIZE, TILE_SIZE, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = tile.createGraphics();
                tr.paintTrackConf(g2, TrackConfiguration.from8bitTemplate(i));

                // Draw icon. Used for bridges, stations and signal towers.
                if (null != icon) {
                    int x = TILE_SIZE / 2 - icon.getWidth(null) / 2;
                    int y = TILE_SIZE / 2 - icon.getHeight(null) / 2;
                    g2.drawImage(icon, x, y, null);
                }

                g2.dispose();
                tiles.put(tileFilename(i, name), tile);
                row.add(tile);
            }
        }
        rows.put(name, row);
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
     * @throws IOException if a directory or an image file cannot be written
     */
    private void writeTiles() throws IOException {
        for (Map.Entry<String, BufferedImage> entry : tiles.entrySet()) {
            Path file = outputDirectory.resolve(entry.getKey());
            Files.createDirectories(file.getParent());
            if (!ImageIO.write(entry.getValue(), "png", file.toFile())) {
                throw new IOException("No PNG writer available for " + file);
            }
        }
        System.out.println("Wrote " + tiles.size() + " track tiles to " + outputDirectory.toAbsolutePath());
    }

    /**
     * Calculates the preferred display size from the generated rows.
     *
     * @return the preferred display dimensions
     */
    private Dimension getSize4Panel() {
        int width = rows.values().stream().mapToInt(List::size).max().orElse(0) * TILE_SIZE;
        return new Dimension(width, (30 + TILE_SIZE) * rows.size());
    }

    /**
     * Paints each generated row of tiles below its track type name.
     *
     * @param g the graphics context used for painting
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        for (Map.Entry<String, List<BufferedImage>> row : rows.entrySet()) {
            g2.drawString(row.getKey(), 10, 20);
            for (int i = 0; i < row.getValue().size(); i++) {
                g2.drawImage(row.getValue().get(i), i * TILE_SIZE, 30, null);
            }
            g2.translate(0, 30 + TILE_SIZE);
        }
        g2.dispose();
    }

}