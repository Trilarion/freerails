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

import freerails.model.player.Player;
import freerails.model.train.Train;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** What removing a station changes for the trains of its owner. */
public final class StationRemoval {

    /** Prevents instantiation of this utility class. */
    private StationRemoval() {
    }

    /**
     * Returns the schedules the owner's trains have once a station is removed: every train whose
     * schedule stops at the station gets that schedule without those stops. Trains that do not
     * stop at the station are not included.
     *
     * @param world world containing the trains
     * @param owner owner of the station and the trains
     * @param stationId the station being removed
     * @return the updated schedules by train identifier, in the order of the owner's trains
     */
    public static Map<Integer, ScheduleState> updatedSchedules(@NotNull UnmodifiableWorld world, @NotNull Player owner,
                                                                int stationId) {
        Map<Integer, ScheduleState> schedules = new LinkedHashMap<>();
        for (Train train : world.getTrains(owner)) {
            UnmodifiableSchedule schedule = train.getSchedule();
            if (schedule.stopsAtStation(stationId)) {
                schedules.put(train.getId(), new ScheduleState(schedule).removeAllStopsAtStation(stationId));
            }
        }
        return Collections.unmodifiableMap(schedules);
    }
}
