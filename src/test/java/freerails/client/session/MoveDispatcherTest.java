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

package freerails.client.session;

import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.map.MapUpdateMove;
import junit.framework.TestCase;
import org.jetbrains.annotations.NotNull;

import freerails.util.geometry.IntRectangle;
import freerails.move.game.ChangeGameSpeedMove;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import java.util.ArrayList;
import java.util.List;

/**
 * Tests how the move chain fork passes moves to its receivers and map listeners.
 */
public class MoveDispatcherTest extends TestCase {

    private static final Player PLAYER = new Player(0, "player0");

    /**
     * Tests that a replaced map reaches the map listeners as one change of every tile.
     */
    public void testMapReplacedReportsWholeMap() {
        MoveDispatcher fork = new MoveDispatcher();
        List<IntRectangle> changed = new ArrayList<>();
        fork.addMapListener(changed::add);

        fork.mapReplaced(new freerails.util.geometry.IntPoint2D(20, 10));

        assertEquals(List.of(new IntRectangle(0, 0, 20, 10)), changed);
    }

    /**
     * Tests that complete receivers get the container and split receivers get its components.
     */
    public void testSplitsContainers() {
        Move slow = new ChangeGameSpeedMove(PLAYER, Speed.SLOW);
        Move fast = new ChangeGameSpeedMove(PLAYER, Speed.FAST);
        Move pause = new ChangeGameSpeedMove(PLAYER, Speed.PAUSE);
        Move move = CompositeMove.of(slow, CompositeMove.of(fast, pause));

        MoveDispatcher fork = new MoveDispatcher();
        List<Move> complete = new ArrayList<>();
        List<Move> split = new ArrayList<>();
        fork.addCompleteMoveReceiver(complete::add);
        fork.addSplitMoveReceiver(split::add);
        fork.process(move);

        assertEquals(List.of(move), complete);
        assertEquals(List.of(slow, fast, pause), split);
    }

    /**
     * Tests that a removed complete receiver no longer gets moves.
     */
    public void testRemovedCompleteReceiverGetsNoMoves() {
        MoveDispatcher fork = new MoveDispatcher();
        List<Move> complete = new ArrayList<>();
        MoveReceiver receiver = complete::add;
        fork.addCompleteMoveReceiver(receiver);
        fork.removeCompleteMoveReceiver(receiver);
        fork.process(new ChangeGameSpeedMove(PLAYER, Speed.FAST));

        assertTrue(complete.isEmpty());
    }

    /**
     * Tests that map listeners hear about a map update inside a container, such as the
     * tile change of a new industry.
     */
    public void testNotifiesMapListenersOfMapUpdatesInContainer() {
        IntRectangle tiles = new IntRectangle(3, 4, 1, 1);
        Move move = new CompositeMove(List.of(new TestMapUpdateMove(tiles), new ChangeGameSpeedMove(PLAYER, Speed.FAST)));

        MoveDispatcher fork = new MoveDispatcher();
        List<IntRectangle> changed = new ArrayList<>();
        fork.addMapListener(changed::add);
        fork.process(move);

        assertEquals(List.of(tiles), changed);
    }

    /**
     * Tests that map updates in the first column or row reach the map listeners and that only
     * empty rectangles are skipped.
     */
    public void testNotifiesMapListenersOfUpdatesAtMapEdgeAndSkipsEmptyRectangles() {
        IntRectangle firstColumn = new IntRectangle(0, 4, 1, 1);
        IntRectangle firstRow = new IntRectangle(3, 0, 1, 1);
        IntRectangle empty = new IntRectangle(0, 0, 0, 0);

        MoveDispatcher fork = new MoveDispatcher();
        List<IntRectangle> changed = new ArrayList<>();
        fork.addMapListener(changed::add);
        fork.process(new TestMapUpdateMove(firstColumn));
        fork.process(new TestMapUpdateMove(firstRow));
        fork.process(new TestMapUpdateMove(empty));

        assertEquals(List.of(firstColumn, firstRow), changed);
    }

    /**
     * A map update that changes nothing and reports a fixed rectangle.
     *
     * @param tiles the rectangle reported as updated
     */
    private record TestMapUpdateMove(IntRectangle tiles) implements MapUpdateMove {

        /**
         * Reports that the move can always be applied.
         *
         * @param world the world to check against
         * @return {@link MoveStatus#OK}
         */
        @Override
        public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
            return MoveStatus.OK;
        }

        /**
         * Does nothing.
         *
         * @param world the world to change
         */
        @Override
        public void apply(@NotNull World world) {
        }

        /**
         * Returns the rectangle supplied at construction.
         *
         * @return the updated tiles
         */
        @Override
        public IntRectangle getUpdatedTiles() {
            return tiles;
        }
    }
}
