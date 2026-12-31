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

import freerails.model.cargo.CargoBatch;
import freerails.model.economy.Money;
import freerails.model.simulation.Time;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the totals of {@link DeliverySummary}.
 */
public class DeliverySummaryTest {

    /**
     * Tests that deliveries are grouped by train and station in the order of each group's first
     * delivery, and that each group is added up.
     */
    @Test
    public void testByStop() {
        CargoDeliveryTransaction first = delivery(100, 2, 7, 1, 3);
        CargoDeliveryTransaction second = delivery(50, 4, 8, 1, 3);
        CargoDeliveryTransaction third = delivery(30, 1, 7, 2, 3);
        CargoDeliveryTransaction fourth = delivery(20, 5, 7, 1, 4);

        SequencedMap<DeliverySummary.Stop, DeliverySummary> summaries =
                DeliverySummary.byStop(List.of(first, second, third, fourth));

        assertEquals(List.of(new DeliverySummary.Stop(1, 7), new DeliverySummary.Stop(1, 8),
                new DeliverySummary.Stop(2, 7)), List.copyOf(summaries.keySet()));
        assertEquals(new DeliverySummary(new Money(120), new TreeMap<>(Map.of(3, 2, 4, 5))),
                summaries.get(new DeliverySummary.Stop(1, 7)));
        assertEquals(new DeliverySummary(new Money(50), new TreeMap<>(Map.of(3, 4))),
                summaries.get(new DeliverySummary.Stop(1, 8)));
        assertEquals(new DeliverySummary(new Money(30), new TreeMap<>(Map.of(3, 1))),
                summaries.get(new DeliverySummary.Stop(2, 7)));
    }

    /**
     * Creates a cargo delivery.
     *
     * @param revenue the revenue
     * @param quantity the delivered quantity
     * @param stationId the station
     * @param trainId the train
     * @param cargoTypeId the cargo type
     * @return the delivery
     */
    private static CargoDeliveryTransaction delivery(long revenue, int quantity, int stationId, int trainId,
                                                     int cargoTypeId) {
        CargoBatch batch = new CargoBatch(cargoTypeId, IntPoint2D.ZERO, Time.ZERO, 0);
        return new CargoDeliveryTransaction(new Money(revenue), Time.ZERO, quantity, stationId, trainId, batch);
    }
}
