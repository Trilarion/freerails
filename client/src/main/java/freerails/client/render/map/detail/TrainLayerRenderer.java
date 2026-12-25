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

package freerails.client.render.map.detail;

import freerails.client.render.map.MapOverlay;
import freerails.client.render.asset.ZoomLevel;
import freerails.model.train.Train;
import freerails.model.train.motion.TrainPositionOnMap;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.client.render.map.Painter;
import freerails.client.render.GraphicsAssets;

import java.awt.*;

/**
 * Draws the trains on the main map.
 */
public class TrainLayerRenderer implements Painter {

    private final TrainRenderer trainPainter;
    private final UnmodifiableWorld world;

    /**
     * Creates an overhead train view.
     *
     * @param world the game world being queried
     * @param graphicsAssets provides the engine and wagon images
     */
    public TrainLayerRenderer(UnmodifiableWorld world, GraphicsAssets graphicsAssets) {
        this.world = world;
        trainPainter = new TrainRenderer(graphicsAssets);
    }

    /**
     * Paints every train that is at least partly inside the visible rectangle.
     *
     * @param g the graphics context used for drawing
     * @param newVisibleRectangle the visible part of the map in pixels
     * @param overlay holds the time at which the trains are drawn
     * @param zoom the zoom level
     */
    @Override
    public void paint(Graphics2D g, Rectangle newVisibleRectangle, MapOverlay overlay, ZoomLevel zoom) {
        double time = overlay.time();

        for (Player player : world.getPlayers()) {
            for (Train train : world.getTrains(player)) {
                TrainPositionOnMap position = train.positionAt(time);
                if (newVisibleRectangle.intersects(pixelBounds(position, zoom))) {
                    trainPainter.paintTrain(g, train, position, zoom);
                }
            }
        }
    }

    /**
     * Returns the pixel area a train may cover when painted.
     *
     * <p>Each engine and wagon image is a tile-sized square centered on the track, so the
     * bounds of the train's points are grown by half a tile on every side.
     *
     * @param position the train's position in model coordinates
     * @param zoom the zoom level
     * @return the bounds in map pixels
     */
    static Rectangle pixelBounds(TrainPositionOnMap position, ZoomLevel zoom) {
        Rectangle bounds = new Rectangle();
        for (int i = 0; i < position.getLength(); i++) {
            IntPoint2D pixel = zoom.geometry().modelToPixel(position.getP(i));
            if (i == 0) {
                bounds.setLocation(pixel.x(), pixel.y());
            } else {
                bounds.add(pixel.x(), pixel.y());
            }
        }
        int margin = zoom.tileSize() / 2;
        bounds.grow(margin, margin);
        return bounds;
    }

}
