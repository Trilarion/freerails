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

package freerails.move.station;

import freerails.model.construction.PlacementRules;
import freerails.model.player.Player;
import freerails.model.station.EngineShop;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.Optional;

/**
 * Adds an engine shop at one of a player's stations. It does not charge for it; the
 * engine shop move generator in {@code freerails.move.generator} adds the charge.
 *
 * @param player the owner of the engine shop
 * @param engineShopId the identifier of the new engine shop, unique among the owner's engine shops
 * @param location the location of the station the engine shop is built at
 */
public record AddEngineShopMove(@NotNull Player player, int engineShopId, @NotNull IntPoint2D location)
        implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that adds an engine shop.
     *
     * @param player the owner of the engine shop
     * @param engineShopId the identifier of the new engine shop
     * @param location the location of the station the engine shop is built at
     */
    public AddEngineShopMove {
        Objects.requireNonNull(player);
        Objects.requireNonNull(location);
    }

    /**
     * Checks that the engine shop can be built at the location and that its identifier is new.
     *
     * @param world the world whose state is used
     * @return a status indicating whether the move can be applied
     */
    @Override
    public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        Optional<String> refusal = PlacementRules.checkEngineShopPlacement(world, player, location);
        if (refusal.isPresent()) {
            return MoveStatus.fail(refusal.get());
        }
        if (world.getEngineShops(player).stream().anyMatch(shop -> shop.getId() == engineShopId)) {
            return MoveStatus.fail("Engine shop with id already existing.");
        }
        return MoveStatus.OK;
    }

    /**
     * Adds the engine shop to the world.
     *
     * @param world the world whose state is updated
     */
    @Override
    public void apply(@NotNull World world) {
        MoveStatus status = applicable(world);
        if (!status.isSuccess()) {
            throw new IllegalStateException(status.getMessage());
        }
        world.addEngineShop(player, new EngineShop(engineShopId, location));
    }
}
