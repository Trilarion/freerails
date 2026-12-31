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

package freerails.client.render.terrain;

import freerails.client.render.asset.ZoomLevel;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.economy.Money;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests which kind a terrain type is drawn as.
 */
public class TerrainKindTest {

    /** Tests that every terrain type of the game has a kind of its own. */
    @Test
    public void testEveryTerrainTypeHasAKind() {
        Set<TerrainKind> kinds = new HashSet<>();
        for (Terrain terrain : new TerrainFixture().world.getTerrains()) {
            assertTrue(kinds.add(TerrainKind.of(terrain)), terrain.getName());
        }
        assertEquals(TerrainKind.values().length, kinds.size());
    }

    /** Tests that an unknown terrain type is drawn by its category. */
    @Test
    public void testUnknownTypeIsDrawnByItsCategory() {
        assertEquals(TerrainKind.OCEAN, TerrainKind.of(unknown(TerrainCategory.OCEAN)));
        assertEquals(TerrainKind.RIVER, TerrainKind.of(unknown(TerrainCategory.RIVER)));
        assertEquals(TerrainKind.HILLS, TerrainKind.of(unknown(TerrainCategory.HILL)));
        assertEquals(TerrainKind.CLEAR, TerrainKind.of(unknown(TerrainCategory.COUNTRY)));
        for (TerrainCategory category : TerrainCategory.values()) {
            assertNotNull(TerrainKind.of(unknown(category)));
        }
    }

    /** Tests that a tile has the same size everywhere the blocks rely on it. */
    @Test
    public void testBlocksHaveWholeTiles() {
        for (ZoomLevel zoom : ZoomLevel.values()) {
            assertEquals(BlockFrame.SIZE, BlockFrame.tilesPerBlock(zoom) * zoom.tileSize());
        }
        assertEquals(BlockFrame.TILE, ZoomLevel.CLOSE.tileSize());
    }

    /**
     * Returns a terrain type the client has no drawing for.
     *
     * @param category its category
     * @return the type
     */
    private static Terrain unknown(TerrainCategory category) {
        return new Terrain(99, "Moon", category, new Money(1), null, List.of(), List.of(), List.of());
    }
}
