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

import freerails.model.finance.Statistics;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.world.UnmodifiableWorld;

/**
 * A player's balance sheet: the figures over the whole game and over the current year.
 *
 * @param year the current game year
 * @param total the figures from the start of the game through the current time
 * @param yearToDate the figures from the start of the current year through the current time
 */
public record BalanceSheet(int year, Statistics total, Statistics yearToDate) {

    /**
     * Calculates the balance sheet of a player through the current game time.
     *
     * @param world world state supplying the clock and transactions
     * @param player player whose balance sheet is calculated
     * @return the balance sheet
     */
    public static BalanceSheet of(UnmodifiableWorld world, Player player) {
        Clock clock = world.getClock();
        Time end = clock.getCurrentTime().advance();
        Statistics total = new Statistics(world, player, new Time[]{Time.ZERO, end});
        Statistics yearToDate = new Statistics(world, player, new Time[]{clock.getTimeAtStartOfCurrentYear(), end});
        return new BalanceSheet(clock.getCurrentYear(), total, yearToDate);
    }
}
