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
import freerails.model.simulation.Time;
import freerails.model.world.UnmodifiableWorld;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Ranks the railroads by their net worth.
 */
public final class Leaderboard {

    private Leaderboard() {
    }

    /**
     * Ranks all players of a world by their net worth up to the current time, the richest
     * first. Players with the same net worth keep the order in which the world lists them.
     *
     * @param world the world with the players
     * @return one entry per player, richest first
     */
    public static List<Entry> rank(UnmodifiableWorld world) {
        Time[] times = {Time.ZERO, world.getClock().getCurrentTime()};
        List<Entry> entries = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            NetWorthAggregator netWorth = new NetWorthAggregator(world, player, times);
            netWorth.aggregate();
            entries.add(new Entry(player, world.getRailroadName(player), netWorth.getValues()[0], world.getStations(player).size()));
        }
        entries.sort(Comparator.comparingLong((Entry entry) -> entry.netWorth().amount()).reversed());
        return List.copyOf(entries);
    }

    /**
     * One railroad on the leaderboard.
     *
     * @param player the railroad's player
     * @param railroadName the railroad's name
     * @param netWorth the railroad's net worth
     * @param stationCount the number of the railroad's stations
     */
    public record Entry(Player player, String railroadName, Money netWorth, int stationCount) {
    }
}
