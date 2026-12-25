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
 * The revenue of the cargo that passed a station this year. Every delivery has two ends, so the
 * same money counts as delivered at one station and as picked up at another; the two amounts must
 * not be added up.
 *
 * @param delivered the revenue of the cargo delivered to the station
 * @param pickedUp the revenue of the delivered cargo that came from the station
 */
public record StationRevenue(Money delivered, Money pickedUp) {

    /** No revenue. */
    public static final StationRevenue NONE = new StationRevenue(Money.ZERO, Money.ZERO);

    /**
     * Adds up the deliveries of the current year at both of their ends. Cargo counts as picked up
     * once it is paid, in the year of the payment. If trains hand it over at other stations on
     * its way, it still counts for the station it came from first.
     *
     * @param world the world with the clock and the transactions
     * @param player the player
     * @return the revenue by station id; a station without revenue this year is missing
     */
    public static Map<Integer, StationRevenue> thisYear(UnmodifiableWorld world, Player player) {
        Clock clock = world.getClock();
        int year = clock.getCurrentYear();
        Map<Integer, StationRevenue> revenue = new HashMap<>();
        for (Transaction transaction : world.getTransactions(player)) {
            if (transaction instanceof CargoDeliveryTransaction delivery
                    && clock.getYear(delivery.getTime()) >= year) {
                Money amount = delivery.getAmount();
                revenue.merge(delivery.getStationId(), new StationRevenue(amount, Money.ZERO), StationRevenue::add);
                revenue.merge(delivery.getCargoBatch().originalStationId(), new StationRevenue(Money.ZERO, amount),
                        StationRevenue::add);
            }
        }
        return revenue;
    }

    /**
     * Adds other revenue of the same station.
     *
     * @param other the other revenue
     * @return the sums
     */
    private StationRevenue add(StationRevenue other) {
        return new StationRevenue(Money.add(delivered, other.delivered), Money.add(pickedUp, other.pickedUp));
    }
}
