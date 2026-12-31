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

/*
 *
 */
package freerails.move.finance;

import freerails.model.economy.*;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.WorldGenerator;
import freerails.move.AbstractMoveTestCase;
import freerails.move.Move;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests add transaction move behavior.
 */
public class AddTransactionMoveTest extends AbstractMoveTestCase {

    /**
     * Tests move behavior.
     */
    @Test
    public void testMove() {
        Money currentBalance = getWorld().getCurrentBalance(WorldGenerator.TEST_PLAYER);
        assertEquals(new Money(0), currentBalance);

        Transaction transaction = new Transaction(TransactionCategory.MISC_INCOME, new Money(100), world.getClock().getCurrentTime());
        Move move1 = new AddTransactionMove(WorldGenerator.TEST_PLAYER, transaction);
        assertMoveApplicable(move1);
        assertMoveApplyIsOk(move1);
        currentBalance = getWorld().getCurrentBalance(WorldGenerator.TEST_PLAYER);
        assertEquals(new Money(100), currentBalance);
        assertSurvivesSerialisation(move1);
    }

    /**
     * Tests that an affordable charge is refused without funds, while a plain charge is not.
     */
    @Test
    public void testAffordableChargeNeedsFunds() {
        Money currentBalance = getWorld().getCurrentBalance(WorldGenerator.TEST_PLAYER);
        assertEquals(new Money(0), currentBalance);

        Transaction transaction = new Transaction(TransactionCategory.MISC_INCOME, new Money(-100), world.getClock().getCurrentTime());
        Move move = AddTransactionMove.affordable(WorldGenerator.TEST_PLAYER, transaction);

        // The charge is combined with a funds check, which fails since there is no money in the account.
        assertMoveNotApplicable(move);
        // On its own, the charge does not check the funds.
        assertMoveApplicable(new AddTransactionMove(WorldGenerator.TEST_PLAYER, transaction));
        // Income needs no funds check.
        Transaction income = new Transaction(TransactionCategory.MISC_INCOME, new Money(100), world.getClock().getCurrentTime());
        assertEquals(new AddTransactionMove(WorldGenerator.TEST_PLAYER, income),
                AddTransactionMove.affordable(WorldGenerator.TEST_PLAYER, income));
    }

    /**
     * Tests future-dated transactions are not applicable.
     */
    @Test
    public void testFutureTransactionIsNotApplicable() {
        Transaction transaction = new Transaction(
                TransactionCategory.MISC_INCOME, new Money(100), world.getClock().getCurrentTime().advance());
        Move move = new AddTransactionMove(WorldGenerator.TEST_PLAYER, transaction);

        assertMoveNotApplicable(move);
    }
}