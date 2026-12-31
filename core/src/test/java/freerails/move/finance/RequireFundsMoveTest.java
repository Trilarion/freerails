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

package freerails.move.finance;

import freerails.model.WorldGenerator;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.world.World;
import freerails.util.TestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the check that a player can afford an amount.
 */
public class RequireFundsMoveTest {

    private World world;

    /**
     * Creates a world in which the test player has a balance of 100.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        world = WorldGenerator.testWorld(true);
        world.addPlayer(WorldGenerator.TEST_PLAYER);
        Money missing = Money.subtract(new Money(100), world.getCurrentBalance(WorldGenerator.TEST_PLAYER));
        world.addTransaction(WorldGenerator.TEST_PLAYER,
                new Transaction(TransactionCategory.MISC_INCOME, missing, world.getClock().getCurrentTime()));
    }

    /**
     * Tests that an amount up to the balance is affordable and a larger one is not.
     */
    @Test
    public void testComparesAmountWithBalance() {
        assertTrue(new RequireFundsMove(WorldGenerator.TEST_PLAYER, new Money(100)).applicable(world).isSuccess());
        assertFalse(new RequireFundsMove(WorldGenerator.TEST_PLAYER, new Money(101)).applicable(world).isSuccess());
    }

    /**
     * Tests that applying the check changes nothing, and that applying a failing check throws.
     */
    @Test
    public void testApplyChangesNothing() {
        new RequireFundsMove(WorldGenerator.TEST_PLAYER, new Money(100)).apply(world);
        assertEquals(new Money(100), world.getCurrentBalance(WorldGenerator.TEST_PLAYER));

        TestUtils.assertThrows(IllegalStateException.class,
                () -> new RequireFundsMove(WorldGenerator.TEST_PLAYER, new Money(101)).apply(world));
    }

    /**
     * Tests that a negative amount is rejected.
     */
    @Test
    public void testRejectsNegativeAmount() {
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new RequireFundsMove(WorldGenerator.TEST_PLAYER, new Money(-1)));
    }
}
