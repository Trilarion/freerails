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

import freerails.model.economy.Money;
import freerails.model.economy.SharePrice;
import freerails.model.finance.StockPriceCalculator;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.finance.aggregator.FinancialDataAggregator;
import freerails.model.finance.aggregator.ItemsTransactionAggregator;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.world.UnmodifiableWorld;

import java.util.Arrays;
import java.util.List;

/**
 * The figures that the broker shows for one railroad, covering all its transactions up to and
 * including the current time.
 *
 * @param cash the railroad's cash
 * @param bonds number of outstanding bonds
 * @param loansTotal total value of the outstanding bonds
 * @param netWorth the railroad's net worth
 * @param pricePerShare current price of one of the railroad's shares
 * @param publicShares number of the railroad's shares held by the public
 * @param treasuryStock number of the railroad's own shares that it holds
 * @param stockHeldInThisRailroad number of this railroad's shares held by each railroad, by
 *                                player index
 * @param stockHeldInRailroads number of shares of each railroad that this railroad holds, by
 *                             player index
 */
public record BrokerReport(Money cash, int bonds, Money loansTotal, Money netWorth, SharePrice pricePerShare,
                           int publicShares, int treasuryStock, List<Integer> stockHeldInThisRailroad,
                           List<Integer> stockHeldInRailroads) {

    /**
     * Copies the lists.
     */
    public BrokerReport {
        stockHeldInThisRailroad = List.copyOf(stockHeldInThisRailroad);
        stockHeldInRailroads = List.copyOf(stockHeldInRailroads);
    }

    /**
     * Calculates the broker figures of a railroad.
     *
     * @param world world containing the railroads and their transactions
     * @param player the railroad
     * @return the figures
     */
    public static BrokerReport create(UnmodifiableWorld world, Player player) {
        Time[] times = {Time.ZERO, world.getClock().getCurrentTime().advance()};

        ItemsTransactionAggregator bondAggregator = new ItemsTransactionAggregator(world, player, times);
        bondAggregator.setCategory(TransactionCategory.BOND);
        bondAggregator.aggregate();
        Money loansTotal = bondAggregator.getValues()[0];

        FinancialDataAggregator data = new FinancialDataAggregator(world, player, times);
        data.aggregate();
        int playerIndex = world.getPlayerIndex(player.getId());
        SharePrice pricePerShare = new StockPriceCalculator(world).calculate()[playerIndex].currentPrice;

        return new BrokerReport(world.getCurrentBalance(player), data.getBonds(), loansTotal, data.netWorth(),
                pricePerShare, data.sharesHeldByPublic(), data.treasuryStock(),
                Arrays.stream(data.getStockInThisRRs()).boxed().toList(),
                Arrays.stream(data.getStockInRRs()).boxed().toList());
    }
}
