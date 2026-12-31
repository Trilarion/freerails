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
import freerails.client.service.game.TrainConsist;
import freerails.model.train.schedule.ScheduleState;
import freerails.move.Move;
import freerails.move.automation.BuildTrainMoves;
import freerails.model.train.schedule.TrainOrder;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TileTransition;
import freerails.model.train.Train;
import freerails.client.service.game.CargoChoice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the train report: what it shows of a train, the commands that change the schedule, and
 * stepping through the trains.
 */
public class TrainReportViewModelTest {

    private TestGame game;
    private TrainReportViewModel orders;

    /**
     * Reads the schedule of train 0, which goes to station 2 and then to station 0.
     *
     * @throws Exception if the set up fails
     */
    @BeforeEach
    protected void setUp() throws Exception {

        game = new TestGame();
        orders = new TrainReportViewModel(0, game.actions, game.queries, TestGame.UI, game.errors::add);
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
    @Test
    public void testReadsTheSchedule() {
        assertEquals(List.of(2, 0), stops());
        assertEquals(0, orders.selectedIndexProperty().get());
        String station = game.world.getStation(game.player, 2).getStationName();
        assertEquals(station + " — keep consist", orders.describe(orders.orders().getFirst()));
    }

    /** Tests adding a stop and an urgent stop. */
    @Test
    public void testAddsStops() {
        orders.selectStationForNewStop(false, choice -> {
            assertEquals("Stop 3 (new)", choice.title());
            assertEquals(1, choice.selectedProperty().get().choice().id(), "A station without a stop comes first.");
            choice.accept();
        });
        assertEquals(List.of(2, 0, 1), stops());

        orders.selectStationForNewStop(true, choice -> {
            assertEquals("Stop 1 (urgent)", choice.title());
            choice.accept();
        });
        assertTrue(orders.orders().getFirst().isOneShot());
        assertEquals(4, orders.orders().size());
        assertTrue(orders.orders().stream().anyMatch(TrainOrder::isOneShot));
        assertTrue(game.errors.isEmpty());
    }

    /** Tests changing, moving, and removing the selected stop. */
    @Test
    public void testChangesTheSelectedStop() {
        orders.selectedIndexProperty().set(0);
        orders.selectStationForSelectedStop(choice -> {
            choice.move(TileTransition.WEST);
            choice.accept();
        });
        assertEquals(List.of(1, 0), stops());

        orders.selectedIndexProperty().set(0);
        orders.moveDown();
        assertEquals(List.of(0, 1), stops());

        orders.selectedIndexProperty().set(1);
        orders.removeStop();
        assertEquals(List.of(0), stops());
        assertTrue(game.errors.isEmpty());
    }

    /** Tests that no other stop is changed if the schedule changes during the choice. */
    @Test
    public void testRefusesAStationForAChangedSchedule() {
        orders.selectStationForNewStop(true, SelectStationViewModel::accept);
        orders.selectedIndexProperty().set(1);
        orders.selectStationForSelectedStop(choice -> {
            // The train reaches the urgent stop, which ends it.
            Train train = game.world.getTrain(game.player, 0);
            train.setSchedule(new ScheduleState(train.getSchedule()).gotoNextStation());
            orders.refresh();
            choice.move(TileTransition.WEST);
            choice.accept();
        });

        assertEquals(List.of(2, 0), stops());
        assertEquals(1, game.errors.size());
        assertTrue(game.errors.getFirst().startsWith("The schedule changed"));
    }

    /** Tests the wagons of the selected stop. */
    @Test
    public void testChangesTheWagons() {
        orders.selectedIndexProperty().set(1);
        orders.addWagon(new CargoChoice(0, "Mail"));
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

    /** Tests moving a stop up and choosing what happens to the wagons there. */
    @Test
    public void testMovesUpAndChangesThePolicy() {
        orders.selectedIndexProperty().set(1);
        orders.moveUp();
        assertEquals(List.of(0, 2), stops());

        orders.selectedIndexProperty().set(1);
        orders.addWagon(new CargoChoice(0, "Mail"));
        orders.selectedIndexProperty().set(1);
        orders.toggleWait();
        orders.selectedIndexProperty().set(1);
        orders.autoConsist();
        assertEquals(TrainOrder.autoConsist(2), orders.orders().get(1), "The wagons and the waiting are gone.");
        orders.selectedIndexProperty().set(1);
        orders.keepConsist();
        assertEquals(TrainOrder.keepConsist(2), orders.orders().get(1));
        assertEquals(List.of(), game.errors);
    }

    /** Tests that the commands of the selected stop need a selection. */
    @Test
    public void testNeedsASelection() {
        orders.selectedIndexProperty().set(-1);

        orders.goTo();

        assertEquals(List.of("Select a train stop first."), game.errors);
    }

    /** Tests that a rejected change is shown and changes nothing. */
    @Test
    public void testShowsWhyAChangeFails() {
        orders.selectedIndexProperty().set(0);

        orders.removeLastWagon();

        assertEquals(List.of("The selected stop has no specified wagons."), game.errors);
        assertEquals(List.of(2, 0), stops());
    }

    /** Tests that the report shows the train's engine, wagons, cargo, and next stop. */
    @Test
    public void testShowsTheTrain() {
        TrainConsist consist = orders.consistProperty().get();
        assertEquals(0, consist.trainId());
        assertEquals(game.world.getEngine(consist.engineId()).getName(), consist.engineName());
        assertEquals(List.of(0, 0), consist.wagons());
        assertEquals("Empty", orders.cargoSummaryProperty().get());
        assertEquals(0, orders.nextStopIndexProperty().get());
    }

    /** Tests the texts of the stops for each way of choosing the wagons. */
    @Test
    public void testDescribesTheWagons() {
        String station = game.world.getStation(game.player, 2).getStationName();
        String mail = game.world.getCargo(0).getName();

        assertEquals("Urgent: " + station + " — select wagons automatically",
                orders.describe(TrainOrder.autoConsist(2).asOneShot()));
        assertEquals(station + " — change consist to " + mail + ", " + mail + ", wait until full",
                orders.describe(TrainOrder.specifiedConsist(2, List.of(0, 0), true)));
        assertEquals(station + " — change consist to no wagons",
                orders.describe(TrainOrder.specifiedConsist(2, List.of(), false)));
    }

    /** Tests that "last" and "next" step through the trains and wrap around. */
    @Test
    public void testStepsThroughTheTrains() {
        int engineId = game.world.getEngines().iterator().next().getId();
        Move addTrain = new BuildTrainMoves(engineId, List.of(0), new IntPoint2D(30, 10), game.player,
                new ScheduleState().addOrder(TrainOrder.keepConsist(0))).createMove(game.world);
        assertTrue(addTrain.applicable(game.world).isSuccess());
        addTrain.apply(game.world);
        List<Integer> trains = game.queries.trainIds().join();
        assertEquals(2, trains.size());

        orders.next();
        assertEquals(trains.get(1).intValue(), orders.trainId());
        assertEquals(List.of(0), orders.consistProperty().get().wagons());
        assertEquals(List.of(0), stops());

        orders.next();
        assertEquals(trains.get(0).intValue(), orders.trainId());
        orders.last();
        assertEquals(trains.get(1).intValue(), orders.trainId());
        assertTrue(game.errors.isEmpty());
    }

    /** Tests that the player makes a train a priority service, and that its stops stay. */
    @Test
    public void testPriority() {
        assertFalse(orders.priorityProperty().get());

        orders.priorityProperty().set(true);
        orders.applyPriority();

        assertTrue(game.errors.isEmpty(), game.errors.toString());
        assertTrue(game.world.getTrain(game.player, 0).getSchedule().isPriority());
        assertEquals(List.of(2, 0), stops());
        assertTrue(orders.priorityProperty().get());
        assertTrue(game.queries.trainSummaries().join().getFirst().priority());
    }

    /** Tests that the priority goes back when the change is refused. */
    @Test
    public void testRefusedPriority() {
        // A stop at a station that does not exist makes every change of the schedule fail.
        game.world.getTrain(game.player, 0).setSchedule(new ScheduleState().addOrder(TrainOrder.keepConsist(99)));

        orders.priorityProperty().set(true);
        orders.applyPriority();

        assertEquals(1, game.errors.size());
        assertFalse(orders.priorityProperty().get());
    }
}
