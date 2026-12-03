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
package freerails.client;

import freerails.move.Move;
import freerails.move.MoveGenerator;
import freerails.move.MoveStatus;
import freerails.network.MoveGeneratorReply;
import freerails.model.world.World;
import freerails.util.collections.Pair;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The class pre-commits moves we intend to send to the server and matches the
 * server's replies to them. Moves cannot be undone, so when the local world can
 * no longer match the server's, for example after the server rejects a move that
 * was pre-committed, it reports itself out of sync and the client replaces its
 * world with the server's (see {@link #carryOverTo(World)}). Note, this class
 * does not actually send or receive moves, instead you should call
 * {@code toServer(.)} when a move has been sent to the server and
 * {@code fromServer(.)} when a Move or MoveStatus has been received from
 * the server.
 */
public class MovePrecommitter {

    private static final TaggedLogger logger = Logger.tag("MovePrecommitter");
    /**
     * List of moves and premoves that have been sent to the server and executed
     * on the local world object.
     */
    private final LinkedList<Serializable> precommitted = new LinkedList<>();
    /**
     * List of moves and premoves that have been sent to the server but not
     * executed on the local world object.
     */
    private final LinkedList<Serializable> uncommitted = new LinkedList<>();
    private final World world;
    private final Consumer<String> rejectionListener;
    /**
     * Whether the first move on the uncommitted list failed to go through on
     * the last try.
     */
    private boolean blocked = false;
    private boolean outOfSync = false;

    /**
     * Creates a move precommitter that tells no one about rejected moves.
     *
     * @param world the world whose state is used or updated
     */
    public MovePrecommitter(World world) {
        this(world, reason -> {
        });
    }

    /**
     * Creates a move precommitter that reports the server's reason when the server rejects a move
     * that was already applied locally. A move that was not applicable locally either is not
     * reported, because its sender already learned that it failed.
     *
     * @param world the world whose state is used or updated
     * @param rejectionListener receives the server's reason for each rejected pre-committed move
     */
    public MovePrecommitter(World world, Consumer<String> rejectionListener) {
        this.world = world;
        this.rejectionListener = Objects.requireNonNull(rejectionListener, "rejectionListener");
    }

    /**
     * Returns whether the local world may differ from the server's, so the client should
     * replace it with the server's world.
     *
     * @return whether the local world is out of sync with the server's
     */
    public boolean isOutOfSync() {
        return outOfSync;
    }

    /**
     * Returns the moves and generators that were sent to the server and applied locally, oldest
     * first; a generator is paired with the move it generated.
     *
     * @return a read-only view of the pre-committed moves
     */
    List<Serializable> precommitted() {
        return Collections.unmodifiableList(precommitted);
    }

    /**
     * Returns the moves and generators that were sent to the server but not applied locally,
     * oldest first.
     *
     * @return a read-only view of the uncommitted moves
     */
    List<Serializable> uncommitted() {
        return Collections.unmodifiableList(uncommitted);
    }

    /**
     * Returns whether the first uncommitted move was not applicable on the last try.
     *
     * @return whether pre-committing is blocked
     */
    boolean isBlocked() {
        return blocked;
    }

    /**
     * Creates a precommitter for a world received from the server that keeps the moves and
     * generators the server has not answered yet. The server handles them after it sent that
     * world, so they are pre-committed again on it, in the order they were sent.
     *
     * @param newWorld the world received from the server
     * @return the precommitter for the new world
     */
    public MovePrecommitter carryOverTo(World newWorld) {
        MovePrecommitter next = new MovePrecommitter(newWorld, rejectionListener);

        for (Serializable entry : precommitted) {
            next.uncommitted.addLast(entry instanceof Pair<?, ?> pair ? (Serializable) pair.a() : entry);
        }
        next.uncommitted.addAll(uncommitted);
        next.precommitMoves();

        return next;
    }

    /**
     * Applies a move the server sent: another player's move or one of the server's own.
     * <p>
     * The server has already checked the move against its world. A move that is not applicable
     * here means the worlds differ; that is logged, and the move is applied anyway, as before.
     * Skipping such moves and requesting the server's world instead is not done yet, see
     * docs/development.md.
     *
     * @param move the move
     */
    public void fromServer(Move move) {
        MoveStatus status = move.applicable(world);
        if (!status.isSuccess()) {
            logger.warn("Move from server is not applicable locally: " + status.getMessage());
        }
        move.apply(world);
    }

