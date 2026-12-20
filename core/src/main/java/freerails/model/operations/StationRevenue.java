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

package freerails.model.operations;

import freerails.model.economy.Money;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.transaction.Transaction;
import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.world.UnmodifiableWorld;

import java.util.HashMap;
import java.util.Map;

/**
 * The revenue a player's stations earned this year from the cargo delivered to them. Cargo
 * picked up at a station does not count for it.
 */
public final class StationRevenue {

    private StationRevenue() {}

    /**
     * Adds up the deliveries of the current year by the station that received them.
     *
     * @param world the world with the clock and the transactions
     * @param player the player
     * @return the revenue by station id; a station without deliveries this year is missing
     */
    public static Map<Integer, Money> thisYear(UnmodifiableWorld world, Player player) {
        Clock clock = world.getClock();
        int year = clock.getCurrentYear();
        Map<Integer, Money> revenue = new HashMap<>();
        for (Transaction transaction : world.getTransactions(player)) {
            if (transaction instanceof CargoDeliveryTransaction delivery
                    && clock.getYear(delivery.getTime()) >= year) {
                revenue.merge(delivery.getStationId(), delivery.getAmount(), Money::add);
            }
        }
        return revenue;
    }
}
