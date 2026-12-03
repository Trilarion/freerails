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

package freerails.client.controller;

import freerails.model.track.TrackType;
import freerails.move.Move;
import freerails.client.MoveExecutor;
import freerails.move.MoveStatus;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.NoSuchElementException;


/**
 * Class to build a station at a given point, names station after nearest city.
 * If that name is taken then a "Junction" or "Siding" is added to the name.
 */
public class StationBuilder {

    private static final TaggedLogger logger = Logger.tag("StationBuilder");
    private final MoveExecutor executor;
    private int ruleNumber;

    /**
     * Creates a station builder instance.
     *
     * @param executor the executor parameter
     */
    public StationBuilder(MoveExecutor executor) {
        this.executor = executor;
        UnmodifiableWorld world = executor.getWorld();

        for (TrackType trackType: world.getTrackTypes()) {
            if (trackType.isStation()) {
                ruleNumber = trackType.getId();
                break;
            }
        }
    }

    /**
     * Performs the try building station operation.
     *
     * @param location the map coordinate
     * @return the try building station produced by this method
     */
    public MoveStatus tryBuildingStation(IntPoint2D location) {
        // The generated move checks every reason a station cannot be built: off the map, no
        // connected track, a station already there, overlap with another station, terrain,
        // another player's track, and not enough money. The server checks it again.
        UnmodifiableWorld world = executor.getWorld();

        Player player = executor.getPlayer();
        BuildStationMoveGenerator generator = new BuildStationMoveGenerator(location, ruleNumber, player);
        Move move = generator.generate(world);

        return executor.tryMove(move);
    }

    /**
     * Builds the station.
     *
     * @param location the map coordinate
     * @return the station produced by this method
     */
    public MoveStatus buildStation(IntPoint2D location) {
        // Only build a station if there is track at the specified point.
        MoveStatus status = tryBuildingStation(location);
        if (status.isSuccess()) {
            Player player = executor.getPlayer();
            BuildStationMoveGenerator generator = new BuildStationMoveGenerator(location, ruleNumber, player);
            return executor.applyMoveGenerator(generator);
        }

        logger.debug(status.getMessage());

        return status;
    }

    /**
     * Sets the station type.
     *
     * @param ruleNumber the rule number parameter
     */
    public void setStationType(int ruleNumber) {
        this.ruleNumber = ruleNumber;
    }

    /**
     * Returns the track type id.
     * @param string the string
     * @return the track type id
     */
    public int getTrackTypeID(String string) {
        UnmodifiableWorld world = executor.getWorld();
        for (TrackType trackType: world.getTrackTypes()) {
            if (string.equals(trackType.getName())) {
                return trackType.getId();
            }
        }
        throw new NoSuchElementException();
    }
}