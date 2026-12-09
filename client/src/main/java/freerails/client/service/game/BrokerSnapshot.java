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

import freerails.model.economy.Money;
import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;

import java.util.List;
import java.util.Optional;

/**
 * The broker's figures.
 *
 * @param players the players, in the order of the world's player indices
 * @param reports the broker report of each player
 * @param cash the player's cash
 * @param bonds the player's outstanding bonds
 * @param canIssueBond whether the player may issue a bond
 * @param canRepayBond whether the player may repay a bond
 * @param target the railroad whose shares the player looks at, if any
 */
public record BrokerSnapshot(List<Player> players, List<BrokerReport> reports, Money cash, int bonds,
                             boolean canIssueBond, boolean canRepayBond, Optional<Target> target) {

    /**
     * The railroad whose shares the player looks at.
     *
     * @param player the railroad's player
     * @param pricePerShare the price of one share
     * @param sharesHeld the shares the player holds
     * @param canBuy whether the player may buy a bundle of shares
     * @param canSell whether the player may sell a bundle of shares
     */
    public record Target(Player player, Money pricePerShare, int sharesHeld, boolean canBuy, boolean canSell) {}
}
