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

package freerails.client.render.track;

import freerails.client.render.asset.TileGeometry;
import freerails.model.track.TrackType;
import freerails.util.text.BinaryNumberFormatter;
import freerails.util.geometry.IntPoint2D;
import freerails.client.render.asset.ImageLoader;
import freerails.model.world.UnmodifiableWorld;

import java.awt.*;
import java.io.File;
import java.io.IOException;

/**
 * Renders a track piece.
 */
public class TrackPieceRendererImpl implements TrackPieceRenderer {

    private final Image[] trackPieceIcons = new Image[256];

    /**
     * Creates a track piece renderer impl instance.
     *
     * @param world the game world being queried
     * @param imageLoader the image manager parameter
     * @param typeNumber the type number parameter
     * @throws IOException if the requested I/O operation cannot be completed.
     */
    public TrackPieceRendererImpl(UnmodifiableWorld world, ImageLoader imageLoader, int typeNumber) throws IOException {
        TrackType trackType = world.getTrackType(typeNumber);
        String typeName = trackType.getName();

        for (int i = 0; i < 256; i++) {
            if (trackType.testTrackPieceLegality(i)) {
                String fileName = generateFilename(i, typeName);
                trackPieceIcons[i] = imageLoader.getScaledImage(
                        fileName, TileGeometry.TILE_PIXEL_SIZE * 2);
            }
        }
    }

    /**
     * Creates the asset filename for an 8-bit direction mask. Asset filenames
     * retain their low-bit-first convention.
     *
     * @param i directional mask
     * @param trackTypeName track type name
     * @return the matching asset filename
     */
    public static String generateFilename(int i, String trackTypeName) {
        String relativeFileNameBase = "track" + File.separator + trackTypeName;
        return relativeFileNameBase + '_' + BinaryNumberFormatter.formatWithLowBitOnLeft(i, 8) + ".png";
    }

    /**
     * Draws the track piece icon.
     *
     * @param g the graphics context used for drawing
     * @param trackTemplate the track template parameter
     * @param tileLocation the map coordinate
     * @param tileSize the map coordinate
     */
    @Override
    public void drawTrackPieceIcon(Graphics g, int trackTemplate, IntPoint2D tileLocation, IntPoint2D tileSize) {
        if (trackTemplate > 255 || trackTemplate < 0) {
            throw new IllegalArgumentException("trackTemplate = " + trackTemplate + ", it should be in the range 0-255");
        }

        if (trackPieceIcons[trackTemplate] != null) {
            IntPoint2D drawLocation = IntPoint2D.subtract(IntPoint2D.multiply(tileLocation, tileSize), IntPoint2D.divide(tileSize, 2));
            g.drawImage(trackPieceIcons[trackTemplate], drawLocation.x(), drawLocation.y(), null);
        }
    }

    /**
     * Returns the track piece icon.
     *
     * @param trackTemplate the track template parameter
     * @return the track piece icon produced by this method
     */
    @Override
    public Image getTrackPieceIcon(int trackTemplate) {
        if (trackTemplate > 255 || trackTemplate < 0) {
            throw new IllegalArgumentException("trackTemplate = " + trackTemplate + ", it should be in the range 0-255");
        }

        return trackPieceIcons[trackTemplate];
    }
}