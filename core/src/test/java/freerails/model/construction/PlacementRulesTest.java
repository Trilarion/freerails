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

package freerails.model.construction;

import freerails.model.WorldGenerator;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.station.EngineShop;
import freerails.model.station.Station;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackOverlapResult;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the engine shop, track change, and terrain change rules of {@link PlacementRules}.
 */
public class PlacementRulesTest {

    private static final IntPoint2D STATION_LOCATION = new IntPoint2D(4, 5);
    private static final IntPoint2D CLEAR_TILE = new IntPoint2D(10, 10);
    private final Player player = WorldGenerator.TEST_PLAYER;
    private World world;

    /**
     * Creates a world in which the test player owns one station.
     */
    @BeforeEach
    protected void setUp() {
        world = WorldGenerator.minimalWorld();
        world.addPlayer(player);
        world.addStation(player, new Station(0, STATION_LOCATION, "Central", CargoBatchBundle.EMPTY));
    }

    /** An engine shop may be built at a station of the player that has no engine shop. */
    @Test
    public void testEngineShopAllowedAtOwnStation() {
        assertEquals(Optional.empty(), PlacementRules.checkEngineShopPlacement(world, player, STATION_LOCATION));
    }

    /** An engine shop may not be built away from the player's stations. */
    @Test
    public void testEngineShopRefusedWithoutStation() {
        assertTrue(PlacementRules.checkEngineShopPlacement(world, player, IntPoint2D.ZERO).isPresent());
    }

    /** A station has at most one engine shop. */
    @Test
    public void testEngineShopRefusedAtStationWithEngineShop() {
        world.addEngineShop(player, new EngineShop(0, STATION_LOCATION));
        assertTrue(PlacementRules.checkEngineShopPlacement(world, player, STATION_LOCATION).isPresent());
    }

    /** Another player's station does not allow an engine shop. */
    @Test
    public void testEngineShopRefusedAtOtherPlayersStation() {
        Player other = new Player(1, "other");
        world.addPlayer(other);
        assertTrue(PlacementRules.checkEngineShopPlacement(world, other, STATION_LOCATION).isPresent());
    }

    /** New track on an empty clear tile is allowed. */
    @Test
    public void testTrackChangeAllowedOnEmptyClearTile() {
        World world = clearTileWorld();
        TrackPiece track = TrackPiece.create(TileTransition.EAST, countryTrackType(world), player.getId());
        assertEquals(Optional.empty(), PlacementRules.checkTrackChange(world, player, CLEAR_TILE, null, track));
    }

    /** Track cannot be built outside the map. */
    @Test
    public void testTrackChangeRefusedOutsideMap() {
        World world = clearTileWorld();
        TrackPiece track = TrackPiece.create(TileTransition.EAST, countryTrackType(world), player.getId());
        assertEquals(Optional.of("Tried to build track outside the map."),
                PlacementRules.checkTrackChange(world, player, new IntPoint2D(-1, 0), null, track));
    }

    /** A change that expects other track than the tile holds is refused. */
    @Test
    public void testTrackChangeRefusedForUnexpectedTrack() {
        World world = clearTileWorld();
        TrackPiece track = TrackPiece.create(TileTransition.EAST, countryTrackType(world), player.getId());
        assertTrue(PlacementRules.checkTrackChange(world, player, CLEAR_TILE, track, null).orElseThrow()
                .startsWith("Unexpected track piece found"));
    }

    /** A change that changes nothing is refused. */
    @Test
    public void testTrackChangeRefusedWithoutChange() {
        World world = clearTileWorld();
        assertEquals(Optional.of("Already the same track here!"),
                PlacementRules.checkTrackChange(world, player, CLEAR_TILE, null, null));
    }

    /** Track cannot be placed on terrain its type does not allow. */
    @Test
    public void testTrackChangeRefusedOnUnsuitableTerrain() {
        World world = clearTileWorld();
        TrackType trackType = countryTrackType(world);
        world.setTile(CLEAR_TILE, new TerrainTile(terrainOf(world, TerrainCategory.OCEAN)));
        TrackPiece track = TrackPiece.create(TileTransition.EAST, trackType, player.getId());
        assertEquals(Optional.of("Can't build " + trackType.getName() + " on ocean"),
                PlacementRules.checkTrackChange(world, player, CLEAR_TILE, null, track));
    }

    /** A clear tile may become an industry. */
    @Test
    public void testTerrainChangeAllowedOnClearTile() {
        World world = clearTileWorld();
        assertEquals(Optional.empty(),
                PlacementRules.checkTerrainChange(world, CLEAR_TILE, terrainOf(world, TerrainCategory.INDUSTRY)));
    }

    /** Only clear terrain may change, which also applies to building an industry. */
    @Test
    public void testTerrainChangeRefusedOnOtherTerrain() {
        World world = clearTileWorld();
        world.setTile(CLEAR_TILE, new TerrainTile(terrainOf(world, TerrainCategory.OCEAN)));
        Terrain industry = world.getTerrains().stream()
                .filter(terrain -> terrain.getIndustryBuildCost() != null)
                .findFirst().orElseThrow();

        assertEquals(Optional.of("Can only build on clear terrain."),
                PlacementRules.checkTerrainChange(world, CLEAR_TILE, industry.getId()));
        assertEquals(Optional.of("Can only build on clear terrain."),
                PlacementRules.checkIndustryBuild(world, CLEAR_TILE, industry.getId()));
    }

