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

import freerails.client.service.game.StationSummary;
import freerails.client.viewmodel.TestGame;
import freerails.client.format.MoneyFormatter;
import freerails.model.cargo.CargoBatch;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.operations.StationRevenue;
import freerails.model.simulation.Time;
import freerails.util.geometry.IntPoint2D;
import javafx.collections.ListChangeListener;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests the station list: the rows the game gives it and the selected station.
 */
public class StationListViewModelTest {

    private static final StationSummary FIRST = summary(0, new IntPoint2D(10, 10));
    private static final StationSummary SECOND = summary(1, new IntPoint2D(20, 10));

    /**
     * The test game's three terminals are listed with their type, no waiting cargo, and no
     * revenue.
     */
    @Test
    public void testStationSummariesOfTheGame() {
        TestGame game = new TestGame();
        List<StationSummary> summaries = game.queries.stationSummaries().join();
        assertEquals(3, summaries.size());
        assertEquals(new IntPoint2D(10, 10), summaries.getFirst().location());
        for (StationSummary station : summaries) {
            assertEquals("Terminal", station.type());
            assertEquals(StationRevenue.NONE, station.revenue());
            assertEquals(station.waitingCarLoads() == 0, station.waiting().isEmpty());
        }
    }

    /** The type and the waiting cargo of a station are shown with their names. */
    @Test
    public void testTypeAndWaitingTexts() {
        StationSummary station = new StationSummary(1, "Lima", "Depot", new IntPoint2D(1, 1), 8,
                List.of(new StationSummary.Waiting("Mail", 3), new StationSummary.Waiting("Coal", 5)),
                StationRevenue.NONE);
        assertEquals("Depot", StationListViewModel.typeText(station));
        assertEquals("Mail 3, Coal 5", StationListViewModel.waitingText(station));
    }

    /**
     * A delivery shows as money at the station it reached and at the one it came from.
     */
    @Test
    public void testRevenueTexts() {
        TestGame game = new TestGame();
        game.world.addTransaction(game.player, new CargoDeliveryTransaction(new Money(1500),
                game.world.getClock().getCurrentTime(), 40, 2, 0, new CargoBatch(0, IntPoint2D.ZERO, Time.ZERO, 0)));
        List<StationSummary> summaries = game.queries.stationSummaries().join();
        String nothing = MoneyFormatter.format(Money.ZERO);
        String revenue = MoneyFormatter.format(new Money(1500));

        assertEquals(List.of(nothing, nothing, revenue),
                summaries.stream().map(StationListViewModel::deliveredText).toList());
        assertEquals(List.of(revenue, nothing, nothing),
                summaries.stream().map(StationListViewModel::pickedUpText).toList());
    }

    /**
     * The selected station stays selected while it exists, and its tile is known.
     */
    @Test
    public void testSelectionKeptWhileTheStationExists() {
        StationListViewModel list = new StationListViewModel();
        list.show(List.of(FIRST, SECOND));
        list.selectedStationProperty().set(1);
        assertEquals(Optional.of(SECOND.location()), list.selectedLocation());

        list.show(List.of(SECOND, summary(2, new IntPoint2D(30, 10))));
        assertEquals(Integer.valueOf(1), list.selectedStationProperty().get());

        list.show(List.of(FIRST));
        assertNull(list.selectedStationProperty().get());
        assertEquals(Optional.empty(), list.selectedLocation());
    }

    /**
     * Equal rows do not change the list, so the table is not redrawn.
     */
    @Test
    public void testNoChangeForEqualRows() {
        StationListViewModel list = new StationListViewModel();
        list.show(List.of(FIRST, SECOND));
        int[] changes = {0};
        list.stations().addListener((ListChangeListener<StationSummary>) change -> changes[0]++);
        list.show(List.of(FIRST, SECOND));
        assertEquals(0, changes[0]);
    }

    /**
     * Moving onto a station's tile selects it; other tiles keep the selection.
     */
    @Test
    public void testSelectAt() {
        StationListViewModel list = new StationListViewModel();
        list.show(List.of(FIRST, SECOND));
        list.selectAt(new IntPoint2D(20, 10));
        assertEquals(Integer.valueOf(1), list.selectedStationProperty().get());
        list.selectAt(new IntPoint2D(5, 5));
        assertEquals(Integer.valueOf(1), list.selectedStationProperty().get());
    }

    /**
     * Creates a row.
     *
     * @param id the station's id
     * @param location the station's tile
     * @return the row
     */
    private static StationSummary summary(int id, IntPoint2D location) {
        return new StationSummary(id, "Station " + id, "Terminal", location, 0, List.of(), StationRevenue.NONE);
    }
}
