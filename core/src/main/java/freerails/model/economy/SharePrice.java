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

import java.io.Serial;
import java.io.Serializable;

/**
 * The price of one share, in cents of the game's unit of account. Share prices need a finer unit
 * than {@link Money}, which counts whole units, because shares are cheap and traded in large
 * bundles.
 *
 * @param cents the price in hundredths of the unit of {@link Money}
 */
public record SharePrice(long cents) implements Serializable, Comparable<SharePrice> {

    @Serial
    private static final long serialVersionUID = 1L;
    public static final SharePrice ZERO = new SharePrice(0);

    /**
     * Creates a price from whole units of money.
     *
     * @param money the price per share in whole units
     * @return the price
     */
    public static SharePrice of(Money money) {
        return new SharePrice(Math.multiplyExact(money.amount(), 100));
    }

    /**
     * Returns the value of a number of shares, rounded toward zero to whole units of money. A
     * bundle of {@link EconomyConstants#STOCK_BUNDLE_SIZE} shares is always worth whole units.
     *
     * @param quantity the number of shares, negative for shares given away
     * @return the value
     */
    public Money times(long quantity) {
        return new Money(Math.multiplyExact(cents, quantity) / 100);
    }

    @Override
    public int compareTo(SharePrice o) {
        return Long.compare(cents, o.cents);
    }
}
