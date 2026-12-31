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

import freerails.client.render.TileSetGraphicsAssets;
import freerails.client.render.asset.ZoomLevel;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.model.world.TestTrainMotion;
import freerails.model.world.World;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the drawing of trains from above, into an image.
 */
public class TrainRendererTest {

    /**
     * Tests that a train that just got wagons is drawn on the path of its last movement, which is
     * only as long as the engine: the engine is drawn, and the wagons are left out.
     *
     * @throws Exception if the graphics cannot be loaded
     */
    @Test
    public void testLeavesOutWagonsThatDoNotFitOnThePath() throws Exception {
        ClasspathScenarioSource scenarios = new ClasspathScenarioSource();
        World world = ScenarioWorldInitializer.createWorld(scenarios.load(scenarios.names().getFirst()), List.of("Player"));
        TrainRenderer renderer = new TrainRenderer(new TileSetGraphicsAssets(world));

        int engineType = world.getEngines().iterator().next().getId();
        int wagonType = world.getCargos().iterator().next().getId();
        int[] engine = draw(renderer, new TrainConfiguration(engineType, List.of()));
        int[] withWagons = draw(renderer, new TrainConfiguration(engineType, List.of(wagonType, wagonType)));

        boolean drawn = false;
        for (int i = 0; i < engine.length; i++) {
            drawn |= engine[i] != 0;
            assertEquals(engine[i], withWagons[i]);
        }
        assertTrue(drawn);
    }

    /**
     * Draws a train on a path that has only room for the engine.
     *
     * @param renderer the renderer
     * @param configuration the engine and wagons of the train
     * @return the pixels of the picture
     */
    private static int[] draw(TrainRenderer renderer, TrainConfiguration configuration) {
        Train train = new Train(1, configuration);
        train.addActivity(TestTrainMotion.of(10, 5));
        BufferedImage image = new BufferedImage(600, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        renderer.paintTrain(graphics, train, train.positionAt(12), ZoomLevel.CLOSE);
        graphics.dispose();
        return image.getRGB(0, 0, 600, 100, null, 0, 600);
    }
}
