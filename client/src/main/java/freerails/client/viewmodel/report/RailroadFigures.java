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

package freerails.client.viewmodel.report;

import freerails.client.format.MoneyFormatter;
import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;

/**
 * A railroad's figures at the broker, ready for display.
 *
 * @param name the player's name
 * @param netWorth the net worth
 * @param cash the cash
 * @param loans the outstanding loans
 * @param bonds the number of outstanding bonds
 * @param sharePrice the price of one share
 * @param holdings who holds how many of the railroad's shares
 */
public record RailroadFigures(String name, String netWorth, String cash, String loans, int bonds, String sharePrice,
                              List<Holding> holdings) {

    /**
     * The shares an owner holds.
     *
     * @param owner the owner: the public, the railroad's treasury, or another player
     * @param shares the number of shares
     */
    public record Holding(String owner, String shares) {
    }

    /**
     * Lays out a railroad's broker report.
     *
     * @param players the players, in the order of the world's player indices
     * @param index the index of the railroad's player
     * @param report the railroad's broker report
     * @param local the local player, whose holding is listed even if it has no shares
     * @return the figures
     */
    static RailroadFigures of(List<Player> players, int index, BrokerReport report, Player local) {
        NumberFormat count = NumberFormat.getIntegerInstance();
        List<Holding> holdings = new ArrayList<>();
        holdings.add(new Holding("Public", count.format(report.publicShares())));
        holdings.add(new Holding("Treasury", count.format(report.treasuryStock())));
        for (int i = 0; i < players.size(); i++) {
            int shares = report.stockHeldInThisRailroad().get(i);
            // The railroad's own shares are its treasury stock.
            if (i != index && (shares > 0 || players.get(i).equals(local))) {
                holdings.add(new Holding(players.get(i).getName(), count.format(shares)));
            }
        }
        return new RailroadFigures(players.get(index).getName(), MoneyFormatter.format(report.netWorth()),
                MoneyFormatter.format(report.cash()), MoneyFormatter.format(report.loansTotal()), report.bonds(),
                MoneyFormatter.format(report.pricePerShare()), List.copyOf(holdings));
    }
}
