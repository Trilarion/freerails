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

/*
 *
 */
package freerails.model.terrain;

import freerails.model.cargo.CargoConsumption;
import freerails.model.cargo.CargoConversion;
import freerails.model.cargo.CargoProduction;
import freerails.model.economy.Money;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;

import java.util.Objects;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests terrain type behavior.
 */
public class TerrainTypeTest {

    /**
     * Tests tile type impl behavior.
     */
    @Test
    public void testTileTypeImpl() {
        List<CargoProduction> productions = asList(new CargoProduction(69, 10));
        List<CargoConsumption> consumptions = asList(new CargoConsumption(4, 4), new CargoConsumption(4, 5));
        List<CargoConversion> conversions1 = asList(new CargoConversion(50, 30, 1));

        TestUtils.assertCloneBySerializationBehavesWell(productions.getFirst());
        TestUtils.assertCloneBySerializationBehavesWell(consumptions.getFirst());
        TestUtils.assertCloneBySerializationBehavesWell(conversions1.getFirst());

        Terrain terrainType1 = new Terrain(1, "Grassland", TerrainCategory.COUNTRY, new Money(100), new Money(10), productions, conversions1, consumptions);

        TestUtils.assertCloneBySerializationBehavesWell(terrainType1);
    }

    /**
     * Tests construction costs have separate purposes behavior.
     */
    @Test
    public void testConstructionCostsHaveSeparatePurposes() {
        Terrain terrain = new Terrain(1, "Factory", TerrainCategory.INDUSTRY,
                new Money(1000), new Money(600000), List.of(), List.of(), List.of());

        assertEquals(new Money(1000), terrain.getTrackConstructionCostPerMile());
        assertEquals(new Money(600000), terrain.getIndustryBuildCost());
    }

    /**
     * Tests cargo policies are copied and cannot be changed through getters behavior.
     */
    @Test
    public void testCargoPoliciesAreCopiedAndCannotBeChangedThroughGetters() {
        List<CargoProduction> productions =
                new ArrayList<>(List.of(new CargoProduction(1, 2)));
        List<CargoConversion> conversions = new ArrayList<>(List.of(new CargoConversion(1, 2, 0.5)));
        List<CargoConsumption> consumptions =
                new ArrayList<>(List.of(new CargoConsumption(2, 3)));
        Terrain terrain = new Terrain(1, "Grassland", TerrainCategory.COUNTRY,
                Money.ZERO, Money.ZERO, productions, conversions, consumptions);

        productions.clear();
        productions.add(new CargoProduction(4, 5));
        conversions.clear();
        consumptions.clear();

        assertEquals(List.of(new CargoProduction(1, 2)), terrain.getProductions());
        assertEquals(List.of(new CargoConversion(1, 2, 0.5)), terrain.getConversions());
        assertEquals(List.of(new CargoConsumption(2, 3)), terrain.getConsumptions());
        assertThrowsUnsupportedOperation(() -> terrain.getProductions().clear());
        assertThrowsUnsupportedOperation(() -> terrain.getConversions().clear());
        assertThrowsUnsupportedOperation(() -> terrain.getConsumptions().clear());
    }

    /**
     * Tests that a terrain type has one variant unless more are given, and needs at least one.
     */
    @Test
    public void testVariants() {
        Terrain single = new Terrain(1, "Grassland", TerrainCategory.COUNTRY,
                Money.ZERO, Money.ZERO, List.of(), List.of(), List.of());
        Terrain varied = new Terrain(1, "Grassland", TerrainCategory.COUNTRY,
                Money.ZERO, Money.ZERO, List.of(), List.of(), List.of(), 3);

        assertEquals(1, single.getVariants());
        assertEquals(3, varied.getVariants());
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new Terrain(1, "Grassland",
                TerrainCategory.COUNTRY, Money.ZERO, Money.ZERO, List.of(), List.of(), List.of(), 0));
    }

    /**
     * Asserts throws unsupported operation.
     * @param action the action to use in the test.
     */
    private static void assertThrowsUnsupportedOperation(Runnable action) {
        TestUtils.assertThrows(UnsupportedOperationException.class, action::run);
    }

    /**
     * Performs as list.
     * @param e the e to use in the test.
     * @return the result of as list.
     */
    @SafeVarargs
    public static <E> List<E> asList(E... e) {
        Objects.requireNonNull(e);
        return List.of(e);
    }


}
