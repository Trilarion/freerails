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
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import junit.framework.TestCase;

import java.util.Optional;

/**
 * Tests the engine shop, track change, and terrain change rules of {@link PlacementRules}.
 */
public class PlacementRulesTest extends TestCase {

    private static final IntPoint2D STATION_LOCATION = new IntPoint2D(4, 5);
    private static final IntPoint2D CLEAR_TILE = new IntPoint2D(10, 10);
    private final Player player = WorldGenerator.TEST_PLAYER;
    private World world;

    /**
     * Creates a world in which the test player owns one station.
     */
    @Override
    protected void setUp() {
        world = WorldGenerator.minimalWorld();
        world.addPlayer(player);
        world.addStation(player, new Station(0, STATION_LOCATION, "Central", CargoBatchBundle.EMPTY));
    }

    /** An engine shop may be built at a station of the player that has no engine shop. */
    public void testEngineShopAllowedAtOwnStation() {
        assertEquals(Optional.empty(), PlacementRules.checkEngineShopPlacement(world, player, STATION_LOCATION));
    }

    /** An engine shop may not be built away from the player's stations. */
    public void testEngineShopRefusedWithoutStation() {
        assertTrue(PlacementRules.checkEngineShopPlacement(world, player, IntPoint2D.ZERO).isPresent());
    }

    /** A station has at most one engine shop. */
    public void testEngineShopRefusedAtStationWithEngineShop() {
        world.addEngineShop(player, new EngineShop(0, STATION_LOCATION));
        assertTrue(PlacementRules.checkEngineShopPlacement(world, player, STATION_LOCATION).isPresent());
    }

    /** Another player's station does not allow an engine shop. */
    public void testEngineShopRefusedAtOtherPlayersStation() {
        Player other = new Player(1, "other");
        world.addPlayer(other);
        assertTrue(PlacementRules.checkEngineShopPlacement(world, other, STATION_LOCATION).isPresent());
    }

    /** New track on an empty clear tile is allowed. */
    public void testTrackChangeAllowedOnEmptyClearTile() {
        World world = clearTileWorld();
        TrackPiece track = TrackPiece.create(TileTransition.EAST, countryTrackType(world), player.getId());
        assertEquals(Optional.empty(), PlacementRules.checkTrackChange(world, player, CLEAR_TILE, null, track));
    }

    /** Track cannot be built outside the map. */
    public void testTrackChangeRefusedOutsideMap() {
        World world = clearTileWorld();
        TrackPiece track = TrackPiece.create(TileTransition.EAST, countryTrackType(world), player.getId());
        assertEquals(Optional.of("Tried to build track outside the map."),
                PlacementRules.checkTrackChange(world, player, new IntPoint2D(-1, 0), null, track));
    }

    /** A change that expects other track than the tile holds is refused. */
    public void testTrackChangeRefusedForUnexpectedTrack() {
        World world = clearTileWorld();
        TrackPiece track = TrackPiece.create(TileTransition.EAST, countryTrackType(world), player.getId());
        assertTrue(PlacementRules.checkTrackChange(world, player, CLEAR_TILE, track, null).orElseThrow()
                .startsWith("Unexpected track piece found"));
    }

    /** A change that changes nothing is refused. */
    public void testTrackChangeRefusedWithoutChange() {
        World world = clearTileWorld();
        assertEquals(Optional.of("Already the same track here!"),
                PlacementRules.checkTrackChange(world, player, CLEAR_TILE, null, null));
    }

    /** Track cannot be placed on terrain its type does not allow. */
    public void testTrackChangeRefusedOnUnsuitableTerrain() {
        World world = clearTileWorld();
        TrackType trackType = countryTrackType(world);
        world.setTile(CLEAR_TILE, new TerrainTile(terrainOf(world, TerrainCategory.OCEAN)));
        TrackPiece track = TrackPiece.create(TileTransition.EAST, trackType, player.getId());
        assertEquals(Optional.of("Can't build " + trackType.getName() + " on ocean"),
                PlacementRules.checkTrackChange(world, player, CLEAR_TILE, null, track));
    }

    /** A clear tile may become an industry. */
    public void testTerrainChangeAllowedOnClearTile() {
        World world = clearTileWorld();
        assertEquals(Optional.empty(),
                PlacementRules.checkTerrainChange(world, CLEAR_TILE, terrainOf(world, TerrainCategory.INDUSTRY)));
    }

    /** Only clear terrain may change, which also applies to building an industry. */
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
    public void testTerrainChangeRefusedWhenTrackNotAllowed() {
        World world = clearTileWorld();
        TrackType trackType = countryTrackType(world);
        TerrainTile tile = world.getTile(CLEAR_TILE);
        world.setTile(CLEAR_TILE, new TerrainTile(tile.terrainTypeId(),
                TrackPiece.create(TileTransition.EAST, trackType, player.getId())));
        assertEquals(Optional.of("Can't keep " + trackType.getName() + " on ocean"),
                PlacementRules.checkTerrainChange(world, CLEAR_TILE, terrainOf(world, TerrainCategory.OCEAN)));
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
