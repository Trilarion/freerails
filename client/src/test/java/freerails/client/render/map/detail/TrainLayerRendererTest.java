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

import freerails.client.render.asset.ZoomLevel;
import freerails.model.train.Train;
import freerails.model.train.motion.TrainPositionOnMap;
import freerails.model.world.TestTrainMotion;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.awt.*;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests which area the overhead train view treats as covered by a train.
 */
public class TrainLayerRendererTest {

    /**
     * Tests that the painted area covers every point of the train plus half a tile.
     */
    @Test
    public void testPixelBoundsCoverTrainPointsWithImageMargin() {
        Train train = new Train(1, 1);
        train.addActivity(TestTrainMotion.of(10, 5));
        TrainPositionOnMap position = train.positionAt(12);

        Rectangle bounds = TrainLayerRenderer.pixelBounds(position, ZoomLevel.CLOSE);

        int margin = ZoomLevel.CLOSE.tileSize() / 2;
        for (int i = 0; i < position.getLength(); i++) {
            IntPoint2D pixel = ZoomLevel.CLOSE.geometry().modelToPixel(position.getP(i));
            Rectangle image = new Rectangle(pixel.x() - margin, pixel.y() - margin, 2 * margin, 2 * margin);
            assertTrue(bounds.contains(image));
        }
    }
}
