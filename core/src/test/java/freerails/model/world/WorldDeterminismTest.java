/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the FreeRails Team, either version 3 of the License, or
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

package freerails.model.world;

import freerails.util.serialization.SerializationUtils;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.finance.reporting.BalanceSheet;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.simulation.Time;
import freerails.model.player.Player;
import freerails.model.map.TileTransition;
import freerails.model.map.PathOnTiles;
import freerails.model.train.Train;
import freerails.model.train.motion.TrainState;
import freerails.model.train.motion.TrainMotion;
import freerails.move.finance.AddTransactionMove;
import freerails.move.game.AdvanceClockMove;
import freerails.util.geometry.IntPoint2D;
import freerails.model.WorldGenerator;
import org.junit.jupiter.api.Test;


import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests world determinism behavior.
 */
public class WorldDeterminismTest {

    /**
     * Tests equivalent worlds advance identically through the same moves and ticks behavior.
     */
    @Test
    public void testEquivalentWorldsAdvanceIdenticallyThroughTheSameMovesAndTicks() {
        Player firstPlayer = new Player(1, "One");
        Player secondPlayer = new Player(1, "One");
        World first = createWorld(firstPlayer);
        World second = createWorld(secondPlayer);

        for (int tick = 0; tick < 6; tick++) {
            new AdvanceClockMove(Player.AUTHORITATIVE).apply(first);
            new AdvanceClockMove(Player.AUTHORITATIVE).apply(second);
            if (tick == 2) {
                new AddTransactionMove(firstPlayer, transaction(75, first.getClock().getCurrentTime())).apply(first);
                new AddTransactionMove(secondPlayer, transaction(75, second.getClock().getCurrentTime())).apply(second);
            }
        }

        Train firstTrain = first.getTrain(firstPlayer, 2);
        Train secondTrain = second.getTrain(secondPlayer, 2);
        assertEquals(first.getClock().getCurrentTime(), second.getClock().getCurrentTime());
        assertEquals(firstTrain.getLocation(first.getClock().getCurrentTime()),
                secondTrain.getLocation(second.getClock().getCurrentTime()));
        assertEquals(firstTrain.findCurrentMotion(first.getClock().getCurrentTime().ticks()).getTrainState(),
                secondTrain.findCurrentMotion(second.getClock().getCurrentTime().ticks()).getTrainState());
        assertEquals(firstTrain.getCargoBatchBundle(), secondTrain.getCargoBatchBundle());
        assertEquals(first.getCurrentBalance(firstPlayer), second.getCurrentBalance(secondPlayer));
        assertEquals(first.getTransactions(firstPlayer), second.getTransactions(secondPlayer));
        assertEquals(first, second);
    }

    /**
     * Tests repeated model queries do not mutate the world or train behavior.
     */
    @Test
    public void testRepeatedModelQueriesDoNotMutateTheWorldOrTrain() {
        Player player = new Player(1, "One");
        World world = createWorld(player);
        World beforeQueries = (World) SerializationUtils.cloneBySerialisation(world);
        Train train = world.getTrain(player, 2);
        Time currentTime = world.getClock().getCurrentTime();
        Set<?> expectedSections = new HashSet<>(train.occupiedTrackSection(currentTime));
        Money expectedBalance = world.getCurrentBalance(player);
        var expectedTotal = BalanceSheet.of(world, player).total();
        var expectedYtd = BalanceSheet.of(world, player).yearToDate();

        for (int query = 0; query < 5; query++) {
            assertEquals(TrainState.READY, train.findCurrentMotion(currentTime.ticks()).getTrainState());
            assertEquals(new IntPoint2D(2, 0), train.getLocation(currentTime));
            Set<?> sections = train.occupiedTrackSection(currentTime);
            assertEquals(expectedSections, sections);
            sections.clear();
            assertEquals(expectedSections, train.occupiedTrackSection(currentTime));
            assertEquals(4, train.getCargoBatchBundle().getAmountOfType(train.getConsist().getFirst()));
            assertEquals(expectedBalance, world.getCurrentBalance(player));

            var report = BalanceSheet.of(world, player);
            assertEquals(expectedTotal.getLoans(), report.total().getLoans());
            assertEquals(expectedTotal.getEquity(), report.total().getEquity());
            assertEquals(expectedYtd.getLoans(), report.yearToDate().getLoans());
            assertEquals(expectedYtd.getEquity(), report.yearToDate().getEquity());
        }

        assertEquals(beforeQueries, world);
    }

    /**
     * Creates world.
     * @param player the player used by this test.
     * @return the result of create world.
     */
    private static World createWorld(Player player) {
        World world = WorldGenerator.defaultWorld();
        world.addPlayer(player);
        int engineId = world.getEngines().iterator().next().getId();
        int cargoId = world.getCargos().iterator().next().getId();
        Train train = new Train(2, engineId);
        train.setConsist(List.of(cargoId));
        CargoBatchBundle cargo = new CargoBatchBundle();
        cargo.addCargo(new CargoBatch(cargoId, IntPoint2D.ZERO, new Time(0), 0), 4);
        train.setCargoBatchBundle(cargo);
        TrainMotion motion = new TrainMotion(
                new PathOnTiles(IntPoint2D.ZERO, List.of(TileTransition.EAST, TileTransition.EAST)),
                24, 20, TrainState.READY);
        world.addTrain(player, train);
        world.addActivity(player, train.getId(), motion);
        world.addTransaction(player, transaction(10, Time.ZERO));
        return world;
    }

    /**
     * Performs transaction.
     * @param amount the amount to use in the test.
     * @param time the time to use in the test.
     * @return the result of transaction.
     */
    private static Transaction transaction(long amount, Time time) {
        return new Transaction(TransactionCategory.MISC_INCOME, new Money(amount), time);
    }
}
