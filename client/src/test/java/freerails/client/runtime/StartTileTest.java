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

package freerails.client.runtime;

import freerails.client.viewmodel.TestGame;
import freerails.model.station.Station;
import freerails.model.terrain.TerrainCategory;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests where the map cursor starts.
 */
public class StartTileTest {

    /** Tests that the cursor starts on the station with the highest id. */
    @Test
    public void testStartsOnTheNewestStation() {
        TestGame game = new TestGame();

        assertEquals(new IntPoint2D(30, 10), StartTile.of(game.world, game.player));
    }

    /** Tests that without stations the cursor starts on land near the center of the map. */
    @Test
    public void testStartsOnLandWithoutStations() {
        TestGame game = new TestGame();
        for (Station station : List.copyOf(game.world.getStations(game.player))) {
            game.world.removeStation(game.player, station.getId());
        }

        IntPoint2D tile = StartTile.of(game.world, game.player);

        TerrainCategory category = game.world.getTerrain(game.world.getTile(tile).terrainTypeId()).getCategory();
        assertTrue(category != TerrainCategory.OCEAN && category != TerrainCategory.RIVER);
        IntPoint2D size = game.world.getMapSize();
        assertTrue(Math.abs(tile.x() - size.x() / 2) <= size.x() / 4);
        assertTrue(Math.abs(tile.y() - size.y() / 2) <= size.y() / 4);
    }
}
