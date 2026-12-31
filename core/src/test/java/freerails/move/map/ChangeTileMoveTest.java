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

package freerails.move.map;

import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.move.AbstractMoveTestCase;
import freerails.move.MoveStatus;
import freerails.model.MapFixtureFactory2;
import freerails.model.WorldGenerator;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests change tile move behavior.
 */
public class ChangeTileMoveTest extends AbstractMoveTestCase {

    /**
     * Tests move behavior.
     */
    @Test
    public void testMove() {
        IntPoint2D p = new IntPoint2D(10, 10);
        TerrainTile tile = world.getTile(p);
        assertTrue(tile.terrainTypeId() != 5);

        ChangeTileMove move = new ChangeTileMove(p, new TerrainTile(5, world.getTile(p).trackPiece()));
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess(), status.getMessage());
        move.apply(world);
        tile = world.getTile(p);
        assertEquals(5, tile.terrainTypeId());
    }

    /**
     * Tests move2 behavior.
     */
    @Test
    public void testMove2() {
        IntPoint2D p = new IntPoint2D(10, 10);
        ChangeTileMove move = new ChangeTileMove(p, new TerrainTile(5, world.getTile(p).trackPiece()));
        assertSurvivesSerialisation(move);
    }

    /**
     * Tests that track on a clear tile is kept when the tile becomes an industry, which allows it.
     */
    @Test
    public void testKeepsTrackAllowedOnNewTerrain() {
        IntPoint2D p = new IntPoint2D(10, 10);
        TrackPiece track = placeTrackOnCountryTile(p);
        int industry = terrainOf(TerrainCategory.INDUSTRY);

        ChangeTileMove move = new ChangeTileMove(p, new TerrainTile(industry, track));
        MoveStatus status = move.applicable(world);
        assertTrue(status.isSuccess(), status.getMessage());
        move.apply(world);

        assertEquals(new TerrainTile(industry, track), world.getTile(p));
    }

    /**
     * Tests that a tile change is refused when the kept track is not allowed on the new terrain,
     * such as track on a tile turned into ocean.
     */
    @Test
    public void testRefusesTrackNotAllowedOnNewTerrain() {
        IntPoint2D p = new IntPoint2D(10, 10);
        TrackPiece track = placeTrackOnCountryTile(p);
        TerrainTile before = world.getTile(p);

        ChangeTileMove move = new ChangeTileMove(p, new TerrainTile(terrainOf(TerrainCategory.OCEAN), track));
        MoveStatus status = move.applicable(world);

        assertFalse(status.isSuccess());
        assertEquals("Can't keep " + track.trackType().getName() + " on ocean", status.getMessage());
        assertEquals(before, world.getTile(p));
    }

    /**
     * Tests that a tile can change to a variant its new terrain type has, and to no other.
     */
    @Test
    public void testRefusesMissingVariant() {
        IntPoint2D p = new IntPoint2D(10, 10);
        Terrain varied = world.getTerrains().stream()
                .filter(terrain -> terrain.getVariants() > 1).findFirst().orElseThrow();
        TrackPiece track = world.getTile(p).trackPiece();

        TerrainTile last = new TerrainTile(track, varied.getId(), varied.getVariants() - 1);
        assertTrue(new ChangeTileMove(p, last).applicable(world).isSuccess());
        TerrainTile missing = new TerrainTile(track, varied.getId(), varied.getVariants());
        assertFalse(new ChangeTileMove(p, missing).applicable(world).isSuccess());
    }

    /**
     * Tests that building track keeps the variant of the tile.
     */
    @Test
    public void testTrackChangeKeepsVariant() {
        TerrainTile tile = new TerrainTile(null, 5, 2);
        TrackPiece track = new TrackPiece(TrackConfiguration.getFlatInstance("00000001"),
                world.getTrackTypes().iterator().next(), 0);
        IntPoint2D p = new IntPoint2D(10, 10);
        world.setTile(p, tile);

        new ChangeTrackPieceMove(WorldGenerator.TEST_PLAYER, null, track, p).apply(world);

        assertEquals(new TerrainTile(track, 5, 2), world.getTile(p));
    }

    /**
     * Places standard track on a clear tile.
     *
     * @param p the tile location, which must be clear terrain
     * @return the placed track piece
     */
    private TrackPiece placeTrackOnCountryTile(IntPoint2D p) {
        TerrainTile tile = world.getTile(p);
        assertEquals(TerrainCategory.COUNTRY, world.getTerrain(tile.terrainTypeId()).getCategory());
        TrackType trackType = world.getTrackTypes().stream()
                .filter(type -> type.canBuildOnThisTerrainType(TerrainCategory.COUNTRY)
                        && type.canBuildOnThisTerrainType(TerrainCategory.INDUSTRY)
                        && !type.canBuildOnThisTerrainType(TerrainCategory.OCEAN))
                .findFirst().orElseThrow();
        TrackPiece track = new TrackPiece(TrackConfiguration.getFlatInstance("00000001"), trackType, 0);
        world.setTile(p, new TerrainTile(tile.terrainTypeId(), track));
        return track;
    }

    /**
     * Returns the id of a terrain type of a category.
     *
     * @param category the terrain category
     * @return the id of the first terrain type of that category
     */
    private int terrainOf(TerrainCategory category) {
        return world.getTerrains().stream()
                .filter(terrain -> terrain.getCategory() == category)
                .map(Terrain::getId)
                .findFirst().orElseThrow();
    }

    /**
     * Sets up world.
     */
    @Override
    protected void setupWorld() {
        world = MapFixtureFactory2.getCopy();
    }
}
