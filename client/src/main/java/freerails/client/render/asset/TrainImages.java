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


import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

/**
 * Stores side-on and over-head images of a particular wagon or engine type. The over-head images
 * are a strip of 8 tiles, one for each direction, clockwise from north.
 */
public class TrainImages {

    public final String sideOnFileName;
    private final Image sideOnImage;
    private final ZoomedImage[] overheadImages;

    /**
     * Creates a train images instance.
     *
     * @param imageLoader the image manager parameter
     * @param name the name parameter
     * @throws IOException if the requested I/O operation cannot be completed.
     */
    public TrainImages(ImageLoader imageLoader, String name) throws IOException {
        sideOnFileName = "trains" + File.separator + "sideon" + File.separator + name + ".png";
        sideOnImage = imageLoader.getImage(sideOnFileName);

        String overheadFileName = "trains/overhead/" + name + ".png";
        Image[] tiles = imageLoader.getStrip(overheadFileName);
        if (tiles.length != 8) {
            throw new IOException("The image " + overheadFileName + " has " + tiles.length
                    + " tiles instead of one for each of the 8 directions.");
        }
        overheadImages = Arrays.stream(tiles).map(ZoomedImage::new).toArray(ZoomedImage[]::new);
    }

    /**
     * Returns the side on image.
     *
     * @return the side on image produced by this method
     */
    public Image getSideOnImage() {
        return sideOnImage;
    }

    /**
     * Returns the overhead image.
     *
     * @param direction the direction, from 0 for north clockwise to 7 for north-west
     * @param zoom the zoom level
     * @return the overhead image produced by this method
     */
    public Image getOverheadImage(int direction, ZoomLevel zoom) {
        return overheadImages[direction].at(zoom);
    }

}
