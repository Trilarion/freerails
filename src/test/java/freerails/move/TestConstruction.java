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

package freerails.move;

import freerails.model.construction.BuildTrackStrategy;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.move.generator.BuildTrackMoveGenerator;
import freerails.util.geometry.IntPoint2D;

import java.util.Optional;

/**
 * Builds track and stations directly on a world, to set up tests.
 */
public final class TestConstruction {

    /** Prevents construction of this utility class. */
    private TestConstruction() {
    }

    /**
     * Builds track of the default types along a path.
     *
     * @param world the world to build on
     * @param player the player who builds and pays
     * @param from the tile the path starts at
     * @param path the steps of the path
     * @return the status of the last step built, or of the first step that failed
     */
    public static MoveStatus buildTrack(World world, Player player, IntPoint2D from, TileTransition... path) {
        BuildTrackStrategy strategy = BuildTrackStrategy.getDefault(world);
        MoveStatus status = MoveStatus.OK;
        IntPoint2D location = from;
        for (TileTransition step : path) {
            Optional<String> unbuildable = strategy.checkSection(world, location, step);
            if (unbuildable.isPresent()) {
                return MoveStatus.fail(unbuildable.get());
            }
            BuildTrackStrategy.SectionTrackTypes types = strategy.getSectionRules(world, location, step);
            status = apply(world, new BuildTrackMoveGenerator(location, step, types.fromTrackTypeId(),
                    types.toTrackTypeId(), player));
            if (!status.isSuccess()) {
                return status;
            }
            location = IntPoint2D.add(location, step.getD());
        }
        return status;
    }

    /**
     * Builds a terminal station on existing track.
     *
     * @param world the world to build on
     * @param player the player who builds and pays
     * @param location the tile of the station
     * @return whether the station was built
     */
    public static MoveStatus buildTerminal(World world, Player player, IntPoint2D location) {
        return apply(world, new BuildStationMoveGenerator(location, trackTypeId(world, "terminal"), player));
    }

    /**
     * Returns the id of a track type.
     *
     * @param world the world
     * @param name the name of the track type
     * @return its id
     */
    public static int trackTypeId(World world, String name) {
        return world.getTrackTypes().stream()
                .filter(type -> name.equals(type.getName()))
                .mapToInt(TrackType::getId)
                .findFirst()
                .orElseThrow();
    }

    /**
     * Generates a move and applies it if it is applicable.
     *
     * @param world the world
     * @param generator the generator of the move
     * @return whether the move was applied
     */
    private static MoveStatus apply(World world, MoveGenerator generator) {
        Move move = generator.generate(world);
        MoveStatus status = move.applicable(world);
        if (status.isSuccess()) {
            move.apply(world);
        }
        return status;
    }
}