    /** A terrain change must keep the tile's track allowed. */
    @Test
    public void testTerrainChangeRefusedWhenTrackNotAllowed() {
        World world = clearTileWorld();
        TrackType trackType = countryTrackType(world);
        TerrainTile tile = world.getTile(CLEAR_TILE);
        world.setTile(CLEAR_TILE, new TerrainTile(tile.terrainTypeId(),
                TrackPiece.create(TileTransition.EAST, trackType, player.getId())));
        assertEquals(Optional.of("Can't keep " + trackType.getName() + " on ocean"),
                PlacementRules.checkTerrainChange(world, CLEAR_TILE, terrainOf(world, TerrainCategory.OCEAN)));
    }

    /** A station needs connected track on the map that is not a station yet. */
    @Test
    public void testStationPlacement() {
        World world = clearTileWorld();
        Optional<String> outside = Optional.of("A station must be built on the map.");
        assertEquals(outside, PlacementRules.checkStationPlacement(world, null));
        assertEquals(outside, PlacementRules.checkStationPlacement(world, new IntPoint2D(-1, 0)));
        assertEquals(Optional.of("A station must be placed on existing connected track."),
                PlacementRules.checkStationPlacement(world, CLEAR_TILE));
        setTrack(world, CLEAR_TILE, TileTransition.EAST, countryTrackType(world), player);
        assertEquals(Optional.empty(), PlacementRules.checkStationPlacement(world, CLEAR_TILE));
        setTrack(world, CLEAR_TILE, TileTransition.EAST, stationTypes(world).getFirst(), player);
        assertEquals(Optional.of("There is already a station here."),
                PlacementRules.checkStationPlacement(world, CLEAR_TILE));
    }

    /** Only the owner can upgrade a station, and only to a larger one. */
    @Test
    public void testStationUpgrade() {
        World world = clearTileWorld();
        List<TrackType> types = stationTypes(world);
        Optional<String> noStation = Optional.of("There is no station to upgrade here.");
        assertEquals(noStation, PlacementRules.checkStationUpgrade(world, player, CLEAR_TILE, types.get(1)));
        setTrack(world, CLEAR_TILE, TileTransition.EAST, countryTrackType(world), player);
        assertEquals(noStation, PlacementRules.checkStationUpgrade(world, player, CLEAR_TILE, types.get(1)));

        setTrack(world, CLEAR_TILE, TileTransition.EAST, types.get(1), player);
        assertEquals(Optional.empty(), PlacementRules.checkStationUpgrade(world, player, CLEAR_TILE, types.get(2)));
        for (TrackType tooSmall : List.of(types.get(0), types.get(1), countryTrackType(world))) {
            assertEquals(Optional.of("A station can only be upgraded to a larger one."),
                    PlacementRules.checkStationUpgrade(world, player, CLEAR_TILE, tooSmall));
        }
        assertEquals(Optional.of("The station here belongs to another player."),
                PlacementRules.checkStationUpgrade(world, new Player(1, "other"), CLEAR_TILE, types.get(2)));
    }

    /** The service areas of two stations may touch but not overlap, whoever owns the stations. */
    @Test
    public void testServiceAreasMustNotOverlap() {
        World world = clearTileWorld();
        Player other = new Player(1, "other");
        world.addPlayer(other);
        for (TrackType present : stationTypes(world)) {
            setTrack(world, CLEAR_TILE, TileTransition.EAST, present, other);
            world.addStation(other, new Station(present.getId(), CLEAR_TILE, "Present", CargoBatchBundle.EMPTY));
            for (TrackType added : stationTypes(world)) {
                TrackPiece piece = TrackPiece.create(TileTransition.EAST, added, player.getId());
                int overlapping = present.getStationRadius() + added.getStationRadius();
                for (IntPoint2D direction : List.of(new IntPoint2D(1, 0), new IntPoint2D(0, -1),
                        new IntPoint2D(1, 1))) {
                    TrackOverlapResult near = PlacementRules.checkForOverlap(world,
                            relocated(direction, overlapping), piece);
                    assertFalse(near.isSuccess());
                    assertEquals("Too close to Present", near.message());
                    assertTrue(PlacementRules.checkForOverlap(world,
                            relocated(direction, overlapping + 1), piece).isSuccess());
                }
            }
            world.removeStation(other, present.getId());
        }
    }