    /**
     * Indicates that the server has processed a move we sent.
     *
     * @param status the server's verdict on the move
     */
    public void fromServer(MoveStatus status) {
        serverReplied(status, false);
    }

    /**
     * Generates a move from the current world and passes it through server-move precommit handling.
     *
     * @param moveGenerator the move generator
     * @return the from server
     */
    public Move fromServer(MoveGenerator moveGenerator) {
        Move generatedMove = moveGenerator.generate(world);
        fromServer(generatedMove);

        return generatedMove;
    }

    /**
     * Indicates that the server has processed a move generator we sent.
     *
     * @param reply the server's verdict on the generated move
     */
    public void fromServer(MoveGeneratorReply reply) {
        serverReplied(reply.status(), true);
    }

    /**
     * Matches a server reply to the oldest move or generator sent. The server answers in the order
     * it received them, and the pre-committed ones were all sent before the first one still waiting
     * in the uncommitted list.
     *
     * @param status the server's verdict
     * @param forGenerator whether the reply answers a move generator rather than a move
     */
    private void serverReplied(MoveStatus status, boolean forGenerator) {
        precommitMoves();

        if (!precommitted.isEmpty()) {
            Serializable answered = precommitted.removeFirst();
            warnIfMismatched(answered instanceof Pair, forGenerator);

            if (!status.isSuccess()) {
                // The move stays applied locally because moves cannot be undone.
                logger.info("Move rejected by server: " + status.getMessage());
                outOfSync = true;
                String reason = status.getMessage();
                rejectionListener.accept(reason == null || reason.isBlank() ? "No reason given." : reason);
            }
            return;
        }

        if (uncommitted.isEmpty()) {
            logger.warn("Received a server reply without any move or move generator waiting for one.");
            return;
        }

        // The answered move was not applicable locally, so it has not been applied.
        Serializable answered = uncommitted.removeFirst();
        warnIfMismatched(answered instanceof MoveGenerator, forGenerator);

        if (status.isSuccess()) {
            // The server applied it and does not send it back to us.
            Move move = answered instanceof MoveGenerator moveGenerator ? moveGenerator.generate(world) : (Move) answered;
            MoveStatus localStatus = move.applicable(world);

            if (localStatus.isSuccess()) {
                move.apply(world);
            } else {
                logger.warn("Move accepted by server is not applicable locally: " + localStatus.getMessage());
                outOfSync = true;
            }
        } else {
            logger.debug("Clear the blockage " + status.getMessage());
        }

        precommitMoves();
    }

    private static void warnIfMismatched(boolean answeredIsGenerator, boolean forGenerator) {
        if (answeredIsGenerator != forGenerator) {
            logger.warn("Server reply for a " + (forGenerator ? "move generator" : "move")
                    + " answered a queued " + (answeredIsGenerator ? "move generator" : "move") + '.');
        }
    }

    /**
     * Applies the queued moves and generated moves in order while they are applicable, and moves
     * them to the pre-committed list. Stops at the first one that is not applicable, which stays
     * queued and is not applied.
     */
    public void precommitMoves() {
        blocked = false;

        while (!uncommitted.isEmpty() && !blocked) {
            Object first = uncommitted.getFirst();

            if (first instanceof Move move) {
                MoveStatus status = move.applicable(world);

                if (status.isSuccess()) {
                    move.apply(world);
                    uncommitted.removeFirst();
                    precommitted.addLast(move);
                } else {
                    blocked = true;
                }
            } else if (first instanceof MoveGenerator moveGenerator) {
                Move move = moveGenerator.generate(world);
                MoveStatus status = move.applicable(world);

                if (status.isSuccess()) {
                    move.apply(world);
                    uncommitted.removeFirst();
                    precommitted.addLast(new Pair<>(moveGenerator, move));
                } else {
                    blocked = true;
                }
            }
        }
    }

    /**
     * Queues a move or move generator that has been sent to the server and
     * pre-commits the queued moves that are applicable.
     *
     * @param m the move or move generator sent to the server
     */
    public void toServer(Serializable m) {
        uncommitted.addLast(m);
        precommitMoves();
    }

}