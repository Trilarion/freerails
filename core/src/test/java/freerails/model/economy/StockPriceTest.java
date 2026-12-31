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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests stock price behavior.
 */
public class StockPriceTest {

    private static final int BUNDLE = EconomyConstants.STOCK_BUNDLE_SIZE;

    /**
     * Tests the price in cents of a railroad worth $1,000,000 with 100,000 public shares.
     */
    @Test
    public void testPriceInCents() {
        assertEquals(new SharePrice(1000),
                StockPrice.calculateStockPrice(new Money(500_000), new Money(100_000), 10 * BUNDLE, 0));
        // Shares held by other railroads count half.
        assertEquals(new SharePrice(2000),
                StockPrice.calculateStockPrice(new Money(500_000), new Money(100_000), 0, 10 * BUNDLE));
        // Fractions of a cent are cut off.
        assertEquals(new SharePrice(333),
                StockPrice.calculateStockPrice(new Money(100_000), Money.ZERO, 3 * BUNDLE, 0));
    }

    /**
     * Tests that a loss counts as no profit, so it lowers the price only through the net worth.
     */
    @Test
    public void testLossCountsAsNoProfit() {
        SharePrice withoutProfit = StockPrice.calculateStockPrice(new Money(500_000), Money.ZERO, 10 * BUNDLE, 0);
        assertEquals(new SharePrice(500), withoutProfit);
        assertEquals(withoutProfit,
                StockPrice.calculateStockPrice(new Money(500_000), new Money(-100_000), 10 * BUNDLE, 0));
        assertEquals(EconomyConstants.MIN_STOCK_PRICE,
                StockPrice.calculateStockPrice(new Money(-500_000), new Money(-100_000), 10 * BUNDLE, 0));
    }

    /**
     * Tests that buying raises the price and selling lowers it.
     */
    @Test
    public void testTradesMoveThePrice() {
        StockPrice price = new StockPrice(new Money(500_000), new Money(100_000), 5 * BUNDLE, 2 * BUNDLE);
        assertTrue(price.buyPrice.compareTo(price.currentPrice) > 0);
        assertTrue(price.sellPrice.compareTo(price.currentPrice) < 0);
        assertTrue(price.treasuryBuyPrice.compareTo(price.buyPrice) > 0);
        assertTrue(price.treasurySellPrice.compareTo(price.sellPrice) < 0);
    }

    /**
     * Tests that large losses give the lowest price for buying and selling, also for the treasury.
     */
    @Test
    public void testLossesGiveTheLowestPrice() {
        StockPrice price = new StockPrice(new Money(-2_000_000), new Money(-500_000), BUNDLE, BUNDLE);
        SharePrice lowest = EconomyConstants.MIN_STOCK_PRICE;
        assertEquals(lowest, price.currentPrice);
        assertEquals(lowest, price.buyPrice);
        assertEquals(lowest, price.sellPrice);
        assertEquals(lowest, price.treasuryBuyPrice);
        assertEquals(lowest, price.treasurySellPrice);
    }

    /**
     * Tests that running out of shares neither overflows nor gives a negative price.
     */
    @Test
    public void testNoShares() {
        Money netWorth = new Money(500_000);
        SharePrice oneBundle = StockPrice.calculateStockPrice(netWorth, Money.ZERO, BUNDLE, 0);
        assertEquals(oneBundle, StockPrice.calculateStockPrice(netWorth, Money.ZERO, 0, 0));
        assertEquals(oneBundle, StockPrice.calculateStockPrice(netWorth, Money.ZERO, -BUNDLE, 0));

        StockPrice price = new StockPrice(netWorth, Money.ZERO, 0, 0);
        assertTrue(price.buyPrice.cents() > 0);
        assertTrue(price.treasuryBuyPrice.cents() > 0);
        assertEquals(new Money(50_000_000), price.currentPrice.times(100 * BUNDLE));
    }
}
