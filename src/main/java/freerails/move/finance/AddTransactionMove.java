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
package freerails.move.finance;

import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.model.player.Player;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.io.Serial;

/**
 * This {@link Move} adds a {@link Transaction} to a players bank account on the
 * {@link World} object. It does not check whether the player can afford it; combine it
 * with a {@link RequireFundsMove} for that, for example with {@link #affordable}.
 *
 * @param player      the player whose account receives the transaction
 * @param transaction the financial transaction to apply
 */
public record AddTransactionMove(@NotNull Player player, @NotNull Transaction transaction) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a transaction move.
     *
     * @param player      the player whose account receives the transaction
     * @param transaction the financial transaction to apply
     */
    public AddTransactionMove {
        Objects.requireNonNull(player);
        Objects.requireNonNull(transaction);
    }

    /**
     * Returns the move that adds a transaction the player must be able to afford: a charge is
     * combined with a {@link RequireFundsMove} for its amount, income is added as it is.
     *
     * @param player      the player whose account receives the transaction
     * @param transaction the transaction
     * @return the move
     */
    public static @NotNull Move affordable(@NotNull Player player, @NotNull Transaction transaction) {
        Move move = new AddTransactionMove(player, transaction);
        Money amount = transaction.getAmount();
        if (amount.isNonNegative()) {
            return move;
        }
        return CompositeMove.of(move, new RequireFundsMove(player, Money.opposite(amount)));
    }

    /**
     * Checks whether this move can be applied to the supplied world.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (transaction.getTime().compareTo(world.getClock().getCurrentTime()) > 0) {
            return MoveStatus.fail("Transaction time cannot be in the future.");
        }
        return MoveStatus.OK;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        world.addTransaction(player, transaction);
    }

}