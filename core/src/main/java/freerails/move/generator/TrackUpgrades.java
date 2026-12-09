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

package freerails.move.generator;

import freerails.model.construction.BuildTrackStrategy;
import freerails.model.construction.PlacementRules;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides which tiles an upgrade of track changes, for building the upgrade and for showing it
 * beforehand.
 */
public final class TrackUpgrades {

    /** Prevents construction of this utility class. */
    private TrackUpgrades() {
    }

    /**
     * Returns the tiles of a track section that an upgrade changes: those with the player's track
     * of another type than the one selected for their terrain, except stations.
     *
     * @param world the world
     * @param player the player who upgrades
     * @param from the tile at which the section starts
     * @param direction the direction to the other tile
     * @param types the track types selected for the two tiles
     * @return the upgrades, the start tile first
     */
    public static List<Upgrade> ofSection(UnmodifiableWorld world, Player player, IntPoint2D from,
                                          TileTransition direction, BuildTrackStrategy.SectionTrackTypes types) {
        List<Upgrade> upgrades = new ArrayList<>();
        if (PlacementRules.shouldUpgradeTrack(world, player, from, types.fromTrackTypeId())) {
            upgrades.add(new Upgrade(from, types.fromTrackTypeId()));
        }
        IntPoint2D to = IntPoint2D.add(from, direction.getD());
        if (PlacementRules.shouldUpgradeTrack(world, player, to, types.toTrackTypeId())) {
            upgrades.add(new Upgrade(to, types.toTrackTypeId()));
        }
        return upgrades;
    }

    /**
     * The upgrade of the track on one tile.
     *
     * @param location the tile
     * @param trackTypeId the new track type
     */
    public record Upgrade(IntPoint2D location, int trackTypeId) {
    }
}
