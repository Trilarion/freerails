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

package freerails.model.finance.reporting;

import freerails.model.cargo.CargoCategory;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.transaction.ItemTransaction;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;

import java.util.HashMap;
import java.util.Map;

/**
 * A player's income statement: revenue by cargo category, gains on shares sold, interest, and
 * maintenance, over the whole game and over the current year.
 * <p>
 * A gain on shares is realized when the player sells shares of another railroad: the proceeds
 * minus the average price the player paid for the shares of that railroad it held. Trades of the
 * player's own shares are changes in equity, not income, and are left out. The gains are shown
 * only; the stock price does not count them.
 *
 * @param year the current game year
 * @param total the figures of all transactions
 * @param yearToDate the figures of the transactions of the current year
 */
public record IncomeStatement(int year, Figures total, Figures yearToDate) {

    /**
     * Calculates the income statement of a player from all its transactions.
     *
     * @param world world state supplying the clock, cargo types, and transactions
     * @param player player whose income statement is calculated
     * @return the income statement
     */
    public static IncomeStatement of(UnmodifiableWorld world, Player player) {
        int year = world.getClock().getCurrentYear();
        Accumulator total = new Accumulator();
        Accumulator yearToDate = new Accumulator();
        Map<Integer, Holding> holdings = new HashMap<>();
        for (Transaction transaction : world.getTransactions(player)) {
            boolean thisYear = world.getClock().getYear(transaction.getTime()) >= year;
            total.add(world, transaction);
            if (thisYear) {
                yearToDate.add(world, transaction);
            }
            if (transaction instanceof ItemTransaction trade
                    && trade.getCategory() == TransactionCategory.TRANSFER_STOCK
                    && trade.getId() != player.getId()) {
                long gain = holdings.computeIfAbsent(trade.getId(), id -> new Holding()).trade(trade);
                total.shareGains = Math.addExact(total.shareGains, gain);
                if (thisYear) {
                    yearToDate.shareGains = Math.addExact(yearToDate.shareGains, gain);
                }
            }
        }
        return new IncomeStatement(year, total.figures(), yearToDate.figures());
    }

    /**
     * The figures of an income statement over one period. Revenue is positive and costs are
     * negative.
     *
     * @param mail revenue from mail
     * @param passengers revenue from passengers
     * @param fastFreight revenue from fast freight
     * @param slowFreight revenue from slow freight
     * @param bulkFreight revenue from bulk freight
     * @param shareGains gains on shares of other railroads sold, negative for a loss
     * @param interest interest charges
     * @param trainMaintenance train maintenance
     * @param trackMaintenance track maintenance
     * @param stationMaintenance station maintenance
     */
    public record Figures(Money mail, Money passengers, Money fastFreight, Money slowFreight, Money bulkFreight,
                          Money shareGains, Money interest, Money trainMaintenance, Money trackMaintenance,
                          Money stationMaintenance) {

        /**
         * Returns the profit: the sum of all figures.
         *
         * @return the profit
         */
        public Money profit() {
            long sum = 0;
            for (Money money : new Money[]{mail, passengers, fastFreight, slowFreight, bulkFreight, shareGains,
                    interest, trainMaintenance, trackMaintenance, stationMaintenance}) {
                sum = Math.addExact(sum, money.amount());
            }
            return new Money(sum);
        }
    }

    /**
     * The shares of one other railroad that the player holds, and what it paid for them.
     */
    private static final class Holding {

        private long shares;
        private long cost;

        /**
         * Records a purchase or sale of these shares.
         *
         * @param trade the trade: a positive quantity buys at a negative amount, a negative
         *              quantity sells at a positive amount
         * @return the gain realized by a sale, or zero for a purchase
         */
        long trade(ItemTransaction trade) {
            long quantity = trade.getQuantity();
            long amount = trade.getAmount().amount();
            if (quantity >= 0) {
                shares = Math.addExact(shares, quantity);
                cost = Math.subtractExact(cost, amount);
                return 0;
            }
            long sold = Math.min(-quantity, shares);
            long soldCost = shares == 0 ? 0 : Math.multiplyExact(cost, sold) / shares;
            shares -= sold;
            cost -= soldCost;
            return Math.subtractExact(amount, soldCost);
        }
    }

    /**
     * Adds up the transactions of one period.
     */
    private static final class Accumulator {

        private long mail;
        private long passengers;
        private long fastFreight;
        private long slowFreight;
        private long bulkFreight;
        private long shareGains;
        private long interest;
        private long trainMaintenance;
        private long trackMaintenance;
        private long stationMaintenance;

        /**
         * Adds a transaction to the figure it belongs to, if any.
         *
         * @param world world supplying the cargo types
         * @param transaction the transaction
         */
        void add(UnmodifiableWorld world, Transaction transaction) {
            long amount = transaction.getAmount().amount();
            if (transaction instanceof CargoDeliveryTransaction delivery) {
                CargoCategory category = world.getCargo(delivery.getCargoBatch().cargoTypeId()).getCategory();
                switch (category) {
                    case MAIL -> mail += amount;
                    case PASSENGER -> passengers += amount;
                    case FAST_FREIGHT -> fastFreight += amount;
                    case SLOW_FREIGHT -> slowFreight += amount;
                    case BULK_FREIGHT -> bulkFreight += amount;
                }
            }
            switch (transaction.getCategory()) {
                case INTEREST_CHARGE -> interest += amount;
                case TRAIN_MAINTENANCE -> trainMaintenance += amount;
                case TRACK_MAINTENANCE -> trackMaintenance += amount;
                case STATION_MAINTENANCE -> stationMaintenance += amount;
                default -> {
                }
            }
        }

        /**
         * Returns the sums.
         *
         * @return the figures
         */
        Figures figures() {
            return new Figures(new Money(mail), new Money(passengers), new Money(fastFreight),
                    new Money(slowFreight), new Money(bulkFreight), new Money(shareGains), new Money(interest),
                    new Money(trainMaintenance), new Money(trackMaintenance), new Money(stationMaintenance));
        }
    }
}
