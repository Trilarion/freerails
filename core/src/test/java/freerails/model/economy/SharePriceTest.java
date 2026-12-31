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

/**
 * Tests share price behavior.
 */
public class SharePriceTest {

    /**
     * Tests that the value of shares is rounded toward zero to whole units.
     */
    @Test
    public void testTimes() {
        SharePrice price = new SharePrice(5);
        assertEquals(new Money(500), price.times(EconomyConstants.STOCK_BUNDLE_SIZE));
        assertEquals(new Money(-500), price.times(-EconomyConstants.STOCK_BUNDLE_SIZE));
        assertEquals(Money.ZERO, price.times(19));
        assertEquals(Money.ZERO, price.times(-19));
        assertEquals(new Money(1), price.times(20));
    }

    /**
     * Tests the conversion from whole units.
     */
    @Test
    public void testOf() {
        assertEquals(new SharePrice(500), SharePrice.of(new Money(5)));
    }

    /**
     * Tests that the lowest price is a hundredth of the price of a new company's shares.
     */
    @Test
    public void testMinimumPrice() {
        assertEquals(new SharePrice(5), EconomyConstants.MIN_STOCK_PRICE);
        assertEquals(EconomyConstants.INITIAL_STOCK_PRICE.cents(), 100 * EconomyConstants.MIN_STOCK_PRICE.cents());
    }
}
