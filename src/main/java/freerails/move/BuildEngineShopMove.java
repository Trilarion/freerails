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

import freerails.model.construction.PlacementRules;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.station.EngineShop;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.Optional;

/**
 * Builds an engine shop at an existing station.
 */
public class BuildEngineShopMove implements ClientMove {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Player player;
    private final EngineShop engineShop;

    /**
     * Creates a move to build the specified engine shop.
     *
     * @param player owner of the shop
     * @param engineShop shop to build
     */
    public BuildEngineShopMove(@NotNull Player player, @NotNull EngineShop engineShop) {
        this.player = player;
        this.engineShop = new EngineShop(engineShop);
    }

    /**
     * Returns this move building the shop for the supplied player.
     *
     * @param player the player the move acts for
     * @return the rebound move
     */
    @Override
    public @NotNull BuildEngineShopMove withPlayer(@NotNull Player player) {
        return new BuildEngineShopMove(player, engineShop);
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof BuildEngineShopMove other)) {
            return false;
        }
        return Objects.equals(player, other.player)
                && engineShop.getId() == other.engineShop.getId()
                && Objects.equals(engineShop.getLocation(), other.engineShop.getLocation());
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        return Objects.hash(player, engineShop.getId(), engineShop.getLocation());
    }

    /**
     * Checks whether this move can be applied to the supplied world.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public Status applicable(@NotNull UnmodifiableWorld world) {
        Optional<String> refusal = PlacementRules.checkEngineShopPlacement(world, player, engineShop.getLocation());
        if (refusal.isPresent()) {
            return Status.fail(refusal.get());
        }
        if (world.getEngineShops(player).stream().anyMatch(shop -> shop.getId() == engineShop.getId())) {
            return Status.fail("Engine shop with id already existing.");
        }
        if (world.getCurrentBalance(player).amount() < EconomyConstants.ENGINE_SHOP_BUILD_COST.amount()) {
            return Status.fail("You can't afford that!");
        }
        return Status.OK;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        Status status = applicable(world);
        if (!status.isSuccess()) {
            throw new IllegalStateException(status.getMessage());
        }
        world.addEngineShop(player, new EngineShop(engineShop));
        Transaction transaction = new Transaction(TransactionCategory.STATIONS,
                Money.opposite(EconomyConstants.ENGINE_SHOP_BUILD_COST), world.getClock().getCurrentTime());
        world.addTransaction(player, transaction);
    }
}
