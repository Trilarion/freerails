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

import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.util.TestUtils;
import freerails.move.game.ChangeGameSpeedMove;
import org.junit.jupiter.api.Test;

import org.jetbrains.annotations.NotNull;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the read-only access to the components of container moves.
 */
public class ContainerMoveTest {

    private static final Player PLAYER = new Player(0, "player0");

    private final Move slow = new ChangeGameSpeedMove(PLAYER, Speed.SLOW);
    private final Move moderate = new ChangeGameSpeedMove(PLAYER, Speed.MODERATE);
    private final Move fast = new ChangeGameSpeedMove(PLAYER, Speed.FAST);

    /**
     * Tests that a move that is not a container is its own only leaf.
     */
    @Test
    public void testLeavesOfPlainMove() {
        assertEquals(List.of(slow), ContainerMove.leaves(slow));
    }

    /**
     * Tests that leaves are found in nested containers, in order.
     */
    @Test
    public void testLeavesOfNestedContainers() {
        Move inner = new TestContainer(List.of(moderate, fast));
        Move middle = new TestContainer(List.of(slow, inner));
        Move outer = new CompositeMove(List.of(middle, slow));

        assertEquals(List.of(slow, moderate, fast, slow), ContainerMove.leaves(outer));
    }

    /**
     * Tests that a container exposes its components without allowing changes.
     */
    @Test
    public void testComponentsAreReadOnly() {
        CompositeMove composite = new CompositeMove(List.of(slow, fast));

        assertEquals(List.of(slow, fast), composite.moves());
        TestUtils.assertThrows(UnsupportedOperationException.class, () -> composite.moves().add(moderate));
        TestUtils.assertThrows(UnsupportedOperationException.class,
                () -> ContainerMove.leaves(composite).add(moderate));
    }

    /**
     * A container other than a composite move, which may also be nested.
     *
     * @param moves the components
     */
    private record TestContainer(@NotNull List<Move> moves) implements ContainerMove {

        @Override
        public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
            return MoveStatus.OK;
        }

        @Override
        public void apply(@NotNull World world) {
        }
    }
}
