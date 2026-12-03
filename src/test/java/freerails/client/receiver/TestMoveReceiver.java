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
package freerails.client.receiver;

import java.util.Objects;

import freerails.move.MoveGenerator;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.model.world.World;

/**
 * An ServerBoundMoveReceiver that executes moves on the world object passed to its constructor.
 */
public class TestMoveReceiver implements ServerBoundMoveReceiver {

    private final World world;

    /**
     * Creates an instance of test move receiver.
     * @param world the world state used by the test.
     */
    public TestMoveReceiver(World world) {
        this.world = Objects.requireNonNull(world);
    }

    /**
     * Performs applicable.
     * @param move the move under test.
     * @return the result of applicable.
     */
    @Override
    public MoveStatus applicable(Move move) {
        return move.applicable(world);
    }

    /**
     * Performs process.
     * @param move the move under test.
     */
    @Override
    public void process(Move move) {
        move.apply(world);
    }

    /**
     * Applies the generated move to the world.
     * @param moveGenerator the move generator to use in the test.
     * @return whether the generated move was applicable.
     */
    @Override
    public MoveStatus processMoveGenerator(MoveGenerator moveGenerator) {
        Move move = moveGenerator.generate(world);
        MoveStatus status = move.applicable(world);
        process(move);
        return status;
    }
}