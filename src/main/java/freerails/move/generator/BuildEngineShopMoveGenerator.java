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

package freerails.move.generator;

import freerails.model.construction.PlacementRules;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.station.EngineShop;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.AddEngineShopMove;
import freerails.move.AddTransactionMove;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.RefusedMove;
import freerails.move.RequireFundsMove;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.Optional;

/**
 * Generates the move that builds an engine shop at one of the player's stations and charges
 * {@link EconomyConstants#ENGINE_SHOP_BUILD_COST} for it. The engine shop gets the next free
 * identifier of the player's engine shops in the server's world.
 *
 * @param location the location of the station to build the engine shop at
 * @param player the player who builds and pays for the engine shop
 */
public record BuildEngineShopMoveGenerator(@NotNull IntPoint2D location, @NotNull Player player)
        implements ClientMoveGenerator {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a generator that builds an engine shop.
     *
     * @param location the location of the station to build the engine shop at
     * @param player the player who builds and pays for the engine shop
     */
    public BuildEngineShopMoveGenerator {
        Objects.requireNonNull(location);
        Objects.requireNonNull(player);
    }

    /**
     * Returns this generator building the engine shop for the supplied player.
     *
     * @param player the player the generated move acts for
     * @return the rebound generator
     */
    @Override
    public @NotNull BuildEngineShopMoveGenerator withPlayer(@NotNull Player player) {
        return new BuildEngineShopMoveGenerator(location, player);
    }

    /**
     * Generates the move that adds the engine shop, charges its cost, and checks that the
     * player can afford it.
     *
     * @param world the world to generate the move for
     * @return the move, or a {@link RefusedMove} if no engine shop can be built at the location
     */
    @Override
    public Move generate(UnmodifiableWorld world) {
        Optional<String> refusal = PlacementRules.checkEngineShopPlacement(world, player, location);
        if (refusal.isPresent()) {
            return new RefusedMove(refusal.get());
        }
        int engineShopId = world.getEngineShops(player).stream()
                .mapToInt(EngineShop::getId).max().orElse(-1) + 1;
        Money cost = EconomyConstants.ENGINE_SHOP_BUILD_COST;
        Transaction charge = new Transaction(TransactionCategory.STATIONS, Money.opposite(cost),
                world.getClock().getCurrentTime());
        return CompositeMove.of(
                new AddEngineShopMove(player, engineShopId, location),
                new AddTransactionMove(player, charge),
                new RequireFundsMove(player, cost));
    }
}
