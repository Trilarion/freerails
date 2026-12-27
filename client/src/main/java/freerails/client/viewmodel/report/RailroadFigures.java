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
import freerails.client.i18n.Messages;
import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;

/**
 * A railroad's figures at the broker, ready for display.
 *
 * @param name the name of the railroad with that of its player
 * @param president the railroad's player
 * @param netWorth the net worth
 * @param cash the cash
 * @param loans the outstanding loans
 * @param bonds the number of outstanding bonds
 * @param sharePrice the price of one share
 * @param holdings who holds how many of the railroad's shares
 */
public record RailroadFigures(String name, President president, String netWorth, String cash, String loans, int bonds,
                              String sharePrice, List<Holding> holdings) {

    /**
     * The shares an owner holds.
     *
     * @param owner the owner: the public, the railroad's treasury, or another player
     * @param shares the number of shares
     * @param tradable whether this is what the local player holds, and so changes by trading
     */
    public record Holding(String owner, String shares, boolean tradable) {
    }

    /**
     * The president of a railroad, as shown in the portrait.
     *
     * @param playerId the id of the player
     * @param name the name of the player
     * @param initials the initials of the first and the last name
     */
    public record President(int playerId, String name, String initials) {

        /**
         * Describes a player.
         *
         * @param player the player
         * @return the president
         */
        static President of(Player player) {
            return new President(player.getId(), player.getName(), initialsOf(player.getName()));
        }

        /**
         * Returns the initials of a name.
         *
         * @param name the name, for example "James J. Hill"
         * @return the first letters of the first and the last word, for example "JH"
         */
        static String initialsOf(String name) {
            String[] words = name.strip().split("\\s+");
            String initials = firstLetter(words[0]);
            return words.length == 1 ? initials : initials + firstLetter(words[words.length - 1]);
        }

        private static String firstLetter(String word) {
            return word.isEmpty() ? "" : Character.toString(Character.toUpperCase(word.codePointAt(0)));
        }
    }

    /**
     * Lays out a railroad's broker report.
     *
     * @param railroads the railroads, in the order of the world's player indices
     * @param index the index of the railroad's player
     * @param report the railroad's broker report
     * @param local the local player, whose holding is listed even if it has no shares
     * @return the figures
     */
    static RailroadFigures of(List<RailroadChoice> railroads, int index, BrokerReport report, Player local) {
        NumberFormat count = NumberFormat.getIntegerInstance();
        List<Holding> holdings = new ArrayList<>();
        holdings.add(new Holding(Messages.text("broker.public"), count.format(report.publicShares()), false));
        holdings.add(new Holding(Messages.text("broker.treasury"), count.format(report.treasuryStock()),
                railroads.get(index).player().equals(local)));
        for (int i = 0; i < railroads.size(); i++) {
            int shares = report.stockHeldInThisRailroad().get(i);
            // The railroad's own shares are its treasury stock.
            boolean isLocal = railroads.get(i).player().equals(local);
            if (i != index && (shares > 0 || isLocal)) {
                holdings.add(new Holding(railroads.get(i).label(), count.format(shares), isLocal));
            }
        }
        return new RailroadFigures(railroads.get(index).label(), President.of(railroads.get(index).player()),
                MoneyFormatter.format(report.netWorth()),
                MoneyFormatter.format(report.cash()), MoneyFormatter.format(report.loansTotal()), report.bonds(),
                MoneyFormatter.format(report.pricePerShare()), List.copyOf(holdings));
    }
}
