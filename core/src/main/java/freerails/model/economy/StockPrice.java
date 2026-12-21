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

package freerails.model.economy;

/**
 * Holds the calculated market and treasury prices for a company's shares.
 * <p>
 * The price per share is calculated as
 * <pre>
 * 2 * (max(net worth, 0) + 5 * max(profit last year, 0))
 * ------------------------------------------------------
 *   2 * public shares + shares held by other railroads
 * </pre>
 * This is the book value per share plus five times the earnings per share, where
 * public shares have full weight and shares held by other railroads half weight.
 * Losses lower the price only through the net worth. The price is calculated in
 * cents and any smaller fraction is truncated. It is never less than
 * {@link EconomyConstants#MIN_STOCK_PRICE}. If the denominator is zero or negative,
 * which a trade of the last shares can cause, it is calculated as if one bundle
 * were held by the public.
 * <p>
 * The buy and sell prices are the prices after the trade of one bundle, so buying
 * raises the price and selling lowers it. Shares the railroad buys back leave the
 * denominator, which makes the treasury prices move twice as much as those of
 * shares traded with other railroads.
 */
public class StockPrice {

    public final SharePrice currentPrice;
    public final SharePrice sellPrice;
    public final SharePrice buyPrice;
    public final SharePrice treasuryBuyPrice;
    public final SharePrice treasurySellPrice;

    /**
     * Calculates current, public-trade, and treasury-trade prices for a share
     * bundle using the same valuation inputs.
     *
     * @param netWorth company net worth
     * @param profitLastYear profit during the previous year
     * @param publicShares shares held by the public
     * @param otherRRShares shares held by other railroads
     */
    public StockPrice(Money netWorth, Money profitLastYear, int publicShares, int otherRRShares) {
        currentPrice = calculateStockPrice(netWorth, profitLastYear, publicShares, otherRRShares);
        sellPrice = calculateStockPrice(netWorth, profitLastYear, publicShares + EconomyConstants.STOCK_BUNDLE_SIZE, otherRRShares - EconomyConstants.STOCK_BUNDLE_SIZE);
        buyPrice = calculateStockPrice(netWorth, profitLastYear, publicShares - EconomyConstants.STOCK_BUNDLE_SIZE, otherRRShares + EconomyConstants.STOCK_BUNDLE_SIZE);
        treasurySellPrice = calculateStockPrice(netWorth, profitLastYear, publicShares + EconomyConstants.STOCK_BUNDLE_SIZE, otherRRShares);
        treasuryBuyPrice = calculateStockPrice(netWorth, profitLastYear, publicShares - EconomyConstants.STOCK_BUNDLE_SIZE, otherRRShares);
    }

    /**
     * Calculates a share price from company net worth, prior-year profit, and
     * the supplied share counts.
     *
     * @param netWorth company net worth
     * @param profitLastYear company profit in the previous year
     * @param publicShares shares held by the public
     * @param otherRRShares shares held by other railroads
     * @return price per share, at least {@link EconomyConstants#MIN_STOCK_PRICE}
     */
    public static SharePrice calculateStockPrice(Money netWorth, Money profitLastYear, int publicShares,
                                                 int otherRRShares) {
        long weightedShares = 2L * publicShares + otherRRShares;
        if (weightedShares <= 0) {
            weightedShares = 2L * EconomyConstants.STOCK_BUNDLE_SIZE;
        }
        // Losses lower the price only through the net worth, and a negative net worth counts as none.
        long value = Math.addExact(Math.max(netWorth.amount(), 0),
                Math.multiplyExact(5, Math.max(profitLastYear.amount(), 0)));
        long cents = Math.multiplyExact(200, value) / weightedShares;
        return new SharePrice(Math.max(cents, EconomyConstants.MIN_STOCK_PRICE.cents()));
    }
}
