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
import freerails.model.operations.StationStops.Stop;
import freerails.model.operations.StationStops.Wagons;
import freerails.model.player.Player;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the scheduled stops at a station. */
public class StationStopsTest {

    private World world;
    private Player player;

    /** Creates a world with a player and no trains. */
    @BeforeEach
    protected void setUp() {
        world = WorldGenerator.defaultWorld();
        player = new Player(0, "Player");
        world.addPlayer(player);
    }

    /**
     * Adds a train with two wagons of cargo type 1.
     *
     * @param id the train's id
     * @param schedule its schedule
     */
    private void addTrain(int id, ScheduleState schedule) {
        Train train = new Train(id, new TrainConfiguration(world.getEngines().iterator().next().getId(), List.of(1, 1)));
        train.setSchedule(schedule);
        world.addTrain(player, train);
    }

    /** Tests that the wagons come from the closest earlier stop that changes them, around the cycle. */
    @Test
    public void testDeliversTheWagonsOfAnEarlierStop() {
        TrainOrder keep = TrainOrder.keepConsist(5);
        TrainOrder change = TrainOrder.specifiedConsist(6, List.of(2, 3), false);
        TrainOrder automatic = TrainOrder.autoConsist(7);
        addTrain(0, new ScheduleState().addOrder(keep).addOrder(change).addOrder(keep).addOrder(automatic));

        assertEquals(List.of(
                new Stop(0, 0, 7, new Wagons(true, List.of()), keep, 6),
                new Stop(0, 2, 6, new Wagons(false, List.of(2, 3)), keep, 7)), StationStops.of(world, player, 5));
        assertEquals(List.of(new Stop(0, 1, 5, new Wagons(true, List.of()), change, 5)),
                StationStops.of(world, player, 6));
        assertEquals(List.of(), StationStops.of(world, player, 8));
    }

    /** Tests that a train that never changes its wagons delivers its current ones. */
    @Test
    public void testDeliversTheCurrentWagons() {
        TrainOrder first = TrainOrder.keepConsist(5);
        addTrain(0, new ScheduleState().addOrder(first).addOrder(TrainOrder.keepConsist(6)));

        assertEquals(List.of(new Stop(0, 0, 6, new Wagons(false, List.of(1, 1)), first, 6)),
                StationStops.of(world, player, 5));
    }

    /** Tests a schedule with one stop, which has no station before or after it. */
    @Test
    public void testSingleStop() {
        TrainOrder only = TrainOrder.specifiedConsist(5, List.of(2), true);
        addTrain(0, new ScheduleState().addOrder(only));
        addTrain(1, new ScheduleState());

        assertEquals(List.of(new Stop(0, 0, -1, new Wagons(false, List.of(2)), only, -1)),
                StationStops.of(world, player, 5));
    }

    /** Tests that an urgent stop is listed, too. */
    @Test
    public void testUrgentStop() {
        addTrain(0, new ScheduleState().addOrder(TrainOrder.keepConsist(6)).addUrgentOrder(TrainOrder.keepConsist(5)));

        List<Stop> stops = StationStops.of(world, player, 5);
        assertEquals(1, stops.size());
        assertTrue(stops.getFirst().order().isOneShot());
        assertEquals(6, stops.getFirst().nextStationId());
    }
}
