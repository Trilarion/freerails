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

package freerails.client.service.game;

import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;

import java.util.List;
import java.util.Optional;

/**
 * The broker's figures.
 *
 * @param players the players, in the order of the world's player indices
 * @param railroadNames the name of each player's railroad
 * @param reports the broker report of each player
 * @param own the player's own railroad and its shares
 * @param canIssueBond whether the player may issue a bond
 * @param canRepayBond whether the player may repay a bond
 * @param target the other railroad whose shares the player looks at, if any
 */
public record BrokerSnapshot(List<Player> players, List<String> railroadNames, List<BrokerReport> reports,
                             Shares own, boolean canIssueBond, boolean canRepayBond, Optional<Shares> target) {

    /**
     * Which shares of a railroad the player may trade.
     *
     * @param player the railroad's player
     * @param canBuy whether the player may buy a bundle of shares
     * @param canSell whether the player may sell a bundle of shares
     */
    public record Shares(Player player, boolean canBuy, boolean canSell) {}
}
