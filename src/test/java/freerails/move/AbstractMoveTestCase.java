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
import freerails.util.TestUtils;
import freerails.model.player.Player;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.map.PathOnTiles;
import freerails.model.world.World;
import freerails.model.WorldGenerator;
import junit.framework.TestCase;

import java.io.Serializable;

/**
 * All TestCases for moves should extend this class.
 */
public abstract class AbstractMoveTestCase extends TestCase {

    protected World world;
    protected int validEngineId;
    private boolean hasSetupBeenCalled = false;

    /**
     * Creates a abstract move test case.
     */
    public AbstractMoveTestCase() {
    }

    /**
     * Creates an instance of abstract move test case.
     * @param str the str to use in the test.
     */
    public AbstractMoveTestCase(String str) {
        super(str);
    }

    /**
     * Asserts move apply fails.
     * @param move the move under test.
     */
    protected void assertMoveApplyFails(Move move) {
        assertSetupHasBeenCalled();

        MoveStatus status = move.applicable(world);
        assertTrue("Move was unexpectedly applicable", !status.isSuccess());
        TestUtils.assertThrows(RuntimeException.class, () -> move.apply(world));
    }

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
        assertEquals("Reflexivity violated: the move does not equal itself", m, m);

        try {
            Object o = SerializationUtils.cloneBySerialisation(m);
            assertEquals(m, o);
            assertEquals("The hashcodes should be the same!", m.hashCode(), o.hashCode());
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
        assertMoveApplyFails(move);
    }

    /**
     * Asserts setup has been called.
     */
    private void assertSetupHasBeenCalled() {
        assertTrue("AbstractMoveTestCase.setUp has not been called!",
                hasSetupBeenCalled());
    }

    /**
     * Asserts move not applicable.
     * @param move the move under test.
     */
    public void assertMoveNotApplicable(Move move) {
        assertSetupHasBeenCalled();

        MoveStatus status = move.applicable(world);
        assertNotNull(status);
        assertTrue("Move went through when it should have failed", !status.isSuccess());
    }

    /**
     * Asserts move applicable.
     * @param move the move under test.
     */
    public void assertMoveApplicable(Move move) {
        assertSetupHasBeenCalled();

        MoveStatus status = move.applicable(world);
        assertNotNull(status);
        assertEquals("First try failed", MoveStatus.OK, status);

        status = move.applicable(world);
        assertNotNull(status);
        assertEquals("Second try failed, this suggests that the tryDoMove method failed to leave the world unchanged!", MoveStatus.OK, status);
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
    @Override
    protected void setUp() throws Exception {
        super.setUp();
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