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

import freerails.model.economy.Money;
import freerails.model.finance.aggregator.NetWorthAggregator;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.world.UnmodifiableWorld;

import java.util.ArrayList;
import java.util.List;

/**
 * The net worth of each railroad at the end of each game year, for the net-worth graph.
 */
public final class NetWorthHistory {

    private NetWorthHistory() {
    }

    /**
     * Returns the first year of the history: the last years up to the current one, but none before
     * the game started.
     *
     * @param clock the clock of the game
     * @param maximumYears the largest number of years to include, at least one
     * @return the year
     */
    public static int firstYear(Clock clock, int maximumYears) {
        return Math.max(clock.getStartYear(), clock.getCurrentYear() - maximumYears + 1);
    }

    /**
     * Returns, for every player of a world, the net worth at the end of each game year from
     * {@link #firstYear} up to the current year. The current year's figure is the net worth so far.
     *
     * @param world the world with the players and their transactions
     * @param maximumYears the largest number of years to include, at least one
     * @return one series per player, in the order in which the world lists the players
     * @throws IllegalArgumentException if {@code maximumYears} is less than one
     */
    public static List<Series> of(UnmodifiableWorld world, int maximumYears) {
        if (maximumYears < 1) {
            throw new IllegalArgumentException("maximumYears must be at least one: " + maximumYears);
        }
        Clock clock = world.getClock();
        int startYear = clock.getStartYear();
        // All years are added up, because the net worth of a year includes the years before it.
        int years = clock.getCurrentYear() - startYear + 1;
        int omittedYears = firstYear(clock, maximumYears) - startYear;
        Time[] times = new Time[years + 1];
        for (int year = 0; year <= years; year++) {
            times[year] = clock.getTimeAtStartOfYear(startYear + year);
        }
        List<Series> history = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            NetWorthAggregator aggregator = new NetWorthAggregator(world, player, times);
            aggregator.aggregate();
            Money[] values = aggregator.getValues();
            List<YearValue> series = new ArrayList<>();
            Money netWorth = Money.ZERO;
            for (int year = 0; year < years; year++) {
                netWorth = Money.add(netWorth, values[year]);
                if (year >= omittedYears) {
                    series.add(new YearValue(startYear + year, netWorth));
                }
            }
            history.add(new Series(player, world.getRailroadName(player), List.copyOf(series)));
        }
        return List.copyOf(history);
    }

    /**
     * The yearly figures of one railroad.
     *
     * @param player the railroad's player
     * @param railroadName the railroad's name
     * @param values one value per year, earliest first
     */
    public record Series(Player player, String railroadName, List<YearValue> values) {
    }

    /**
     * The figure of one game year.
     *
     * @param year the game year
     * @param value the net worth at the end of that year
     */
    public record YearValue(int year, Money value) {
    }
}
