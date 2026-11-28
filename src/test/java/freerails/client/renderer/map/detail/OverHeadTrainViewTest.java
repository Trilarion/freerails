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
import freerails.client.renderer.map.MapCoordinateAdapter;
import freerails.model.operations.train.Train;
import freerails.model.operations.train.motion.TrainMotion;
import freerails.model.operations.train.motion.TrainPositionOnMap;
import freerails.model.world.TestTrainMotion;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.awt.*;

/**
 * Tests where the overhead train view finds trains and which area it treats as covered.
 */
public class OverHeadTrainViewTest extends TestCase {

    /**
     * Tests that times before, between and after motions are clamped to the selected motion
     * instead of failing.
     */
    public void testFindPositionClampsToCurrentMotion() {
        Train train = new Train(1, 1);
        train.addActivity(TestTrainMotion.of(10, 5));
        train.addActivity(TestTrainMotion.of(20, 5));
        TrainMotion first = train.findCurrentMotion(10);
        TrainMotion second = train.getLastMotion();

        assertEquals(first.getStateAtTime(0), OverHeadTrainView.findPosition(train, 0));
        assertEquals(first.getStateAtTime(5), OverHeadTrainView.findPosition(train, 17));
        assertEquals(second.getStateAtTime(0), OverHeadTrainView.findPosition(train, 20));
        assertEquals(second.getStateAtTime(5), OverHeadTrainView.findPosition(train, 100));
    }

    /**
     * Tests that the painted area covers every point of the train plus half a tile.
     */
    public void testPixelBoundsCoverTrainPointsWithImageMargin() {
        Train train = new Train(1, 1);
        train.addActivity(TestTrainMotion.of(10, 5));
        TrainPositionOnMap position = OverHeadTrainView.findPosition(train, 12);

        Rectangle bounds = OverHeadTrainView.pixelBounds(position);

        int margin = ClientConstants.TILE_PIXEL_SIZE / 2;
        for (int i = 0; i < position.getLength(); i++) {
            IntPoint2D pixel = MapCoordinateAdapter.modelToPixel(position.getP(i));
            Rectangle image = new Rectangle(pixel.x() - margin, pixel.y() - margin, 2 * margin, 2 * margin);
            assertTrue(bounds.contains(image));
        }
    }
}
