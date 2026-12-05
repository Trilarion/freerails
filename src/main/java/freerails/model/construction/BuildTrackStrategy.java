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

/*
 * BuildTrackStrategy.java
 *
 */

package freerails.model.construction;

import freerails.model.map.TileTransition;
import freerails.model.terrain.Terrain;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackType;
import freerails.util.geometry.IntPoint2D;

import java.util.Objects;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Maps terrain IDs to the track type to use when constructing or upgrading track.
 */
public class BuildTrackStrategy {

    /**
     * Map TerrainType.Id -> Rule
     */
    private final Map<Integer, Integer> rules;

    /**
     * Creates a strategy backed by the supplied terrain-to-track rules.
     *
     * @param rules mapping from terrain ID to track type ID
     */
    private BuildTrackStrategy(Map<Integer, Integer> rules) {
        this.rules = Objects.requireNonNull(rules);
    }

    /**
     * Creates a strategy that selects the same track type on every terrain.
     *
     * @param trackTypeID track type ID to select
     * @param world world supplying the available terrains
     * @return a strategy with one rule for each terrain in {@code world}
     */
    public static BuildTrackStrategy getSingleRuleInstance(int trackTypeID, UnmodifiableWorld world) {
        Map<Integer, Integer> rules = new HashMap<>();
        for (Terrain terrain: world.getTerrains()) {
            rules.put(terrain.getId(), trackTypeID);
        }

        return new BuildTrackStrategy(rules);
    }

    /**
     * Creates a strategy by applying the supplied ordered track-type rules to
     * each terrain where a type is permitted.
     *
     * @param ruleIDs track type IDs to consider, in preference order
     * @param world world supplying terrains and track types
     * @return the generated terrain-to-track strategy
     */
    public static BuildTrackStrategy getMultipleRuleInstance(Iterable<Integer> ruleIDs, UnmodifiableWorld world) {
        Map<Integer, Integer> rules = generateRules(ruleIDs, world);
        return new BuildTrackStrategy(rules);
    }

    /**
     * Creates the default strategy using the cheapest track, bridge, and tunnel
     * types available in the world.
     *
     * @param world world supplying terrains and track types
     * @return a strategy using the default least-cost choices for each terrain
     */
    public static BuildTrackStrategy getDefault(UnmodifiableWorld world) {
        Collection<Integer> allowable = new ArrayList<>();
        allowable.add(getCheapest(TrackCategory.TRACK, world));
        allowable.add(getCheapest(TrackCategory.BRIDGE, world));
        allowable.add(getCheapest(TrackCategory.TUNNEL, world));
        return new BuildTrackStrategy(generateRules(allowable, world));
    }

    /**
     * Returns the selected track type for a terrain.
     *
     * @param terrainId terrain ID whose rule is requested
     * @return the selected track type ID, or {@code -1} when no rule exists
     */
    public int getRule(int terrainId) {
        return rules.getOrDefault(terrainId, -1);
    }


    /**
     * Returns the track types this strategy selects for the two tiles of a track section.
     *
     * @param world world supplying the terrain of both tiles
     * @param from the tile at which the section starts
     * @param direction the direction from {@code from} to the other tile
     * @return the selected track type IDs, each {@code -1} when no rule exists for its terrain
     */
    public SectionTrackTypes getSectionRules(UnmodifiableWorld world, IntPoint2D from, TileTransition direction) {
        IntPoint2D to = IntPoint2D.add(from, direction.getD());
        return new SectionTrackTypes(
                getRule(world.getTile(from).terrainTypeId()),
                getRule(world.getTile(to).terrainTypeId()));
    }

    /**
     * Checks whether this strategy selects a track type for both tiles of a track section.
     *
     * @param world world supplying the terrain of both tiles
     * @param from the tile at which the section starts
     * @param direction the direction from {@code from} to the other tile
     * @return the reason why no track can be built on a tile, or empty if both tiles have a
     *         track type
     */
    public Optional<String> checkSection(UnmodifiableWorld world, IntPoint2D from, TileTransition direction) {
        for (IntPoint2D tile : List.of(from, IntPoint2D.add(from, direction.getD()))) {
            int terrainId = world.getTile(tile).terrainTypeId();
            if (getRule(terrainId) == -1) {
                return Optional.of("None of the selected track types can be built on "
                        + world.getTerrain(terrainId).getName());
            }
        }
        return Optional.empty();
    }

    /**
     * The track types selected for the two tiles of a track section.
     *
     * @param fromTrackTypeId the track type ID for the start tile, or {@code -1} if there is none
     * @param toTrackTypeId the track type ID for the end tile, or {@code -1} if there is none
     */
    public record SectionTrackTypes(int fromTrackTypeId, int toTrackTypeId) {
    }

    /**
     * Finds the ID of the least expensive track type in a category.
     *
     * @param category category to search
     * @param world world supplying track types
     * @return ID of the cheapest matching type, or {@code null} if none exists
     */
    private static Integer getCheapest(TrackCategory category, UnmodifiableWorld world) {
        TrackType cheapest = null;
        Integer cheapestID = null;
        for (TrackType trackType: world.getTrackTypes()) {
            if (trackType.getCategory() == category) {
                if (null == cheapest || cheapest.getPurchasingPrice().compareTo(trackType.getPurchasingPrice()) > 0) {
                    cheapest = trackType;
                    cheapestID = trackType.getId();
                }
            }
        }
        return cheapestID;
    }

    /**
     * Selects the first buildable candidate type for each terrain.
     *
     * @param allowable candidate type IDs in preference order
     * @param world world supplying terrains and track types
     * @return map from terrain ID to selected track type ID
     */
    private static Map<Integer, Integer> generateRules(Iterable<Integer> allowable, UnmodifiableWorld world) {

        Map<Integer, Integer> newRules = new HashMap<>();
        for (Terrain terrainType: world.getTerrains()) {
            for (Integer rule : allowable) {
                if (null != rule) {
                    TrackType trackType = world.getTrackType(rule);
                    if (trackType.canBuildOnThisTerrainType(terrainType.getCategory())) {
                        newRules.put(terrainType.getId(), rule);
                        break;
                    }
                }
            }
        }
        return newRules;
    }
}