    /** Diagonal track must not cross the diagonal track between the neighboring tiles. */
    @Test
    public void testDiagonalTrackMustNotCross() {
        // The direction of new track, the neighbor above or below, and its track that would cross.
        Object[][] crossings = {{TileTransition.NORTH_WEST, -1, TileTransition.SOUTH_WEST},
                {TileTransition.NORTH_EAST, -1, TileTransition.SOUTH_EAST},
                {TileTransition.SOUTH_WEST, 1, TileTransition.NORTH_WEST},
                {TileTransition.SOUTH_EAST, 1, TileTransition.NORTH_EAST}};
        for (Object[] crossing : crossings) {
            World world = clearTileWorld();
            TrackType type = countryTrackType(world);
            IntPoint2D neighbor = new IntPoint2D(CLEAR_TILE.x(), CLEAR_TILE.y() + (int) crossing[1]);
            setTrack(world, neighbor, (TileTransition) crossing[2], type, player);
            for (TileTransition direction : TileTransition.getTransitions()) {
                TrackPiece piece = TrackPiece.create(direction, type, player.getId());
                Optional<String> expected = direction == crossing[0]
                        ? Optional.of("Illegal track configuration - diagonal conflict") : Optional.empty();
                assertEquals(expected,
                        PlacementRules.checkTrackChange(world, player, CLEAR_TILE, null, piece),
                        direction + " with " + crossing[2]);
            }
        }
    }

    /** Only the player's own track of another type is upgraded, and no stations. */
    @Test
    public void testShouldUpgradeTrack() {
        World world = clearTileWorld();
        TrackType type = countryTrackType(world);
        int otherType = type.getId() + 1;
        assertFalse(PlacementRules.shouldUpgradeTrack(world, player, CLEAR_TILE, otherType));
        setTrack(world, CLEAR_TILE, TileTransition.EAST, type, player);
        assertTrue(PlacementRules.shouldUpgradeTrack(world, player, CLEAR_TILE, otherType));
        assertFalse(PlacementRules.shouldUpgradeTrack(world, player, CLEAR_TILE, type.getId()));
        assertFalse(PlacementRules.shouldUpgradeTrack(world, new Player(1, "other"), CLEAR_TILE, otherType));
        setTrack(world, CLEAR_TILE, TileTransition.EAST, stationTypes(world).getFirst(), player);
        assertFalse(PlacementRules.shouldUpgradeTrack(world, player, CLEAR_TILE, type.getId()));
    }

    /** Industries need a tile on the map and a terrain type that can be built. */
    @Test
    public void testIndustryBuild() {
        World world = clearTileWorld();
        int industry = world.getTerrains().stream()
                .filter(terrain -> terrain.getIndustryBuildCost() != null).findFirst().orElseThrow().getId();
        assertEquals(Optional.empty(), PlacementRules.checkIndustryBuild(world, CLEAR_TILE, industry));
        Optional<String> noTile = Optional.of("Select a valid map tile before building an industry.");
        assertEquals(noTile, PlacementRules.checkIndustryBuild(world, null, industry));
        assertEquals(noTile, PlacementRules.checkIndustryBuild(world, new IntPoint2D(0, 200), industry));
        for (int wrong : new int[] {terrainOf(world, TerrainCategory.OCEAN), 9999}) {
            assertEquals(Optional.of("This industry cannot be built."),
                    PlacementRules.checkIndustryBuild(world, CLEAR_TILE, wrong));
        }
    }

    /** Returns the tile that is some steps from {@link #CLEAR_TILE} in a direction. */
    private static IntPoint2D relocated(IntPoint2D direction, int steps) {
        return new IntPoint2D(CLEAR_TILE.x() + direction.x() * steps, CLEAR_TILE.y() + direction.y() * steps);
    }

    /** Puts track with one connection on a tile. */
    private static void setTrack(World world, IntPoint2D location, TileTransition direction, TrackType type,
                                 Player owner) {
        world.setTile(location, world.getTile(location)
                .withTrackPiece(TrackPiece.create(direction, type, owner.getId())));
    }

    /** Returns the station types, the smallest first. */
    private static List<TrackType> stationTypes(World world) {
        return world.getTrackTypes().stream().filter(TrackType::isStation)
                .sorted(Comparator.comparingInt(TrackType::getStationRadius)).toList();
    }

    /**
     * Creates the default world with the test player, whose tile {@link #CLEAR_TILE} is empty clear terrain.
     *
     * @return the world
     */
    private World clearTileWorld() {
        World world = WorldGenerator.defaultWorld();
        world.addPlayer(player);
        world.setTile(CLEAR_TILE, new TerrainTile(terrainOf(world, TerrainCategory.COUNTRY)));
        return world;
    }

    /**
     * Returns a non-station track type allowed on clear terrain and not on ocean.
     *
     * @param world world with the track types
     * @return the track type
     */
    private static TrackType countryTrackType(World world) {
        return world.getTrackTypes().stream()
                .filter(type -> !type.isStation()
                        && type.canBuildOnThisTerrainType(TerrainCategory.COUNTRY)
                        && !type.canBuildOnThisTerrainType(TerrainCategory.OCEAN))
                .findFirst().orElseThrow();
    }

    /**
     * Returns the identifier of a terrain type of a category.
     *
     * @param world world with the terrain types
     * @param category the category
     * @return the terrain type identifier
     */
    private static int terrainOf(World world, TerrainCategory category) {
        return world.getTerrains().stream()
                .filter(terrain -> terrain.getCategory() == category)
                .findFirst().orElseThrow().getId();
    }
}
