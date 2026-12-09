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
import freerails.model.train.Train;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackSection;

import java.util.*;

/**
 * Counts the track sections currently occupied by a player's moving trains.
 */
public class OccupiedTracks {

    public final Map<TrackSection, Integer> occupiedTrackSections;
    private final Map<Integer, List<TrackSection>> trainsToTrack;

    /**
     * Builds occupancy counts from the player's trains at the world's current time.
     *
     * @param player player whose trains are checked
     * @param world world providing train positions and current time
     */
    public OccupiedTracks(Player player, UnmodifiableWorld world) {

        occupiedTrackSections = new HashMap<>();
        trainsToTrack = new HashMap<>();

        for (Train train: world.getTrains(player)) {
            Time currentTime = world.getClock().getCurrentTime();

            if (train.isMoving(currentTime)) {

                HashSet<TrackSection> sections = train.occupiedTrackSection(currentTime);
                List<TrackSection> trackList = new ArrayList<>(sections);
                trainsToTrack.put(train.getId(), trackList);
                for (TrackSection section : sections) {
                    Integer count = occupiedTrackSections.get(section);
                    if (count == null) {
                        occupiedTrackSections.put(section, 1);
                    } else {
                        count++;
                        occupiedTrackSections.put(section, count);
                    }
                }
            }
        }
    }

    /**
     * Removes one train's occupied sections from the counts.
     *
     * @param trainId ID of the train to stop; unknown or already removed IDs are ignored
     */
    public void stopTrain(int trainId) {
        List<TrackSection> trackList = trainsToTrack.remove(trainId);
        if (trackList == null) {
            return; // already removed
        }
        for (TrackSection section : trackList) {
            Integer count = occupiedTrackSections.get(section);
            if (count > 0) {
                count--;
                occupiedTrackSections.put(section, count);
            }
        }
    }

    /**
     * Tests whether a track section already carries as many trains as fit on it, so another
     * train has to wait for it to clear.
     *
     * @param world world containing the track
     * @param trackSection the track section
     * @return {@code true} if no other train fits on the section
     */
    public boolean isFull(UnmodifiableWorld world, TrackSection trackSection) {
        Integer trains = occupiedTrackSections.get(trackSection);
        return trains != null && trains >= trackCapacity(world, trackSection);
    }

    /**
     * Returns how many trains can use a track section at once: two if the track on both of its
     * tiles is double track, otherwise one.
     *
     * @param world world containing the track
     * @param trackSection the track section
     * @return the number of trains that fit on the section
     */
    private static int trackCapacity(UnmodifiableWorld world, TrackSection trackSection) {
        TrackPiece trackPieceA = world.getTile(trackSection.tileA()).trackPiece();
        TrackPiece trackPieceB = world.getTile(trackSection.tileB()).trackPiece();
        return trackPieceA.trackType().isDouble() && trackPieceB.trackType().isDouble() ? 2 : 1;
    }
}
