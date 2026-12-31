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
import freerails.util.TestUtils;
import freerails.move.game.ChangeGameSpeedMove;
import org.junit.jupiter.api.Test;

import org.jetbrains.annotations.NotNull;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests the rules for the components of a composite move and how {@link CompositeMove#of} combines moves.
 */
public class CompositeMoveTest {

    private static final Player PLAYER = new Player(0, "player0");

    private final Move slow = new ChangeGameSpeedMove(PLAYER, Speed.SLOW);
    private final Move moderate = new ChangeGameSpeedMove(PLAYER, Speed.MODERATE);
    private final Move fast = new ChangeGameSpeedMove(PLAYER, Speed.FAST);
    private final Move check = new TestCheck();

    /**
     * Tests that a composite move needs at least two components.
     */
    @Test
    public void testNeedsTwoMoves() {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new CompositeMove(List.of()));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new CompositeMove(List.of(slow)));
        assertEquals(List.of(slow, fast), new CompositeMove(List.of(slow, fast)).moves());
    }

    /**
     * Tests that a composite move cannot contain a composite move.
     */
    @Test
    public void testRejectsNestedCompositeMoves() {
        Move inner = new CompositeMove(List.of(slow, fast));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new CompositeMove(List.of(moderate, inner)));
    }

    /**
     * Tests that a composite move needs a component that is not a check.
     */
    @Test
    public void testRejectsOnlyChecks() {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new CompositeMove(List.of(check, check)));
        assertEquals(List.of(slow, check), new CompositeMove(List.of(slow, check)).moves());
    }

    /**
     * Tests that combining no moves, or only a check, fails.
     */
    @Test
    public void testOfRejectsNoMoveAndCheckAlone() {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> CompositeMove.of(List.of()));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> CompositeMove.of(check));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> CompositeMove.of(check, check));
    }

    /**
     * Tests that a single move is returned as it is.
     */
    @Test
    public void testOfReturnsSingleMove() {
        assertSame(slow, CompositeMove.of(slow));
        assertSame(slow, CompositeMove.of(List.of(slow)));
    }

    /**
     * Tests that two or more moves become a composite move.
     */
    @Test
    public void testOfCombinesMoves() {
        assertEquals(new CompositeMove(List.of(slow, fast)), CompositeMove.of(slow, fast));
    }

    /**
     * Tests that the components of composite moves are taken in their place, in order.
     */
    @Test
    public void testOfFlattensCompositeMoves() {
        Move inner = CompositeMove.of(moderate, fast);
        Move combined = CompositeMove.of(slow, inner, check);

        assertEquals(new CompositeMove(List.of(slow, moderate, fast, check)), combined);
    }

    /**
     * Tests that a failing check refuses the whole composite move.
     */
    @Test
    public void testFailingCheckRefusesComposite() {
        // The check comes first and refuses before any other component looks at the world.
        Move move = CompositeMove.of(check, slow);

        MoveStatus status = move.applicable(null);
        assertFalse(status.isSuccess());
        assertEquals("Refused by the test check.", status.getMessage());
    }

    /**
     * A check that always fails without looking at the world.
     */
    private static final class TestCheck implements CheckMove {

        @Override
        public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
            return MoveStatus.fail("Refused by the test check.");
        }
    }
}
