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

package freerails.client.render.asset;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/**
 * An image of the detailed map in the size of each zoom level. The images are scaled in advance,
 * because scaling tiles while drawing them would leave seams between them.
 */
public final class ZoomedImage {

    private final Map<ZoomLevel, Image> images = new EnumMap<>(ZoomLevel.class);

    /**
     * Scales an image for all zoom levels.
     *
     * @param closest the image at the closest level
     */
    public ZoomedImage(Image closest) {
        Image image = closest;
        for (ZoomLevel zoom : ZoomLevel.values()) {
            if (zoom != ZoomLevel.CLOSE) {
                image = halved(image);
            }
            images.put(zoom, image);
        }
    }

    /**
     * Returns the image of a zoom level.
     *
     * @param zoom the zoom level
     * @return the image
     */
    public Image at(ZoomLevel zoom) {
        return images.get(zoom);
    }

    /**
     * Scales an image to half its size. Bilinear interpolation averages exactly the four pixels
     * that become one.
     *
     * @param image the image
     * @return the scaled image
     */
    private static Image halved(Image image) {
        int width = Math.max(1, image.getWidth(null) / 2);
        int height = Math.max(1, image.getHeight(null) / 2);
        BufferedImage half = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = half.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return half;
    }
}
