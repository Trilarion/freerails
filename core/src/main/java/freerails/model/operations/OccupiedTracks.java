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

import freerails.model.map.PathOnTiles;
import freerails.model.simulation.Time;
import freerails.model.train.Train;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackSection;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Counts how many moving trains occupy each track section, whoever owns the trains or the track.
 * Stopped trains do not count, so that they never block others.
 */
public final class OccupiedTracks {

    private final Map<TrackSection, Integer> trainCounts = new HashMap<>();
    private final Map<TrainKey, Set<TrackSection>> sectionsOfTrains = new HashMap<>();

    /**
     * Identifies a train in the world, as the trains of different players may have the same id.
     *
     * @param playerId the owner of the train
     * @param trainId the id of the train
     */
    private record TrainKey(int playerId, int trainId) {
    }

    /**
     * Counts the moving trains of all players at the world's current time.
     *
     * @param world the world with the trains
     */
    public OccupiedTracks(UnmodifiableWorld world) {
        Time currentTime = world.getClock().getCurrentTime();
        for (Player player : world.getPlayers()) {
            for (Train train : world.getTrains(player)) {
                if (train.isMoving(currentTime)) {
                    occupy(player, train.getId(), train.occupiedTrackSection(currentTime));
                }
            }
        }
    }

    /**
     * Records that a train moves along a path. It keeps the sections it already occupied, as it
     * only leaves them while it moves.
     *
     * @param player the owner of the train
     * @param trainId the id of the train
     * @param path the path of the train's next motion
     */
    public void moveTrain(Player player, int trainId, PathOnTiles path) {
        occupy(player, trainId, TrackSection.along(path));
    }

    private void occupy(Player player, int trainId, Set<TrackSection> sections) {
        Set<TrackSection> occupied = sectionsOfTrains.computeIfAbsent(new TrainKey(player.getId(), trainId),
                key -> new HashSet<>());
        for (TrackSection section : sections) {
            if (occupied.add(section)) {
                trainCounts.merge(section, 1, Integer::sum);
            }
        }
    }

    /**
     * Records that a train has stopped, so that it occupies no track.
     *
     * @param player the owner of the train
     * @param trainId the id of the train; a train that occupies no track is ignored
     */
    public void stopTrain(Player player, int trainId) {
        Set<TrackSection> occupied = sectionsOfTrains.remove(new TrainKey(player.getId(), trainId));
        if (occupied != null) {
            for (TrackSection section : occupied) {
                trainCounts.merge(section, -1, Integer::sum);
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
        return trainCounts.getOrDefault(trackSection, 0) >= trackCapacity(world, trackSection);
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
