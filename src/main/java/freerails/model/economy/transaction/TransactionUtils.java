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

package freerails.model.economy.transaction;

import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.simulation.Time;

/** Factory helpers for financial transactions. */
public class TransactionUtils {

    /** Prevents instantiation of this utility class. */
    private TransactionUtils() {
    }

    /**
     * Creates a transaction that issues one bond.
     *
     * @param interestRate annual interest rate stored with the bond
     * @param time time at which the bond is issued
     * @return bond issuance transaction
     */
    public static BondItemTransaction issueBond(double interestRate, Time time) {
        return new BondItemTransaction(EconomyConstants.BOND_VALUE_ISSUE, time,1, interestRate);
    }

    /**
     * Creates a transaction that repays one bond.
     *
     * @param interestRate annual interest rate of the repaid bond
     * @param time time at which the bond is repaid
     * @return bond repayment transaction
     */
    public static BondItemTransaction repayBond(double interestRate, Time time) {
        return new BondItemTransaction(EconomyConstants.BOND_VALUE_REPAY, time,-1, interestRate);
    }

    /**
     * Creates a transaction recording the issue or withdrawal of shares.
     *
     * @param playerId identifier associated with the stock item
     * @param quantity number of shares
     * @param pricePerShare price per share
     * @param time time of the transaction
     * @return stock issuance transaction
     */
    public static Transaction issueStock(int playerId, int quantity, Money pricePerShare, Time time) {
        // Issue Stock of the Player
        Money amount = Money.multiply(pricePerShare, quantity);
        return new ItemTransaction(TransactionCategory.ISSUE_STOCK, amount, time, quantity, playerId);
    }

    /**
     * Creates a share-transfer transaction at the supplied price.
     *
     * @param playerId identifier of the company whose shares are transferred
     * @param quantity number of shares transferred
     * @param stockPrice price per share
     * @param time time of the transaction
     * @return stock transfer transaction
     */
    public static ItemTransaction buyOrSellStock(int playerId, int quantity, Money stockPrice, Time time) {
        // Buys another Players Stock, Uses another Category
        Money value = Money.multiply(stockPrice, -quantity);
        return new ItemTransaction(TransactionCategory.TRANSFER_STOCK, value, time, quantity, playerId);
    }
}
