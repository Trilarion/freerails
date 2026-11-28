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

package freerails.client.renderer.map.detail;

import freerails.client.ClientConstants;
import freerails.client.ClientProperties;
import freerails.client.ModelRootProperty;
import freerails.client.renderer.RendererRoot;
import freerails.client.renderer.TrainRenderer;
import freerails.client.renderer.map.MapCoordinateAdapter;
import freerails.model.operations.train.Train;
import freerails.model.operations.train.motion.TrainMotion;
import freerails.model.operations.train.motion.TrainPositionOnMap;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.client.util.Painter;

import java.awt.*;

/**
 * Draws the trains on the main map.
 */
public class OverHeadTrainView implements Painter {

    private final TrainRenderer trainPainter;
    private final UnmodifiableWorld world;
    private final ClientProperties properties;

    /**
     * Creates an overhead train view.
     *
     * @param world the game world being queried
     * @param rendererRoot provides the engine and wagon images
     * @param properties the client properties holding the current sub-tick time
     */
    public OverHeadTrainView(UnmodifiableWorld world, RendererRoot rendererRoot, ClientProperties properties) {
        this.world = world;
        trainPainter = new TrainRenderer(rendererRoot);
        this.properties = properties;
    }

    /**
     * Paints every train that is at least partly inside the visible rectangle.
     *
     * @param g the graphics context used for drawing
     * @param newVisibleRectangle the visible part of the map in pixels
     */
    @Override
    public void paint(Graphics2D g, Rectangle newVisibleRectangle) {
        double time = (Double) properties.getProperty(ModelRootProperty.TIME);

        for (Player player : world.getPlayers()) {
            for (Train train : world.getTrains(player)) {
                TrainPositionOnMap position = findPosition(train, time);
                if (newVisibleRectangle.intersects(pixelBounds(position))) {
                    trainPainter.paintTrain(g, train, position);
                }
            }
        }
    }

    /**
     * Returns where a train is at a time.
     *
     * <p>A time before the start of the current motion (a gap between two motions or a time
     * before the first one) yields the motion's start position; a time after its end yields
     * its end position.
     *
     * @param train the train
     * @param time game time in ticks, including the fraction since the last tick
     * @return the train's position at that time
     */
    static TrainPositionOnMap findPosition(Train train, double time) {
        TrainMotion motion = train.findCurrentMotion(time);
        double elapsed = Math.clamp(time - motion.getStartTime(), 0.0d, motion.getDuration());
        return motion.getStateAtTime(elapsed);
    }

    /**
     * Returns the pixel area a train may cover when painted.
     *
     * <p>Each engine and wagon image is a tile-sized square centered on the track, so the
     * bounds of the train's points are grown by half a tile on every side.
     *
     * @param position the train's position in model coordinates
     * @return the bounds in map pixels
     */
    static Rectangle pixelBounds(TrainPositionOnMap position) {
        Rectangle bounds = new Rectangle();
        for (int i = 0; i < position.getLength(); i++) {
            IntPoint2D pixel = MapCoordinateAdapter.modelToPixel(position.getP(i));
            if (i == 0) {
                bounds.setLocation(pixel.x(), pixel.y());
            } else {
                bounds.add(pixel.x(), pixel.y());
            }
        }
        int margin = ClientConstants.TILE_PIXEL_SIZE / 2;
        bounds.grow(margin, margin);
        return bounds;
    }

}
