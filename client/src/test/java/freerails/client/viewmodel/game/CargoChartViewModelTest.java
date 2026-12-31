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

package freerails.client.viewmodel.game;

import freerails.client.viewmodel.TestGame;
import freerails.client.viewmodel.game.CargoChartViewModel.CargoBlock;
import freerails.client.viewmodel.game.CargoChartViewModel.DemandRow;
import freerails.client.viewmodel.game.CargoChartViewModel.SourceRow;
import freerails.model.cargo.Cargo;
import freerails.model.cargo.CargoCategory;
import freerails.model.economy.Money;
import freerails.model.operations.CargoChart;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the texts of the cargo chart. */
public class CargoChartViewModelTest {

    private static final Cargo WOOD = new Cargo(0, "Wood", CargoCategory.SLOW_FREIGHT, 1);
    private static final Cargo SUGAR = new Cargo(1, "Sugar", CargoCategory.SLOW_FREIGHT, 1);
    private static final Cargo GOODS = new Cargo(2, "Goods", CargoCategory.FAST_FREIGHT, 1);

    private Locale locale;

    /** Fixes the decimal separator. */
    @BeforeEach
    protected void setUp() {
        locale = Locale.getDefault();
        Locale.setDefault(Locale.US);
    }

    /** Restores the locale. */
    @AfterEach
    protected void tearDown() {
        Locale.setDefault(locale);
    }

    /**
     * Creates a terrain type.
     *
     * @param name the name
     * @return the terrain type
     */
    private static Terrain terrain(String name) {
        return new Terrain(0, name, TerrainCategory.INDUSTRY, new Money(1), null, List.of(), List.of(), List.of());
    }

    /** Tests the rates, the lists of cargo, and the readable place names. */
    @Test
    public void testTexts() {
        CargoBlock block = CargoChartViewModel.block(new CargoChart.Entry(GOODS,
                List.of(new CargoChart.Source(terrain("Sugar_Plant."), 10, List.of()),
                        new CargoChart.Source(terrain("Food_Proc._Plant"), 0, List.of(GOODS, WOOD, SUGAR))),
                List.of(new CargoChart.Demand(terrain("City"), 2, List.of()),
                        new CargoChart.Demand(terrain("Factory"), 1, List.of(WOOD, SUGAR)))));

        assertEquals(new CargoBlock(2, "Goods",
                List.of(new SourceRow("", "Sugar Plant", "0.25"),
                        new SourceRow("Goods, Wood or Sugar", "Food Proc. Plant", "as delivered")),
                List.of(new DemandRow("City", "2", ""), new DemandRow("Factory", "1", "Wood, Sugar"))), block);
    }

    /** Tests cargo that nothing supplies or demands. */
    @Test
    public void testNoSourceAndNoDemand() {
        assertEquals(new CargoBlock(0, "Wood", List.of(new SourceRow("", "not supplied", "")),
                List.of(new DemandRow("not demanded", "", ""))),
                CargoChartViewModel.block(new CargoChart.Entry(WOOD, List.of(), List.of())));
    }

    /** Tests that the chart of a game has every cargo type. */
    @Test
    public void testOpen() {
        TestGame game = new TestGame();
        List<CargoBlock> shown = new ArrayList<>();
        new CargoChartViewModel(game.queries, TestGame.UI, game.errors::add).open(shown::addAll);
        assertEquals(game.world.getCargos().stream().map(Cargo::getName).toList(),
                shown.stream().map(CargoBlock::name).toList());
        assertTrue(game.errors.isEmpty());
    }
}
