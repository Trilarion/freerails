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

package freerails.client.render;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The side-on pictures of engines and wagons, as plain pixels, so that the user interface can
 * show a train's consist without the drawing library of the map. May be used from any thread.
 */
public final class SideOnImages {

    private final GraphicsAssets assets;
    private final Map<Integer, Pixels> engines = new HashMap<>();
    private final Map<Integer, Pixels> wagons = new HashMap<>();

    /**
     * The pixels of a picture.
     *
     * @param width the width
     * @param height the height
     * @param argb the pixels, row by row, as ARGB
     */
    public record Pixels(int width, int height, int[] argb) {}

    /**
     * Creates the pictures of a game.
     *
     * @param assets the graphics of the game
     */
    public SideOnImages(GraphicsAssets assets) {
        this.assets = Objects.requireNonNull(assets, "assets");
    }

    /**
     * Returns the picture of an engine type.
     *
     * @param engineId the engine type
     * @return the picture
     */
    public synchronized Pixels engine(int engineId) {
        return engines.computeIfAbsent(engineId, id -> pixels(assets.getEngineImages(id).getSideOnImage()));
    }

    /**
     * Returns the picture of a wagon for a cargo type.
     *
     * @param cargoId the cargo type
     * @return the picture
     */
    public synchronized Pixels wagon(int cargoId) {
        return wagons.computeIfAbsent(cargoId, id -> pixels(assets.getWagonImages(id).getSideOnImage()));
    }

    /**
     * Copies the pixels of an image.
     *
     * @param image the image
     * @return the pixels
     */
    private static Pixels pixels(Image image) {
        int width = Math.max(1, image.getWidth(null));
        int height = Math.max(1, image.getHeight(null));
        BufferedImage copy = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        try {
            g.drawImage(image, 0, 0, null);
        } finally {
            g.dispose();
        }
        return new Pixels(width, height, copy.getRGB(0, 0, width, height, null, 0, width));
    }
}
