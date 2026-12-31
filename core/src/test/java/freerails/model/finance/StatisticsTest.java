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

import freerails.model.economy.transaction.ItemTransaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackProperty;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import freerails.model.WorldGenerator;
import freerails.model.economy.Money;
import org.junit.jupiter.api.Test;


import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests financial transaction helper methods. */
public class StatisticsTest {

    /**
     * Tests track value uses the purchase price, quantity, and length conversion.
     */
    @Test
    public void testCalculateTrackTotalUsesMoneyArithmetic() {
        World world = createWorld(new Money(1_234));
        Player player = new Player(0, "test");
        world.addPlayer(player);
        world.addTransaction(player, new ItemTransaction(
                TransactionCategory.TRACK, Money.ZERO, Time.ZERO, 250, 0));

        Money trackTotal = Statistics.calculateTrackTotal(world, player, Time.ZERO);

        assertEquals(new Money(1_542), trackTotal);
    }

    /**
     * Tests track valuation rejects overflow instead of wrapping a long.
     */
    @Test
    public void testCalculateTrackTotalRejectsOverflow() {
        World world = createWorld(new Money(Long.MAX_VALUE));
        Player player = new Player(0, "test");
        world.addPlayer(player);
        world.addTransaction(player, new ItemTransaction(
                TransactionCategory.TRACK, Money.ZERO, Time.ZERO, 2, 0));

        TestUtils.assertThrows(ArithmeticException.class,
                () -> Statistics.calculateTrackTotal(world, player, Time.ZERO));
    }

    /**
     * Creates a minimal world with a single track type at the supplied price.
     *
     * @param purchasingPrice purchase price assigned to the track type
     * @return world containing the priced track type
     */
    private static World createWorld(Money purchasingPrice) {
        World base = WorldGenerator.testWorld(true);
        TrackType trackType = new TrackType(0, "test-track", TrackCategory.TRACK,
                Set.of(TrackProperty.SINGLE), Money.ZERO, purchasingPrice, Money.ZERO,
                Set.of(), Set.of());
        SortedSet<TrackType> trackTypes = new TreeSet<>();
        trackTypes.add(trackType);

        return new World.Builder()
                .setRules(base.getRules())
                .setTrackTypes(trackTypes)
                .setTerrainTypes(new TreeSet<>(base.getTerrains()))
                .setMapSize(new IntPoint2D(1, 1))
                .build();
    }
}
