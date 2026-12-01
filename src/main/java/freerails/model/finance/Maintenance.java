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

package freerails.model.finance;

import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.finance.aggregator.ItemsTransactionAggregator;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.track.TrackType;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;

/**
 * Calculates the yearly maintenance costs of a player's track, stations, and trains.
 */
public final class Maintenance {

    /**
     * Prevents instantiation of this utility class.
     */
    private Maintenance() {
    }

    /**
     * Calculates the yearly maintenance of a player's track or stations: for each track type, its
     * yearly maintenance per {@link TrackType#LENGTH_OF_STRAIGHT_TRACK_PIECE} times the
     * length the player owns.
     *
     * @param world world containing the player's track
     * @param player the player
     * @param category {@link TransactionCategory#TRACK_MAINTENANCE} for all non-station track
     *                 types or {@link TransactionCategory#STATION_MAINTENANCE} for station types
     * @return the yearly maintenance cost, as a positive amount
     * @throws IllegalArgumentException if the category is neither of the two
     */
    public static Money yearlyTrackMaintenance(UnmodifiableWorld world, Player player, TransactionCategory category) {
        if (TransactionCategory.TRACK_MAINTENANCE != category && TransactionCategory.STATION_MAINTENANCE != category) {
            throw new IllegalArgumentException(String.valueOf(category));
        }

        Time[] times = {Time.ZERO, world.getClock().getCurrentTime()};
        ItemsTransactionAggregator aggregator = new ItemsTransactionAggregator(world, player, times);
        aggregator.setCategory(TransactionCategory.TRACK);

        Money amount = Money.ZERO;
        for (TrackType trackType : world.getTrackTypes()) {
            // Is the track type the category we are interested in?
            boolean rightType = (TransactionCategory.TRACK_MAINTENANCE == category) != trackType.isStation();
            if (rightType) {
                aggregator.setType(trackType.getId());
                Money cost = Money.divide(Money.multiply(trackType.getYearlyMaintenance(), aggregator.calculateQuantity()),
                        TrackType.LENGTH_OF_STRAIGHT_TRACK_PIECE);
                amount = Money.add(amount, cost);
            }
        }
        return amount;
    }

    /**
     * Calculates the yearly maintenance of a player's trains: the number of trains times
     * {@link EconomyConstants#TRAIN_MAINTENANCE_PER_YEAR}.
     *
     * @param world world containing the player's trains
     * @param player the player
     * @return the yearly maintenance cost, as a positive amount
     */
    public static Money yearlyTrainMaintenance(UnmodifiableWorld world, Player player) {
        return Money.multiply(EconomyConstants.TRAIN_MAINTENANCE_PER_YEAR, world.getTrains(player).size());
    }
}
