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
import freerails.util.geometry.IntPoint2D;
import freerails.client.render.asset.ImageLoader;
import freerails.client.render.asset.TrackTiles;

import java.awt.*;
import java.io.IOException;

/**
 * Renders a track piece.
 */
public class TrackPieceRendererImpl implements TrackPieceRenderer {

    private final Image[] trackPieceIcons = new Image[256];

    /**
     * Creates the renderer of a track type and cuts the tiles of its valid configurations out of
     * their sheet.
     *
     * @param trackType the track type
     * @param tiles the index of the track tiles
     * @param imageLoader loads the sheet
     * @throws IOException if the sheet cannot be loaded or lacks a tile
     */
    TrackPieceRendererImpl(TrackType trackType, TrackTiles tiles, ImageLoader imageLoader) throws IOException {
        for (int i = 0; i < 256; i++) {
            if (trackType.testTrackPieceLegality(i)) {
                trackPieceIcons[i] = tiles.getTile(
                        imageLoader, trackType.getName(), i, TileGeometry.TILE_PIXEL_SIZE * 2);
            }
        }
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
}