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

package freerails.client.render.map.overview;

import freerails.client.render.map.MapRenderer;
import freerails.model.economy.Money;
import freerails.model.map.TileTransition;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.model.WorldGenerator;
import freerails.util.color.ARGBColor;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the overview map: its size, the terrain colors, the sea, and the track.
 */
public class OverviewMapRendererTest {

    private static final int CLEAR = 0;
    private static final int OCEAN = 1;
    private static final int CLEAR_COLOR = 0xa8c88c;
    private static final int OCEAN_COLOR = 0x4f7fb0;
    private static final Map<Integer, ARGBColor> COLORS = Map.of(CLEAR, new ARGBColor(0xff000000 | CLEAR_COLOR), OCEAN,
            new ARGBColor(0xff000000 | OCEAN_COLOR));
    /** Pixels per tile. */
    private static final int SCALE = 4;

    private World world;
    private MapRenderer renderer;

    /**
     * Creates a 20 x 10 world of clear terrain with a bay of ocean, drawn at four pixels per tile.
     */
    @BeforeEach
    protected void setUp() {
        World.Builder builder = WorldGenerator.minimalWorldBuilder(new IntPoint2D(20, 10));
        SortedSet<Terrain> terrainTypes = new TreeSet<>();
        terrainTypes.add(new Terrain(CLEAR, "Clear", TerrainCategory.COUNTRY,
                Money.ZERO, Money.ZERO, List.of(), List.of(), List.of()));
        terrainTypes.add(new Terrain(OCEAN, "Ocean", TerrainCategory.OCEAN,
                Money.ZERO, Money.ZERO, List.of(), List.of(), List.of()));
        builder.setTerrainTypes(terrainTypes);
        world = builder.build();
        for (int x = 0; x < 20; x++) {
            for (int y = 0; y < 10; y++) {
                world.setTile(new IntPoint2D(x, y), new TerrainTile(x < 5 && y > 1 && y < 7 ? OCEAN : CLEAR));
            }
        }
        renderer = OverviewMapRenderer.create(world, new IntPoint2D(20 * SCALE, 10 * SCALE), COLORS);
    }

    /**
     * Tests that flat land far from the sea has its terrain color and that the sea is blue.
     */
    @Test
    public void testPaintsTerrainColors() {
        assertEquals(new IntPoint2D(20 * SCALE, 10 * SCALE), renderer.getMapSizeInPixels());

        BufferedImage image = paint();

        assertEquals(CLEAR_COLOR, pixel(image, 15, 5));
        assertTrue(isSea(pixel(image, 1, 4)));
        assertFalse(isSea(pixel(image, 8, 4)));
    }

    /**
     * Tests that a refreshed tile is drawn in its new terrain.
     */
    @Test
    public void testRefreshTileRepaintsChangedTiles() {
        paint();
        for (int x = 12; x < 15; x++) {
            for (int y = 3; y < 6; y++) {
                world.setTile(new IntPoint2D(x, y), new TerrainTile(OCEAN));
                renderer.refreshTile(new IntPoint2D(x, y));
            }
        }

        BufferedImage image = paint();

        assertTrue(isSea(pixel(image, 13, 4)));
        assertEquals(CLEAR_COLOR, pixel(image, 18, 8));
    }

    /**
     * Tests that track is drawn as a dark line through the tiles.
     */
    @Test
    public void testDrawsTrack() {
        TrackType track = new TrackType(0, "standard track", TrackCategory.TRACK, Set.of(), Money.ZERO, Money.ZERO,
                Money.ZERO, Set.of(TerrainCategory.COUNTRY), Set.of());
        TrackConfiguration eastWest = TrackConfiguration.add(TrackConfiguration.getFlatInstance("00000000"),
                TrackConfiguration.add(TileTransition.EAST, TileTransition.WEST));
        for (int x = 10; x < 15; x++) {
            IntPoint2D tile = new IntPoint2D(x, 8);
            world.setTile(tile, world.getTile(tile).withTrackPiece(new TrackPiece(eastWest, track, 0)));
            renderer.refreshTile(tile);
        }

        BufferedImage image = paint();

        assertTrue(brightness(pixel(image, 12, 8)) < 100);
        assertEquals(CLEAR_COLOR, pixel(image, 12, 6));
    }

    /**
     * Tests that the overview fills its space horizontally when the map is wider than the space,
     * and vertically when it is taller, keeping the map's aspect ratio.
     */
    @Test
    public void testFillsTheSpace() {
        assertEquals(new IntPoint2D(40, 20),
                OverviewMapRenderer.create(world, new IntPoint2D(40, 40), COLORS).getMapSizeInPixels());
        assertEquals(new IntPoint2D(40, 20),
                OverviewMapRenderer.create(world, new IntPoint2D(100, 20), COLORS).getMapSizeInPixels());
        assertEquals(new IntPoint2D(484, 242),
                OverviewMapRenderer.create(world, OverviewMapRenderer.SPACE, COLORS).getMapSizeInPixels());
    }

    /**
     * Returns the color at the center of a tile, without alpha.
     *
     * @param image the image
     * @param x the column of the tile
     * @param y the row of the tile
     * @return the color
     */
    private static int pixel(BufferedImage image, int x, int y) {
        return image.getRGB(x * SCALE + SCALE / 2, y * SCALE + SCALE / 2) & 0xffffff;
    }

    /**
     * Returns whether a color is the blue of the sea.
     *
     * @param color the color
     * @return whether it is
     */
    private static boolean isSea(int color) {
        int r = color >> 16 & 0xff;
        int g = color >> 8 & 0xff;
        int b = color & 0xff;
        return b > r + 40 && b > g + 20;
    }

    /**
     * Returns the brightness of a color, from 0 to 255.
     *
     * @param color the color
     * @return the brightness
     */
    private static int brightness(int color) {
        return ((color >> 16 & 0xff) + (color >> 8 & 0xff) + (color & 0xff)) / 3;
    }

    /**
     * Paints the overview into a new image the way the map view does.
     *
     * @return the painted image
     */
    private BufferedImage paint() {
        IntPoint2D size = renderer.getMapSizeInPixels();
        BufferedImage image = new BufferedImage(size.x(), size.y(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            renderer.paintBackgroundRect(g);
        } finally {
            g.dispose();
        }
        return image;
    }
}
