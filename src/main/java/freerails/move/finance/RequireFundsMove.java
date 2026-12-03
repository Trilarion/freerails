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

package freerails.move.finance;

import freerails.model.economy.Money;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.CheckMove;
import freerails.move.CompositeMove;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;

/**
 * Checks that a player can afford an amount: the player's current balance must be at least
 * the amount. In a {@link CompositeMove}, it covers the total of all charges of an action,
 * which the charges cannot check one by one because every component is checked against the
 * balance before any charge is applied.
 *
 * @param player the player who pays
 * @param amount the amount the player must be able to pay, not negative
 */
public record RequireFundsMove(@NotNull Player player, @NotNull Money amount) implements CheckMove {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a check that the player can afford the amount.
     *
     * @param player the player who pays
     * @param amount the amount the player must be able to pay, not negative
     * @throws IllegalArgumentException if the amount is negative
     */
    public RequireFundsMove {
        Objects.requireNonNull(player);
        if (!Objects.requireNonNull(amount).isNonNegative()) {
            throw new IllegalArgumentException("The required amount cannot be negative.");
        }
    }

    /**
     * Checks whether the player's balance covers the amount.
     *
     * @param world the world whose state is used
     * @return a status indicating whether the player can afford the amount
     */
    @Override
    public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (world.getCurrentBalance(player).compareTo(amount) < 0) {
            return MoveStatus.fail("You can't afford that!");
        }
        return MoveStatus.OK;
    }
}
