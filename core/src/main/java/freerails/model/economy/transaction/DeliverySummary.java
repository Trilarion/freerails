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

package freerails.model.economy.transaction;

import freerails.model.economy.Money;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Totals of a group of cargo deliveries: the revenue and the delivered quantity of each cargo
 * type.
 *
 * @param revenue total revenue of the deliveries
 * @param quantitiesByCargoType delivered quantity by cargo type ID, in ID order
 */
public record DeliverySummary(Money revenue, SortedMap<Integer, Integer> quantitiesByCargoType) {

    /**
     * Copies the quantities.
     */
    public DeliverySummary {
        quantitiesByCargoType = Collections.unmodifiableSortedMap(new TreeMap<>(quantitiesByCargoType));
    }

    /**
     * Adds up a group of cargo deliveries.
     *
     * @param deliveries the deliveries
     * @return their totals
     */
    public static DeliverySummary of(Collection<CargoDeliveryTransaction> deliveries) {
        Money revenue = Money.ZERO;
        SortedMap<Integer, Integer> quantities = new TreeMap<>();
        for (CargoDeliveryTransaction delivery : deliveries) {
            revenue = Money.add(revenue, delivery.getAmount());
            quantities.merge(delivery.getCargoBatch().cargoTypeId(), delivery.getQuantity(), Integer::sum);
        }
        return new DeliverySummary(revenue, quantities);
    }

    /**
     * Groups cargo deliveries by the train that made them and the station at which it made
     * them, and adds up each group.
     *
     * @param deliveries the deliveries
     * @return the totals of each train and station, in the order of each group's first delivery
     */
    public static SequencedMap<Stop, DeliverySummary> byStop(Collection<CargoDeliveryTransaction> deliveries) {
        Map<Stop, List<CargoDeliveryTransaction>> groups = new LinkedHashMap<>();
        for (CargoDeliveryTransaction delivery : deliveries) {
            Stop stop = new Stop(delivery.getTrainId(), delivery.getStationId());
            groups.computeIfAbsent(stop, key -> new ArrayList<>()).add(delivery);
        }
        SequencedMap<Stop, DeliverySummary> summaries = new LinkedHashMap<>();
        groups.forEach((stop, group) -> summaries.put(stop, of(group)));
        return Collections.unmodifiableSequencedMap(summaries);
    }

    /**
     * A train's stop at a station, at which it delivered cargo.
     *
     * @param trainId the train's ID
     * @param stationId the station's ID
     */
    public record Stop(int trainId, int stationId) {
    }
}
