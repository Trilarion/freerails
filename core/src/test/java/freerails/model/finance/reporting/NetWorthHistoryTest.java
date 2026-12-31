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

import freerails.model.WorldGenerator;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.world.World;
import freerails.util.TestUtils;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the yearly figures of {@link NetWorthHistory}.
 */
public class NetWorthHistoryTest {

    private final Player player = new Player(0, "player");
    private World world;

    /**
     * Creates a world in its third year (1842) with income in the first two years.
     */
    @BeforeEach
    protected void setUp() {
        world = WorldGenerator.minimalWorldBuilder(new IntPoint2D(20, 20))
                .setClock(new Clock(1840, 100, new Time(250)))
                .build();
        world.addPlayer(player);
        world.addTransaction(player, income(50, 10));
        world.addTransaction(player, income(70, 120));
        world.addTransaction(player, income(20, 130));
    }

    /**
     * Tests that every year up to the current one has the net worth at its end.
     */
    @Test
    public void testYearsUpToCurrentYear() {
        List<NetWorthHistory.Series> history = NetWorthHistory.of(world, 100);

        assertEquals(List.of(new NetWorthHistory.Series(player, player.getName(), List.of(
                new NetWorthHistory.YearValue(1840, new Money(50)),
                new NetWorthHistory.YearValue(1841, new Money(140)),
                new NetWorthHistory.YearValue(1842, new Money(140))))), history);
    }

    /**
     * Tests that only the last years are returned if the game is longer, and that their net worth
     * includes the income of the years before.
     */
    @Test
    public void testLimitsYears() {
        List<NetWorthHistory.YearValue> values = NetWorthHistory.of(world, 2).getFirst().values();

        assertEquals(List.of(
                new NetWorthHistory.YearValue(1841, new Money(140)),
                new NetWorthHistory.YearValue(1842, new Money(140))), values);
    }

    /**
     * Tests that the history starts with the game until the game is longer than the history.
     */
    @Test
    public void testFirstYear() {
        assertEquals(1840, NetWorthHistory.firstYear(world.getClock(), 100));
        assertEquals(1840, NetWorthHistory.firstYear(world.getClock(), 3));
        assertEquals(1841, NetWorthHistory.firstYear(world.getClock(), 2));
        assertEquals(1842, NetWorthHistory.firstYear(world.getClock(), 1));
    }

    /**
     * Tests that at least one year must be requested.
     */
    @Test
    public void testRejectsNoYears() {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> NetWorthHistory.of(world, 0));
    }

    /**
     * Creates an income transaction.
     *
     * @param amount the income
     * @param ticks when it happens
     * @return the transaction
     */
    private static Transaction income(long amount, int ticks) {
        return new Transaction(TransactionCategory.MISC_INCOME, new Money(amount), new Time(ticks));
    }
}
