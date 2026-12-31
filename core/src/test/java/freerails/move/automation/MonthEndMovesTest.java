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

package freerails.move.automation;

import freerails.model.WorldGenerator;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.station.Station;
import freerails.model.station.StationSupply;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.station.UpdateStationCargoPolicyMove;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link MonthEndMoves}.
 */
public class MonthEndMovesTest {

    /**
     * Tests station production records the current simulation time.
     */
    @Test
    public void testCargoProductionUsesCurrentSimulationTime() {
        World world = WorldGenerator.defaultWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        world.addPlayer(player);
        int cargoTypeId = world.getCargos().iterator().next().getId();
        Station station = new Station(1, new IntPoint2D(4, 5), "Station", CargoBatchBundle.EMPTY);
        station.setSupply(new StationSupply(Map.of(cargoTypeId, 12)));
        world.addStation(player, station);

        Time creationTime = new Time(42);
        world.getClock().advanceTimeTo(creationTime);
        MonthEndMoves.updateStationCargo(world, move -> move.apply(world));

        CargoBatch batch = new CargoBatch(cargoTypeId, station.getLocation(), creationTime, station.getId());
        assertTrue(station.getCargoBatchBundle().contains(batch));
        assertTrue(station.getCargoBatchBundle().getAmount(batch) > 0);
    }

    /**
     * Tests that a changed supply and demand policy is sent as a move instead of changing the world directly, and
     * that no move is sent once the policy is up to date.
     */
    @Test
    public void testSupplyUpdateSendsMoveWithoutChangingWorldDirectly() {
        World world = WorldGenerator.defaultWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        world.addPlayer(player);
        Station station = new Station(1, new IntPoint2D(4, 5), "Station", CargoBatchBundle.EMPTY);
        world.addStation(player, station);
        TrackType stationTrackType = world.getTrackTypes().stream()
                .filter(TrackType::isStation)
                .findFirst()
                .orElseThrow();
        world.setTile(station.getLocation(), new TerrainTile(0,
                new TrackPiece(TrackConfiguration.from8bitTemplate(1), stationTrackType, player.getId())));
        StationSupply supplyBefore = station.getSupply();

        List<Move> moves = new ArrayList<>();
        MonthEndMoves.updateCargoPolicies(world, moves::add);

        assertEquals(1, moves.size());
        assertTrue(moves.getFirst() instanceof UpdateStationCargoPolicyMove);
        assertSame(supplyBefore, station.getSupply(), "The world must only change through the move.");

        moves.getFirst().apply(world);
        assertNotSame(supplyBefore, station.getSupply());

        moves.clear();
        MonthEndMoves.updateCargoPolicies(world, moves::add);
        assertTrue(moves.isEmpty(), "An unchanged policy must not produce a move.");
    }
}
