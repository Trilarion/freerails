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

package freerails.move.station;

import freerails.model.WorldGenerator;
import freerails.model.cargo.Cargo;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.move.AbstractMoveTestCase;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests updating the cargo policy of a station.
 */
public class UpdateStationCargoPolicyMoveTest extends AbstractMoveTestCase {

    private static final int STATION_ID = 0;
    private final IntPoint2D location = new IntPoint2D(4, 5);
    private int cargoId;
    private int unknownCargoId;

    /**
     * Adds a station of the test player.
     * @throws Exception if the operation fails.
     */
    @BeforeEach
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        getWorld().addStation(WorldGenerator.TEST_PLAYER,
                new Station(STATION_ID, location, "Central", CargoBatchBundle.EMPTY));
        cargoId = getWorld().getCargos().iterator().next().getId();
        unknownCargoId = getWorld().getCargos().stream().mapToInt(Cargo::getId).max().orElse(0) + 1;
    }

    /**
     * Tests that the supply and demand of the station are replaced and nothing else changes.
     */
    @Test
    public void testUpdatesSupplyAndDemand() {
        StationSupply supply = new StationSupply(Map.of(cargoId, 12));
        StationDemand demand = new StationDemand(Set.of(cargoId));
        UpdateStationCargoPolicyMove move =
                new UpdateStationCargoPolicyMove(WorldGenerator.TEST_PLAYER, STATION_ID, supply, demand);
        assertEquals(MoveStatus.OK, move.applicable(getWorld()));
        move.apply(getWorld());

        Station station = getWorld().getStation(WorldGenerator.TEST_PLAYER, STATION_ID);
        assertEquals(supply, station.getSupply());
        assertEquals(demand, station.getDemandForCargo());
        assertEquals(location, station.getLocation());
        assertEquals("Central", station.getStationName());
        assertEquals(CargoBatchBundle.EMPTY, station.getCargoBatchBundle());
    }

    /**
     * Tests that the move is created from a station with the station's identifier and policy.
     */
    @Test
    public void testCreatesMoveFromStation() {
        Station station = new Station(STATION_ID, location, "Other name", CargoBatchBundle.EMPTY);
        station.setSupply(new StationSupply(Map.of(cargoId, 3)));
        station.setDemandForCargo(new StationDemand(Set.of(cargoId)));

        assertEquals(new UpdateStationCargoPolicyMove(WorldGenerator.TEST_PLAYER, STATION_ID,
                        station.getSupply(), station.getDemandForCargo()),
                UpdateStationCargoPolicyMove.of(WorldGenerator.TEST_PLAYER, station));
    }

    /**
     * Tests that the station must exist and the policy may only name known cargo types.
     */
    @Test
    public void testRequiresStationAndKnownCargo() {
        StationSupply noSupply = new StationSupply(Map.of());
        StationDemand noDemand = new StationDemand(Set.of());

        assertMoveNotApplicable(new UpdateStationCargoPolicyMove(WorldGenerator.TEST_PLAYER, STATION_ID + 1,
                noSupply, noDemand));
        assertMoveNotApplicable(new UpdateStationCargoPolicyMove(WorldGenerator.TEST_PLAYER, STATION_ID,
                new StationSupply(Map.of(unknownCargoId, 1)), noDemand));
        assertMoveNotApplicable(new UpdateStationCargoPolicyMove(WorldGenerator.TEST_PLAYER, STATION_ID,
                noSupply, new StationDemand(Set.of(unknownCargoId))));
        assertMoveApplicable(new UpdateStationCargoPolicyMove(WorldGenerator.TEST_PLAYER, STATION_ID,
                noSupply, noDemand));
    }

    /**
     * Tests that the move survives serialization.
     */
    @Test
    public void testSurvivesSerialization() {
        assertSurvivesSerialisation(new UpdateStationCargoPolicyMove(WorldGenerator.TEST_PLAYER, STATION_ID,
                new StationSupply(Map.of(cargoId, 1)), new StationDemand(Set.of(cargoId))));
    }
}
