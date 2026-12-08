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

import freerails.client.service.game.GameQueries.Choice;
import freerails.client.service.game.GameQueries.StationChoice;
import freerails.client.viewmodel.TestGame;
import freerails.model.train.schedule.TrainOrder;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.util.List;

/**
 * Tests the commands that change a train's schedule.
 */
public class TrainOrdersViewModelTest extends TestCase {

    private TestGame game;
    private TrainOrdersViewModel orders;

    /**
     * Reads the schedule of train 0, which goes to station 2 and then to station 0.
     *
     * @throws Exception if the set up fails
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        game = new TestGame();
        orders = new TrainOrdersViewModel(0, game.actions, game.queries, TestGame.UI, game.errors::add);
        orders.refresh();
    }

    /**
     * Returns the stations of the stops.
     *
     * @return the station ids
     */
    private List<Integer> stops() {
        return orders.orders().stream().map(TrainOrder::getStationId).toList();
    }

    /** Tests that the schedule is read and the current stop selected. */
    public void testReadsTheSchedule() {
        assertEquals(List.of(2, 0), stops());
        assertEquals(0, orders.selectedIndexProperty().get());
        String station = game.world.getStation(game.player, 2).getStationName();
        assertEquals(station + " — KEEP_CONSIST", orders.describe(orders.orders().getFirst()));
    }

    /** Tests adding a stop and an urgent stop. */
    public void testAddsStops() {
        StationChoice station = new StationChoice(1, "Station 1", new IntPoint2D(20, 10));

        orders.addStop(station, false);
        assertEquals(List.of(2, 0, 1), stops());

        orders.addStop(station, true);
        assertEquals(4, orders.orders().size());
        assertTrue(orders.orders().stream().anyMatch(TrainOrder::isOneShot));
        assertTrue(game.errors.isEmpty());
    }

    /** Tests changing, moving, and removing the selected stop. */
    public void testChangesTheSelectedStop() {
        orders.selectedIndexProperty().set(0);
        orders.changeStation(new StationChoice(1, "Station 1", new IntPoint2D(20, 10)));
        assertEquals(List.of(1, 0), stops());

        orders.selectedIndexProperty().set(0);
        orders.moveDown();
        assertEquals(List.of(0, 1), stops());

        orders.selectedIndexProperty().set(1);
        orders.removeStop();
        assertEquals(List.of(0), stops());
        assertTrue(game.errors.isEmpty());
    }

    /** Tests the wagons of the selected stop. */
    public void testChangesTheWagons() {
        orders.selectedIndexProperty().set(1);
        orders.addWagon(new Choice(0, "Mail"));
        TrainOrder order = orders.orders().get(1);
        assertEquals(TrainOrder.LoadingPolicy.SPECIFIED_CONSIST, order.getLoadingPolicy());
        assertEquals(List.of(0), order.getConsist());

        orders.selectedIndexProperty().set(1);
        orders.toggleWait();
        assertTrue(orders.orders().get(1).isWaitUntilFull());

        orders.selectedIndexProperty().set(1);
        orders.removeLastWagon();
        assertTrue(orders.orders().get(1).getConsist().isEmpty());
        assertFalse(orders.orders().get(1).isWaitUntilFull());
        assertTrue(game.errors.isEmpty());
    }

    /** Tests that the commands of the selected stop need a selection. */
    public void testNeedsASelection() {
        orders.selectedIndexProperty().set(-1);

        orders.goTo();

        assertEquals(List.of("Select a train stop first."), game.errors);
    }

    /** Tests that a rejected change is shown and changes nothing. */
    public void testShowsWhyAChangeFails() {
        orders.selectedIndexProperty().set(0);

        orders.removeLastWagon();

        assertEquals(List.of("The selected stop has no specified wagons."), game.errors);
        assertEquals(List.of(2, 0), stops());
    }
}
