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

import freerails.model.economy.Money;
import freerails.model.economy.SharePrice;
import freerails.model.simulation.Time;

import java.io.Serial;
import java.util.Objects;

/**
 * This Transaction represents the charge/credit for buying/selling an item.
 * <p>
 * Characterized by a category, a type, a quantity and an amount of money of course.
 * <p>
 * Example: Buy 4 tiles of standard track
 * <p>
 * Stock transaction: A transaction that occurs when a new company is founded or when a company
 * issues additional shares. Additionally to the values necessary for an item transaction also a player id is needed.
 */
public class ItemTransaction extends Transaction {

    @Serial
    private static final long serialVersionUID = 1L;
    private final int quantity;
    private final int id;

    /**
     * Creates a transaction for a change in the quantity of a categorized item.
     *
     * @param category category identifying the item transaction
     * @param amount monetary debit or credit
     * @param time game time when the transaction occurs
     * @param quantity signed quantity change
     * @param id item type or associated player identifier
     */
    public ItemTransaction(TransactionCategory category, Money amount, Time time, int quantity, int id) {
        super(category, amount, time);
        this.quantity = quantity;
        this.id = id;
    }

    /** {@inheritDoc} */
    @Override
    public boolean equals(Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        ItemTransaction test = (ItemTransaction) obj;
        return id == test.id && quantity == test.quantity;
    }

    /**
     * Returns the signed number of items added or removed.
     *
     * @return quantity change
     */
    public int getQuantity() {
        return quantity;
    }

    /**
     * Returns the type or player identifier associated with this item.
     *
     * @return item type or player identifier
     */
    public int getId() {
        return id;
    }

    /** {@inheritDoc} */
    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), id, quantity);
    }

    /**
     * Returns a diagnostic string containing this transaction's item details.
     *
     * @return formatted transaction details
     */
    @Override
    public String toString() {
        return "ItemTransaction " + getQuantity() + ", type " + id + ", quantity " + quantity + ", money " + getAmount();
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
    public static ItemTransaction issueStock(int playerId, int quantity, SharePrice pricePerShare, Time time) {
        // Issue Stock of the Player
        Money amount = pricePerShare.times(quantity);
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
    public static ItemTransaction buyOrSellStock(int playerId, int quantity, SharePrice stockPrice, Time time) {
        // Buys another Players Stock, Uses another Category
        Money value = stockPrice.times(-quantity);
        return new ItemTransaction(TransactionCategory.TRANSFER_STOCK, value, time, quantity, playerId);
    }
}
