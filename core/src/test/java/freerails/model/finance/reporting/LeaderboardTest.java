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
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.station.Station;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the ranking of the railroads by {@link Leaderboard}.
 */
public class LeaderboardTest {

    /**
     * Tests that the richest railroad comes first, that ties keep the world's player order, and
     * that the station count is reported.
     */
    @Test
    public void testRanksByNetWorth() {
        World world = WorldGenerator.minimalWorldBuilder(new IntPoint2D(20, 20))
                .setClock(new Clock(1840, 100, new Time(250)))
                .build();
        Player first = new Player(0, "first");
        Player second = new Player(1, "second");
        Player third = new Player(2, "third");
        Player fourth = new Player(3, "fourth");
        for (Player player : List.of(first, second, third, fourth)) {
            world.addPlayer(player);
        }
        world.addTransaction(first, income(100, 10));
        world.addTransaction(second, income(300, 20));
        world.addStation(first, new Station(0, new IntPoint2D(4, 5), "Central", CargoBatchBundle.EMPTY));

        List<Leaderboard.Entry> ranking = Leaderboard.rank(world);

        assertEquals(List.of(
                new Leaderboard.Entry(second, "second", new Money(300), 0),
                new Leaderboard.Entry(first, "first", new Money(100), 1),
                new Leaderboard.Entry(third, "third", Money.ZERO, 0),
                new Leaderboard.Entry(fourth, "fourth", Money.ZERO, 0)), ranking);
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
