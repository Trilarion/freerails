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

package freerails.model.operations;

import freerails.model.WorldGenerator;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.cargo.WagonLoad;
import freerails.model.simulation.Time;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the per-cargo figures of {@link StationCargoSummary}.
 */
public class StationCargoSummaryTest {

    /**
     * Tests that only demanded, supplied, or waiting cargo types are listed, in the world's
     * cargo order, and that amounts are converted to full car loads.
     */
    @Test
    public void testListsDemandedSuppliedAndWaitingCargo() {
        World world = WorldGenerator.testWorld(true);
        int units = WagonLoad.UNITS_OF_CARGO_PER_WAGON;
        IntPoint2D location = new IntPoint2D(4, 5);
        CargoBatchBundle waiting = new CargoBatchBundle();
        waiting.addCargo(new CargoBatch(3, location, Time.ZERO, 0), 2 * units + 1);
        waiting.addCargo(new CargoBatch(2, location, Time.ZERO, 0), units - 1);
        Station station = new Station(0, location, "Central", waiting);
        station.setDemandForCargo(new StationDemand(Set.of(1)));
        station.setSupply(new StationSupply(Map.of(3, 5 * units, 4, 0)));

        StationCargoSummary summary = StationCargoSummary.of(world, station);

        assertEquals(List.of(
                new StationCargoSummary.CargoLine(world.getCargo(1), true, 0, 0),
                new StationCargoSummary.CargoLine(world.getCargo(2), false, 0, units - 1),
                new StationCargoSummary.CargoLine(world.getCargo(3), false, 5 * units, 2 * units + 1)),
                summary.cargos());
        assertEquals(0, summary.cargos().get(1).waitingCarLoads());
        assertEquals(5, summary.cargos().get(2).supplyCarLoadsPerYear());
        assertEquals(2, summary.cargos().get(2).waitingCarLoads());
    }
}
