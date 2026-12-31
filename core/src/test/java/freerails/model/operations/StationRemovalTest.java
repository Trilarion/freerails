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
import freerails.model.player.Player;
import freerails.model.train.Train;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link StationRemoval}.
 */
public class StationRemovalTest {

    private static final int REMOVED = 0;
    private static final int KEPT = 1;

    private final Player owner = WorldGenerator.TEST_PLAYER;
    private World world;
    private int engineId;

    /**
     * Creates a world with engines and the owner as its only player.
     */
    @BeforeEach
    protected void setUp() {
        world = WorldGenerator.defaultWorld();
        world.addPlayer(owner);
        engineId = world.getEngines().iterator().next().getId();
    }

    /** Only trains that stop at the removed station get a schedule without those stops, in train order. */
    @Test
    public void testUpdatesSchedulesThatStopAtStation() {
        addTrain(0, REMOVED, KEPT, REMOVED);
        addTrain(1, KEPT);
        addTrain(2, KEPT, REMOVED);

        Map<Integer, ScheduleState> schedules = StationRemoval.updatedSchedules(world, owner, REMOVED);

        assertEquals(List.of(0, 2), List.copyOf(schedules.keySet()));
        for (ScheduleState schedule : schedules.values()) {
            assertFalse(schedule.stopsAtStation(REMOVED));
            assertTrue(schedule.stopsAtStation(KEPT));
        }
        assertEquals(new ScheduleState(world.getTrain(owner, 0).getSchedule()).removeAllStopsAtStation(REMOVED),
                schedules.get(0));
    }

    /** A station no train stops at changes no schedule. */
    @Test
    public void testNoUpdatesWithoutStops() {
        addTrain(0, KEPT);
        assertTrue(StationRemoval.updatedSchedules(world, owner, REMOVED).isEmpty());
    }

    private void addTrain(int trainId, int... stationIds) {
        ScheduleState schedule = new ScheduleState();
        for (int stationId : stationIds) {
            schedule = schedule.addOrder(TrainOrder.keepConsist(stationId));
        }
        Train train = new Train(trainId, engineId);
        train.setSchedule(schedule);
        world.addTrain(owner, train);
    }
}
