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
package freerails.move;

import freerails.util.serialization.SerializationUtils;
import freerails.model.train.Train;
import freerails.util.geometry.IntPoint2D;
import freerails.model.player.Player;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.map.PathOnTiles;
import freerails.model.world.World;
import freerails.model.WorldGenerator;
import org.junit.jupiter.api.BeforeEach;


import java.io.Serializable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * All TestCases for moves should extend this class.
 */
public abstract class AbstractMoveTestCase {

    protected World world;
    protected int validEngineId;
    private boolean hasSetupBeenCalled = false;

    /**
     * Asserts move apply is ok.
     * @param move the move under test.
     */
    protected void assertMoveApplyIsOk(Move move) {
        assertSetupHasBeenCalled();

        MoveStatus status = move.applicable(world);
        assertEquals(MoveStatus.OK, status);
        move.apply(world);
    }

    /**
     * This method asserts that if we serialise then deserialize the specified
     * move, the specified move is equal to the deserialized move. The assertion
     * depends on the move being serializable and the equals method being
     * implemented correctly. Also checks that the hashcode does not change.
     *
     * @param m m
     */
    protected void assertSurvivesSerialisation(Serializable m) {
        assertEquals(m, m, "Reflexivity violated: the move does not equal itself");

        try {
            Object o = SerializationUtils.cloneBySerialisation(m);
            assertEquals(m, o);
            assertEquals(m.hashCode(), o.hashCode(), "The hashcodes should be the same!");
        } catch (Exception e) {
            fail();
        }
    }

    /**
     * Asserts ok and repeatable.
     * @param move the move under test.
     */
    protected void assertOkAndRepeatable(Move move) {
        assertSetupHasBeenCalled();

        // Do move
        assertMoveApplicable(move);
        assertMoveApplyIsOk(move);
        assertMoveApplicable(move);
        assertMoveApplyIsOk(move);
    }

    /**
     * Generally moves should not be repeatable. For example, if we have just
     * removed a piece of track, that piece of track is gone, so we cannot
     * remove it again.
     *
     * @param move the move whose repeatability is checked.
     */
    public void assertOkButNotRepeatable(Move move) {
        assertSetupHasBeenCalled();

        assertMoveApplicable(move);
        assertMoveApplyIsOk(move);
        assertMoveNotApplicable(move);
    }

    /**
     * Asserts setup has been called.
     */
    private void assertSetupHasBeenCalled() {
        assertTrue(hasSetupBeenCalled(), "AbstractMoveTestCase.setUp has not been called!");
    }

    /**
     * Asserts move not applicable.
     * @param move the move under test.
     */
    public void assertMoveNotApplicable(Move move) {
        assertSetupHasBeenCalled();

        MoveStatus status = move.applicable(world);
        assertNotNull(status);
        assertFalse(status.isSuccess(), "Move went through when it should have failed");
    }

    /**
     * Asserts move applicable.
     * @param move the move under test.
     */
    public void assertMoveApplicable(Move move) {
        assertSetupHasBeenCalled();

        MoveStatus status = move.applicable(world);
        assertNotNull(status);
        assertEquals(MoveStatus.OK, status, "First try failed");

        status = move.applicable(world);
        assertNotNull(status);
        assertEquals(MoveStatus.OK, status,
                "Second try failed, this suggests that the tryDoMove method failed to leave the world unchanged!");
    }

    /**
     * Returns player.
     * @return the result of get player.
     */
    protected Player getPlayer() {
        return world.getPlayer(0);
    }

    /**
     * Returns world.
     * @return the result of get world.
     */
    public World getWorld() {
        return world;
    }

    /**
     * Sets world.
     * @param world the world used by this test.
     */
    public void setWorld(World world) {
        this.world = world;
    }

    /**
     * Indicates whether setup been called is present.
     * @return whether setup been called is present.
     */
    private boolean hasSetupBeenCalled() {
        return hasSetupBeenCalled;
    }

    /**
     * Sets has setup been called.
     * @param hasSetupBeenCalled the has setup been called to use in the test.
     */
    public void setHasSetupBeenCalled(boolean hasSetupBeenCalled) {
        this.hasSetupBeenCalled = hasSetupBeenCalled;
    }

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        hasSetupBeenCalled = true;
        setupWorld();
    }

    /**
     * Sets up world.
     */
    protected void setupWorld() {
        world = WorldGenerator.defaultWorld();

        validEngineId = world.getEngines().iterator().next().getId(); // more or less gets a valid id of an engine
        // Set the time..
        world.addPlayer(WorldGenerator.TEST_PLAYER);
        // add a train
        world.addTrain(WorldGenerator.TEST_PLAYER, new Train(0, validEngineId));
    }

    /**
     * Asserts track here.
     * @param x the x to use in the test.
     * @param y the y to use in the test.
     */
    protected void assertTrackHere(int x, int y) {

        TerrainTile tile = world.getTile(new IntPoint2D(x, y));
        assertTrue(tile.hasTrack());
    }

    /**
     * Asserts track here.
     * @param path the path to use in the test.
     */
    protected void assertTrackHere(PathOnTiles path) {
        IntPoint2D start = path.getStart();
        int x = start.x();
        int y = start.y();
        for (int i = 0; i < path.steps(); i++) {
            assertTrackHere(x, y);
            TileTransition tileTransition = path.getStep(i);
            x += tileTransition.deltaX;
            y += tileTransition.deltaY;
            assertTrackHere(x, y);
        }
    }
}