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

import freerails.model.simulation.Time;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.model.WorldGenerator;
import freerails.model.cargo.Cargo;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.cargo.CargoCategory;
import freerails.model.cargo.WagonLoad;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.station.Station;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests cargo utility calculations. */
public class CargoHandlingTest {

    /**
     * Tests car loads are grouped by category and partial loads are omitted.
     */
    @Test
    public void testCalculateCarLoadsGroupsCompleteLoadsByCategory() {
        World base = WorldGenerator.minimalWorld();
        SortedSet<Cargo> cargos = new TreeSet<>();
        cargos.add(new Cargo(7, "Mail", CargoCategory.MAIL, 1));
        cargos.add(new Cargo(90, "Coal", CargoCategory.BULK_FREIGHT, 2));
        World world = new World.Builder()
                .setRules(base.getRules())
                .setMapSize(new IntPoint2D(2, 2))
                .setTerrainTypes(new TreeSet<>(base.getTerrains()))
                .setCargos(cargos)
                .build();

        CargoBatchBundle bundle = new CargoBatchBundle();
        bundle.addCargo(new CargoBatch(7, IntPoint2D.ZERO, new Time(0), 0),
                WagonLoad.UNITS_OF_CARGO_PER_WAGON - 1);
        bundle.addCargo(new CargoBatch(90, IntPoint2D.ZERO, new Time(0), 0),
                WagonLoad.UNITS_OF_CARGO_PER_WAGON - 1);
        bundle.addCargo(new CargoBatch(90, new IntPoint2D(1, 0), new Time(1), 0),
                1);

        Map<CargoCategory, List<Integer>> carLoads = CargoHandling.calculateCarLoads(world, bundle);

        assertEquals(List.of(), carLoads.get(CargoCategory.MAIL));
        assertEquals(List.of(90), carLoads.get(CargoCategory.BULK_FREIGHT));
        for (CargoCategory category : CargoCategory.values()) {
            if (category != CargoCategory.MAIL && category != CargoCategory.BULK_FREIGHT) {
                assertEquals(List.of(), carLoads.get(category));
            }
        }
    }

    /**
     * Tests that each delivered cargo batch earns one transaction for the delivering train.
     */
    @Test
    public void testDeliveryTransactionsPayEachBatch() {
        World world = WorldGenerator.minimalWorld();
        Station station = new Station(4, new IntPoint2D(10, 0), "Destination", CargoBatchBundle.EMPTY);
        CargoBatch near = new CargoBatch(0, new IntPoint2D(9, 0), new Time(0), 1);
        CargoBatch far = new CargoBatch(0, IntPoint2D.ZERO, new Time(0), 2);
        CargoBatchBundle delivered = new CargoBatchBundle();
        delivered.addCargo(near, 30);
        delivered.addCargo(far, 50);

        List<CargoDeliveryTransaction> transactions = CargoHandling.deliveryTransactions(world, station, 3, delivered);

        assertEquals(2, transactions.size());
        for (CargoDeliveryTransaction transaction : transactions) {
            CargoBatch batch = transaction.getCargoBatch();
            int amount = delivered.getAmount(batch);
            assertEquals(amount, transaction.getQuantity());
            assertEquals(batch.deliveryEarnings(station.getLocation(), amount), transaction.getAmount());
            assertEquals(4, transaction.getStationId());
            assertEquals(3, transaction.getTrainId());
            assertEquals(world.getClock().getCurrentTime(), transaction.getTime());
            assertEquals(TransactionCategory.CARGO_DELIVERY, transaction.getCategory());
        }
    }

    /**
     * Tests that a stop without delivered cargo earns nothing.
     */
    @Test
    public void testDeliveryTransactionsWithoutCargo() {
        World world = WorldGenerator.minimalWorld();
        Station station = new Station(4, IntPoint2D.ZERO, "Destination", CargoBatchBundle.EMPTY);
        assertEquals(List.of(), CargoHandling.deliveryTransactions(world, station, 3, new CargoBatchBundle()));
    }
}
