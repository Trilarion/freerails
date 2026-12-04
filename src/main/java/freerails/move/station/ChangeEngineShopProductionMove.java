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

import freerails.util.IdentifiableUtils;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.model.player.Player;
import freerails.model.station.EngineShop;
import freerails.model.train.TrainTemplate;
import freerails.model.train.motion.TrainConstants;
import freerails.model.train.TrainConfiguration;
import freerails.move.ClientMove;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.List;
import java.util.Objects;

/**
 * This Move changes what is being built at an engine shop - when a client wants
 * to build a train, it should send an instance of this class to the server.
 *
 * @param player       the owner of the engine shop
 * @param engineShopId the identifier of the engine shop
 * @param production   the trains the engine shop builds afterwards
 */
public record ChangeEngineShopProductionMove(@NotNull Player player, int engineShopId,
                                             @NotNull List<TrainTemplate> production) implements ClientMove {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that changes the production of an engine shop.
     *
     * @param player       the owner of the engine shop
     * @param engineShopId the identifier of the engine shop
     * @param production   the trains the engine shop builds afterwards
     */
    public ChangeEngineShopProductionMove {
        Objects.requireNonNull(player);
        production = List.copyOf(production);
    }

    /**
     * @param player the player the move acts for
     * @return this move made by the supplied player
     */
    @Override
    public @NotNull ChangeEngineShopProductionMove withPlayer(@NotNull Player player) {
        return new ChangeEngineShopProductionMove(player, engineShopId, production);
    }

    /**
     * Checks that the engine shop exists and that every train it should build has a known engine
     * and known wagons, and not too many of them.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (!IdentifiableUtils.containsId(engineShopId, world.getEngineShops(player))) {
            return MoveStatus.fail("Engine shop not existing.");
        }
        for (TrainTemplate template : production) {
            if (!IdentifiableUtils.containsId(template.engineId(), world.getEngines())) {
                return MoveStatus.fail("Unknown engine type ID " + template.engineId());
            }
            if (!TrainConfiguration.hasAllowedNumberOfWagons(template.wagonTypes())) {
                return MoveStatus.fail("A train has at most " + TrainConstants.MAX_NUMBER_OF_WAGONS + " wagons.");
            }
            for (int wagonType : template.wagonTypes()) {
                if (!IdentifiableUtils.containsId(wagonType, world.getCargos())) {
                    return MoveStatus.fail("Unknown wagon type ID " + wagonType);
                }
            }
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
        EngineShop engineShop = world.getEngineShop(player, engineShopId);
        engineShop.setProduction(production);
    }
}
