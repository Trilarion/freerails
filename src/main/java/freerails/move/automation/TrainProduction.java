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

package freerails.move.automation;

import freerails.model.player.Player;
import freerails.model.station.EngineShop;
import freerails.model.station.Station;
import freerails.model.train.TrainTemplate;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.station.ChangeEngineShopProductionMove;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the trains ordered at the engine shops.
 */
public final class TrainProduction {

    private TrainProduction() {
    }

    /**
     * The trains ordered at one engine shop that were not built.
     *
     * @param player the owner of the engine shop
     * @param engineShop the engine shop
     * @param notBuilt the number of trains that were not built
     * @param ordered the number of trains that were ordered
     * @param reason why the first of them was not built, or null if the move gave no reason
     */
    public record UnbuiltTrains(Player player, EngineShop engineShop, int notBuilt, int ordered, String reason) {
    }

    /**
     * Builds the trains ordered at each engine shop, in order, and clears the orders. A train the
     * player cannot buy, for example for lack of money, is not built; its order is dropped too.
     *
     * @param world the world, which the move receiver updates with each move it applies
     * @param moveReceiver applies the generated moves
     * @return for each engine shop where some ordered trains were not built, what was not built
     */
    public static List<UnbuiltTrains> buildOrderedTrains(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        List<UnbuiltTrains> unbuilt = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            for (EngineShop engineShop : world.getEngineShops(player)) {
                List<TrainTemplate> production = List.copyOf(engineShop.getProduction());
                if (production.isEmpty()) {
                    continue;
                }

                int notBuilt = 0;
                String reason = null;
                for (TrainTemplate trainTemplate : production) {
                    int engineId = trainTemplate.engineId();
                    List<Integer> wagonTypes = trainTemplate.wagonTypes();

                    // If there are no wagons, set up an automatic schedule.
                    List<Integer> stationIds = world.getStations(player).stream().map(Station::getId).toList();
                    ScheduleState schedule = ScheduleState.initialSchedule(stationIds, wagonTypes.isEmpty());

                    BuildTrainMoves addTrain = new BuildTrainMoves(engineId, wagonTypes, engineShop.getLocation(), player, schedule);
                    Move move = addTrain.createMove(world);

                    // Each train is checked against the world after the trains before it were bought.
                    MoveStatus status = move.applicable(world);
                    if (status.isSuccess()) {
                        moveReceiver.process(move);
                    } else {
                        notBuilt++;
                        if (reason == null) {
                            reason = status.getMessage();
                        }
                    }
                }
                // Removes all orders, built or not.
                moveReceiver.process(new ChangeEngineShopProductionMove(player, engineShop.getId(), new ArrayList<>()));

                if (notBuilt > 0) {
                    unbuilt.add(new UnbuiltTrains(player, engineShop, notBuilt, production.size(), reason));
                }
            }
        }
        return unbuilt;
    }
}
