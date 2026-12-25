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
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.render;

import freerails.client.render.asset.ImageLoader;
import freerails.client.render.asset.ZoomLevel;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.terrain.Terrain;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tests that the graphics of the game are complete and how strips are cut into tiles.
 */
public class TileSetGraphicsAssetsTest extends TestCase {

    /**
     * Tests that every terrain type, engine, cargo, and track type of the bundled scenarios has its
     * graphics.
     * @throws IOException if a scenario or an image cannot be loaded
     */
    public void testBundledScenariosHaveAllGraphics() throws IOException {
        ClasspathScenarioSource scenarios = new ClasspathScenarioSource();
        for (String name : scenarios.names()) {
            World world = ScenarioWorldInitializer.createWorld(scenarios.load(name), List.of("Player"));
            // Fails if an image is missing or has the wrong number of tiles.
            assertTrue(new TileSetGraphicsAssets(world).validate(world));
        }
    }

    /**
     * Tests that the map shows the variant of a tile and that no two variants of a terrain type
     * look the same.
     * @throws IOException if a scenario or an image cannot be loaded
     */
    public void testVariantsLookDifferent() throws IOException {
        World world = ScenarioWorldInitializer.createWorld(
                new ClasspathScenarioSource().load("Small South America"), List.of("Player"));
        TileSetGraphicsAssets assets = new TileSetGraphicsAssets(world);
        IntPoint2D location = new IntPoint2D(5, 5);
        int size = ZoomLevel.CLOSE.tileSize();
        for (Terrain terrain : world.getTerrains()) {
            Set<List<Integer>> pictures = new HashSet<>();
            for (int variant = 0; variant < terrain.getVariants(); variant++) {
                world.setTile(location, new TerrainTile(null, terrain.getId(), variant));
                BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
                assets.getTileRendererList().getTileRenderer(terrain.getId())
                        .render(image.getGraphics(), ZoomLevel.CLOSE, IntPoint2D.ZERO, location, world);
                pictures.add(Arrays.stream(image.getRGB(0, 0, size, size, null, 0, size)).boxed().toList());
            }
            assertEquals(terrain.getName(), terrain.getVariants(), pictures.size());
        }
    }

    /**
     * Tests that a strip is cut into its tiles from left to right.
     * @throws IOException if the strip cannot be cut
     */
    public void testStripIsCutIntoTiles() throws IOException {
        BufferedImage strip = new BufferedImage(6, 2, BufferedImage.TYPE_INT_ARGB);
        int[] colors = {0xff102030, 0xff405060, 0xff708090};
        for (int x = 0; x < 6; x++) {
            strip.setRGB(x, 0, colors[x / 2]);
            strip.setRGB(x, 1, colors[x / 2]);
        }
        ImageLoader imageLoader = new ImageLoader(ImageLoader.GRAPHICS_PATH);
        imageLoader.setImage("strip.png", strip);

        Image[] tiles = imageLoader.getStrip("strip.png");

        assertEquals(3, tiles.length);
        for (int i = 0; i < 3; i++) {
            assertEquals(2, tiles[i].getWidth(null));
            assertEquals(colors[i], ((BufferedImage) tiles[i]).getRGB(0, 0));
            assertEquals(colors[i], ((BufferedImage) tiles[i]).getRGB(1, 1));
        }
    }

    /** Tests that an image that does not consist of square tiles is refused. */
    public void testStripNeedsSquareTiles() {
        ImageLoader imageLoader = new ImageLoader(ImageLoader.GRAPHICS_PATH);
        imageLoader.setImage("strip.png", new BufferedImage(5, 2, BufferedImage.TYPE_INT_ARGB));
        try {
            imageLoader.getStrip("strip.png");
            fail("An IOException is expected.");
        } catch (IOException expected) {
            // expected
        }
    }
}
