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
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveGenerator;
import freerails.move.MoveStatus;
import freerails.network.message.MoveReplyToClient;
import freerails.util.collections.Pair;
import junit.framework.TestCase;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests move precommit queue behavior.
 */
public class MovePrecommitterTest extends TestCase {

    /**
     * Tests try-move status with no queued generator is ignored.
     */
    public void testTryMoveStatusWithEmptyQueueDoesNotThrow() {
        MovePrecommitter precommitter = new MovePrecommitter(null);

        precommitter.fromServer(MoveReplyToClient.forGenerator(MoveStatus.OK));

        assertTrue(precommitter.uncommitted().isEmpty());
        assertTrue(precommitter.precommitted().isEmpty());
    }

    /**
     * Tests a rejection without queued moves does not throw.
     */
    public void testStatusFailureWithoutQueuedMovesDoesNotThrow() {
        MovePrecommitter precommitter = new MovePrecommitter(null);

        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("rejected")));

        assertTrue(precommitter.uncommitted().isEmpty());
        assertTrue(precommitter.precommitted().isEmpty());
    }

    /**
     * Tests a rejection after a precommitted move does not throw.
     */
    public void testStatusFailureAfterPrecommitDoesNotThrow() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        precommitter.toServer(new TestMove(MoveStatus.OK));

        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("rejected")));

        assertTrue(precommitter.precommitted().isEmpty());
    }

    /**
     * Tests a move that is not applicable locally is never applied, also not when later moves
     * are queued behind it.
     */
    public void testInapplicableMoveIsNotApplied() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        CountingMove failing = new CountingMove(false);
        CountingMove later = new CountingMove(true);

        precommitter.toServer(failing);
        precommitter.toServer(later);

        assertEquals(0, failing.applied);
        assertEquals(0, later.applied);
        assertTrue(precommitter.isBlocked());
        assertEquals(2, precommitter.uncommitted().size());
    }

    /**
     * Tests an accepted move generator is applied once and leaves both queues empty.
     */
    public void testAcceptedGeneratorLeavesQueuesEmpty() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        CountingMove move = new CountingMove(true);

        precommitter.toServer(new TestMoveGenerator(move));
        precommitter.fromServer(MoveReplyToClient.forGenerator(MoveStatus.OK));

        assertEquals(1, move.applied);
        assertTrue(precommitter.uncommitted().isEmpty());
        assertTrue(precommitter.precommitted().isEmpty());
    }

    /**
     * Tests the server's rejection of a blocked move clears the block and pre-commits the moves
     * queued behind it.
     */
    public void testRejectionClearsBlockedMove() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        CountingMove failing = new CountingMove(false);
        CountingMove later = new CountingMove(true);
        precommitter.toServer(failing);
        precommitter.toServer(later);

        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("rejected")));

        assertEquals(0, failing.applied);
        assertEquals(1, later.applied);
        assertFalse(precommitter.isBlocked());
        assertTrue(precommitter.uncommitted().isEmpty());
        assertEquals(1, precommitter.precommitted().size());
    }

    /**
     * Tests a blocked generator the server accepts is applied once it is applicable locally, and
     * the reply is matched to it.
     */
    public void testAcceptedBlockedGeneratorIsAppliedOnce() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        CountingMove move = new CountingMove(false);
        precommitter.toServer(new TestMoveGenerator(move));

        move.applicable = true;
        precommitter.fromServer(MoveReplyToClient.forGenerator(MoveStatus.OK));

        assertEquals(1, move.applied);
        assertTrue(precommitter.uncommitted().isEmpty());
        assertTrue(precommitter.precommitted().isEmpty());
    }

    /**
     * Tests a blocked generator the server accepts but that is still not applicable locally is
     * dropped without being applied.
     */
    public void testAcceptedGeneratorInapplicableLocallyIsDropped() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        CountingMove move = new CountingMove(false);
        precommitter.toServer(new TestMoveGenerator(move));

        precommitter.fromServer(MoveReplyToClient.forGenerator(MoveStatus.OK));

        assertEquals(0, move.applied);
        assertTrue(precommitter.uncommitted().isEmpty());
        assertTrue(precommitter.precommitted().isEmpty());
        assertTrue("The server applied a move the client could not.", precommitter.isOutOfSync());
    }

    /**
     * Tests the server's rejection of a pre-committed move marks the local world out of sync,
     * because the move stays applied locally.
     */
    public void testRejectedPrecommittedMoveIsOutOfSync() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        precommitter.toServer(new CountingMove(true));
        assertFalse(precommitter.isOutOfSync());

        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("rejected")));

        assertTrue(precommitter.isOutOfSync());
    }

    /**
     * Tests the server's reason for rejecting a pre-committed move reaches the listener, also
     * after the queues carried over to a new world, and that rejected blocked moves are not
     * reported.
     */
    public void testRejectionListenerGetsReasonsOfPrecommittedMovesOnly() {
        List<String> reasons = new ArrayList<>();
        MovePrecommitter precommitter = new MovePrecommitter(null, reasons::add);
        precommitter.toServer(new CountingMove(true));
        precommitter.toServer(new CountingMove(false));

        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("too expensive")));
        assertEquals(List.of("too expensive"), reasons);

        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("blocked anyway")));
        assertEquals("A blocked move is not reported.", List.of("too expensive"), reasons);

        MovePrecommitter next = precommitter.carryOverTo(null);
        next.toServer(new CountingMove(true));
        next.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("no money")));
        assertEquals(List.of("too expensive", "no money"), reasons);
    }

    /**
     * Tests the server's rejection of a blocked move keeps the local world in sync, because the
     * move was never applied locally either.
     */
    public void testRejectedBlockedMoveStaysInSync() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        precommitter.toServer(new CountingMove(false));

        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("rejected")));

        assertFalse(precommitter.isOutOfSync());
    }

    /**
     * Tests the unanswered moves and generators are pre-committed again on a new world in the
     * order they were sent, and the server's later replies still match them.
     */
    public void testCarryOverRequeuesUnansweredEntriesInOrder() {
        MovePrecommitter precommitter = new MovePrecommitter(null);
        CountingMove first = new CountingMove(true);
        CountingMove generated = new CountingMove(true);
        TestMoveGenerator generator = new TestMoveGenerator(generated);
        CountingMove blocked = new CountingMove(false);
        CountingMove last = new CountingMove(true);
        precommitter.toServer(first);
        precommitter.toServer(generator);
        precommitter.toServer(blocked);
        precommitter.toServer(last);
        precommitter.fromServer(MoveReplyToClient.forMove(MoveStatus.fail("rejected")));
        assertTrue(precommitter.isOutOfSync());

        // On the server's world, the blocked move has become applicable.
        blocked.applicable = true;
        MovePrecommitter next = precommitter.carryOverTo(null);

        assertFalse(next.isOutOfSync());
        assertTrue(next.uncommitted().isEmpty());
        assertEquals(3, next.precommitted().size());
        assertSame(generator, ((Pair<?, ?>) next.precommitted().get(0)).a());
        assertSame(blocked, next.precommitted().get(1));
        assertSame(last, next.precommitted().get(2));
        assertEquals(1, first.applied);
        assertEquals(2, generated.applied);
        assertEquals(1, blocked.applied);
        assertEquals(1, last.applied);

        next.fromServer(MoveReplyToClient.forGenerator(MoveStatus.OK));
        next.fromServer(MoveReplyToClient.forMove(MoveStatus.OK));
        next.fromServer(MoveReplyToClient.forMove(MoveStatus.OK));

        assertTrue(next.precommitted().isEmpty());
        assertTrue(next.uncommitted().isEmpty());
        assertFalse(next.isOutOfSync());
    }

    private static final class CountingMove implements Move {
        private boolean applicable;
        private int applied;

        private CountingMove(boolean applicable) {
            this.applicable = applicable;
        }

        @Override
        public MoveStatus applicable(UnmodifiableWorld world) {
            return applicable ? MoveStatus.OK : MoveStatus.fail("not applicable");
        }

        @Override
        public void apply(World world) {
            applied++;
        }
    }

    private record TestMoveGenerator(Move move) implements MoveGenerator {
        @Override
        public Move generate(UnmodifiableWorld world) {
            return move;
        }

        @Override
        public @NotNull MoveGenerator withPlayer(@NotNull Player player) {
            return this;
        }
    }

    private static final class TestMove implements Move {
        private final MoveStatus status;

        private TestMove(MoveStatus status) {
            this.status = status;
        }

        @Override
        public MoveStatus applicable(UnmodifiableWorld world) {
            return status;
        }

        @Override
        public void apply(World world) {
        }
    }
}
