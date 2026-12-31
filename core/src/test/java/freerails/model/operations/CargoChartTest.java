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
import freerails.model.cargo.Cargo;
import freerails.model.cargo.CargoCategory;
import freerails.model.cargo.CargoConsumption;
import freerails.model.cargo.CargoConversion;
import freerails.model.cargo.CargoProduction;
import freerails.model.economy.Money;
import freerails.model.operations.CargoChart.Demand;
import freerails.model.operations.CargoChart.Entry;
import freerails.model.operations.CargoChart.Source;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests the cargo chart. */
public class CargoChartTest {

    private static final Cargo GRAIN = new Cargo(3, "Grain", CargoCategory.SLOW_FREIGHT, 1);
    private static final Cargo FOOD = new Cargo(5, "Food", CargoCategory.FAST_FREIGHT, 1);
    private static final Cargo COFFEE = new Cargo(8, "Coffee", CargoCategory.SLOW_FREIGHT, 1);
    private static final Cargo MAIL = new Cargo(9, "Mail", CargoCategory.MAIL, 1);

    /**
     * Creates a terrain type.
     *
     * @param id the id
     * @param productions what it supplies
     * @param conversions what it converts
     * @param consumptions what it demands
     * @return the terrain type
     */
    private static Terrain terrain(int id, List<CargoProduction> productions, List<CargoConversion> conversions,
                                   List<CargoConsumption> consumptions) {
        return new Terrain(id, "Terrain " + id, TerrainCategory.COUNTRY, new Money(1), null, productions, conversions,
                consumptions);
    }

    /** Tests sources, raw materials, demands, products, and cargo without a source or a demand. */
    @Test
    public void testChart() {
        Terrain elevator = terrain(0, List.of(new CargoProduction(3, 160)), List.of(), List.of());
        // The harbor both demands and converts grain, which makes one demand.
        Terrain harbor = terrain(1, List.of(new CargoProduction(5, 40)),
                List.of(new CargoConversion(3, 5, 1), new CargoConversion(8, 5, 1)), List.of(new CargoConsumption(3, 2)));
        Terrain city = terrain(2, List.of(new CargoProduction(9, 10)), List.of(), List.of(new CargoConsumption(5, 4)));
        World world = new World.Builder()
                .setRules(WorldGenerator.minimalWorld().getRules())
                .setMapSize(new IntPoint2D(2, 2))
                .setTerrainTypes(new TreeSet<>(List.of(elevator, harbor, city)))
                .setCargos(new TreeSet<>(List.of(GRAIN, FOOD, COFFEE, MAIL)))
                .build();

        assertEquals(List.of(
                new Entry(GRAIN, List.of(new Source(elevator, 160, List.of())),
                        List.of(new Demand(harbor, 1, List.of(FOOD)))),
                new Entry(FOOD, List.of(new Source(harbor, 40, List.of()), new Source(harbor, 0, List.of(GRAIN, COFFEE))),
                        List.of(new Demand(city, 4, List.of()))),
                new Entry(COFFEE, List.of(), List.of(new Demand(harbor, 1, List.of(FOOD)))),
                new Entry(MAIL, List.of(new Source(city, 10, List.of())), List.of())),
                CargoChart.of(world).entries());
    }
}
