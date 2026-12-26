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

import freerails.model.train.*;
import freerails.model.train.motion.TrainPositionOnMap;
import freerails.client.render.asset.ZoomLevel;
import freerails.util.geometry.Segment;
import freerails.model.map.TileTransition;
import freerails.model.map.PathIterator;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.PathWalkerImpl;
import freerails.model.map.PathWalker;
import freerails.model.train.motion.TrainConstants;
import freerails.client.render.GraphicsAssets;

import java.awt.*;

/**
 * Draws a train from an overhead view.
 */
public class TrainRenderer {

    private final GraphicsAssets graphicsAssets;

    /**
     * Creates a train renderer instance.
     *
     * @param graphicsAssets the tile-set graphics
     */
    public TrainRenderer(GraphicsAssets graphicsAssets) {
        this.graphicsAssets = graphicsAssets;
    }

    /**
     * Draws the engine and the wagons along the path of the train. A train that just got wagons at a
     * station still has the path of its shorter past movement for up to a tick; the wagons that do
     * not fit on it are left out.
     *
     * @param g the graphics context used for drawing
     * @param train the train parameter
     * @param s the s parameter
     * @param zoom the zoom level
     */
    public void paintTrain(Graphics g, Train train, TrainPositionOnMap s, ZoomLevel zoom) {
        // If the train has been removed, it will be null!
        if (train == null) {
            return;
        }

        PathIterator it = s.path();

        PathWalker pw = new PathWalkerImpl(it);

        // renderer engine.
        renderWagon(g, pw, train.getEngine(), true, zoom);

        // renderer wagons.
        for (int i = 0; i < train.getNumberOfWagons(); i++) {
            int wagonType = train.getWagonType(i);
            if (!renderWagon(g, pw, wagonType, false, zoom)) {
                break;
            }
        }
    }

    /**
     * Renders the wagon.
     * @param g the g
     * @param pathWalker the path walker
     * @param type the type
     * @param engine the engine
     * @param zoom the zoom level
     * @return whether it was drawn; {@code false} if the path has ended before it
     */
    private boolean renderWagon(Graphics g, PathWalker pathWalker, int type, boolean engine, ZoomLevel zoom) {
        pathWalker.stepForward(TrainConstants.WAGON_LENGTH * 2.0 / 3.0);

        boolean firstIteration = true;

        IntPoint2D p = null;
        // get the start of the first and the end of the last
        Segment line = null;
        while (pathWalker.hasNext()) {
            line = pathWalker.nextSegment();

            if (firstIteration) {
                p = line.a();
                firstIteration = false;
            }
        }

        if (line == null) {
            return false;
        }
        Segment wagon = new Segment(p, line.b());

        IntPoint2D pixelA = zoom.geometry().modelToPixel(wagon.a());
        IntPoint2D pixelB = zoom.geometry().modelToPixel(wagon.b());
        // Taken from the model, because a wagon is only a few pixels long from far away.
        IntPoint2D diff = IntPoint2D.subtract(wagon.b(), wagon.a());
        TileTransition v = TileTransition.getNearestVector(diff.x(), diff.y());
        IntPoint2D center = IntPoint2D.divide(IntPoint2D.add(pixelA, pixelB), 2);
        Image image;

        if (engine) {
            image = graphicsAssets.getEngineImages(type).getOverheadImage(v.getID(), zoom);
        } else {
            image = graphicsAssets.getWagonImages(type).getOverheadImage(v.getID(), zoom);
        }

        int halfTilePixelSize = zoom.tileSize() / 2;
        g.drawImage(image, center.x() - halfTilePixelSize, center.y() - halfTilePixelSize, null);

        // The gap between wagons
        pathWalker.stepForward(TrainConstants.WAGON_LENGTH / 3.0);

        while (pathWalker.hasNext()) {
            pathWalker.nextSegment();
        }
        return true;
    }
}