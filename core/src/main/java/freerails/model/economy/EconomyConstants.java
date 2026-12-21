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
 * Fixed values of the game economy: share bundles, bonds, a new company's starting finances, the
 * first-year profit and the lowest price used by stock pricing, train maintenance, the cargo
 * delivery earnings factor, and construction costs that do not depend on definitions.
 */
public final class EconomyConstants {

    /** Number of shares bought or sold in one stock transaction. */
    public static final int STOCK_BUNDLE_SIZE = 10000;
    /** Number of shares a company issues when it is founded. */
    public static final int IPO_SIZE = STOCK_BUNDLE_SIZE * 10;
    /** Default profit for a company during its first year when no prior-year history exists. */
    public static final Money FIRST_YEAR_PROFIT = new Money(100000);
    /** Amount a player receives when issuing one bond. */
    public static final Money BOND_VALUE_ISSUE = new Money(500000);
    /** Amount a player pays when repaying one bond. */
    public static final Money BOND_VALUE_REPAY = new Money(-500000);
    /** Yearly maintenance cost charged per train. */
    public static final Money TRAIN_MAINTENANCE_PER_YEAR = new Money(5000);
    /** Determines how much the player gets for delivering cargo. */
    public static final int CARGO_DELIVERY_EARNINGS_FACTOR = 75;
    /** Construction cost of an engine shop. */
    public static final Money ENGINE_SHOP_BUILD_COST = new Money(10_000);
    /** Interest rate, in percent, of the bond a company issues when it is founded. */
    public static final double INITIAL_BOND_INTEREST_RATE = 5;
    /** Price per share of the stock a company issues when it is founded. */
    public static final SharePrice INITIAL_STOCK_PRICE = new SharePrice(500);
    /** Lowest price per share, a hundredth of {@link #INITIAL_STOCK_PRICE}. */
    public static final SharePrice MIN_STOCK_PRICE = new SharePrice(INITIAL_STOCK_PRICE.cents() / 100);

    /** Prevents instantiation of this constants class. */
    private EconomyConstants() {
    }
}
