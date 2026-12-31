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
 *
 */
package freerails.model.track;

import freerails.util.TestUtils;
import freerails.model.MapFixtureFactory2;
import freerails.model.map.TileTransition;
import freerails.model.world.World;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests track piece behavior.
 */
public class TrackPieceTest {

    private World world;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        world = MapFixtureFactory2.getCopy();
    }

    /**
     * Tests equals object behavior.
     */
    @Test
    public void testEqualsObject() {
        TrackConfiguration trackConfiguration = TrackConfiguration.getFlatInstance(TileTransition.NORTH);

        TrackType type0 = world.getTrackType(0);
        TrackType type4 = world.getTrackType(4);

        TrackPiece trackPiece1 = new TrackPiece(trackConfiguration, type0,0);
        assertEquals(trackPiece1, trackPiece1);

        TrackPiece trackPiece2 = new TrackPiece(trackConfiguration, type4,0);
        Assertions.assertNotEquals(trackPiece1, trackPiece2);

        TestUtils.assertCloneBySerializationBehavesWell(trackPiece1);
        TestUtils.assertCloneBySerializationBehavesWell(trackPiece2);
    }

    /**
     * Tests that a new piece contains exactly the requested connection.
     */
    @Test
    public void testCreate() {
        TrackType type = world.getTrackType(0);

        TrackPiece piece = TrackPiece.create(TileTransition.EAST, type, 3);

        assertEquals(TrackConfiguration.getFlatInstance(TileTransition.EAST), piece.trackConfiguration());
        assertEquals(type, piece.trackType());
        assertEquals(3, piece.playerId());
    }

    /**
     * Tests adding and removing connections while keeping the track type and owner.
     */
    @Test
    public void testAddAndRemoveConnections() {
        TrackType type = world.getTrackType(0);
        TrackPiece east = TrackPiece.create(TileTransition.EAST, type, 3);

        TrackPiece straight = east.withConnection(TileTransition.WEST);
        assertEquals(TrackConfiguration.add(east.trackConfiguration(), TileTransition.WEST), straight.trackConfiguration());
        assertEquals(type, straight.trackType());
        assertEquals(3, straight.playerId());

        assertEquals(east, straight.withoutConnection(TileTransition.WEST).orElseThrow());
        assertTrue(east.withoutConnection(TileTransition.EAST).isEmpty());
    }

    /**
     * Tests that changing the track type keeps the configuration and owner.
     */
    @Test
    public void testWithTrackType() {
        TrackPiece piece = TrackPiece.create(TileTransition.EAST, world.getTrackType(0), 3);
        TrackType other = world.getTrackType(4);

        TrackPiece changed = piece.withTrackType(other);

        assertEquals(piece.trackConfiguration(), changed.trackConfiguration());
        assertEquals(other, changed.trackType());
        assertEquals(3, changed.playerId());
    }
}
