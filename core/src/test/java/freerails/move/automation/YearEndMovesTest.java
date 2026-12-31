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

package freerails.move.automation;

import freerails.model.MapFixtureFactory2;
import freerails.model.WorldGenerator;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.BondItemTransaction;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.finance.Broker;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.track.TrackType;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.move.generator.BuildTrackMoveGenerator;
import freerails.move.generator.RemoveTrackMoveGenerator;
import freerails.util.geometry.IntPoint2D;
import freerails.util.serialization.SerializationUtils;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link YearEndMoves}.
 */
public class YearEndMovesTest {

    /**
     * Tests that yearly maintenance follows station track: while a station exists
     * it is charged as station track, and after it is removed nothing is charged
     * for it and nothing is paid out.
     */
    @Test
    public void testMaintenanceFollowsStationTrack() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, new Money(1_000_000_000L),
                world.getClock().getCurrentTime()));
        TrackType terminal = world.getTrackTypes().stream()
                .filter(type -> type.getName().equals("terminal")).findFirst().orElseThrow();
        IntPoint2D start = new IntPoint2D(10, 10);
        for (int i = 0; i < 3; i++) {
            applyAll(world, new BuildTrackMoveGenerator(new IntPoint2D(10 + i, 10), TileTransition.EAST, 0, 0, player)
                    .generate(world));
        }
        Money trackOnly = yearlyMaintenance(world, player);

        applyAll(world, new BuildStationMoveGenerator(start, terminal.getId(), player).generate(world));
        assertTrue(yearlyMaintenance(world, player).amount() < 0);

        applyAll(world, new RemoveTrackMoveGenerator(start, TileTransition.EAST, player).generate(world));
        Money afterRemoval = yearlyMaintenance(world, player);
        assertTrue(afterRemoval.amount() <= 0, "Maintenance must never pay out.");
        assertTrue(afterRemoval.amount() > trackOnly.amount(), "The removed track no longer costs maintenance.");
    }

    /**
     * Returns what a year's maintenance changes the player's balance by. The player has no
     * trains, so this is the maintenance of track and stations.
     *
     * @param world the world, which is not changed
     * @param player the player
     * @return the change of the balance
     */
    private static Money yearlyMaintenance(World world, Player player) {
        assertTrue(world.getTrains(player).isEmpty());
        World copy = (World) SerializationUtils.cloneBySerialisation(world);
        // Maintenance counts track built before the current time.
        copy.getClock().advanceTime();
        Money before = copy.getCurrentBalance(player);
        List<Move> moves = new ArrayList<>();
        YearEndMoves.chargeMaintenance(copy, moves::add);
        moves.forEach(move -> move.apply(copy));
        return Money.subtract(copy.getCurrentBalance(player), before);
    }

    private static void applyAll(World world, Move move) {
        assertTrue(move.applicable(world).isSuccess(), move.applicable(world).getMessage());
        move.apply(world);
    }

    /**
     * Tests that the year-end interest charge uses each outstanding bond's own
     * interest rate and leaves out repaid bonds.
     */
    @Test
    public void testBondInterestUsesEachBondsRate() {
        World world = WorldGenerator.defaultWorld();
        Player player = WorldGenerator.TEST_PLAYER;
        world.addPlayer(player);
        Time now = world.getClock().getCurrentTime();
        for (double rate : Broker.outstandingBondRates(world, player)) {
            world.addTransaction(player, BondItemTransaction.repayBond(rate, now));
        }
        world.addTransaction(player, BondItemTransaction.issueBond(4, now));
        world.addTransaction(player, BondItemTransaction.issueBond(6, now));
        world.addTransaction(player, BondItemTransaction.repayBond(6, now));
        world.addTransaction(player, BondItemTransaction.issueBond(7, now));

        List<Move> moves = new ArrayList<>();
        YearEndMoves.chargeBondInterest(world, moves::add);

        assertEquals(1, moves.size());
        Money before = world.getCurrentBalance(player);
        moves.getFirst().apply(world);
        // 4% and 7% of the bond value; the repaid 6% bond pays nothing.
        assertEquals(Money.subtract(before, Money.divide(Money.multiply(EconomyConstants.BOND_VALUE_ISSUE, 11), 100)),
                world.getCurrentBalance(player));
        assertEquals(TransactionCategory.INTEREST_CHARGE,
                world.getTransaction(player, world.getTransactions(player).size() - 1).getCategory());
    }
}
