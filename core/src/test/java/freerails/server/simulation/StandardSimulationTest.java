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

package freerails.server.simulation;

import freerails.model.MapFixtureFactory2;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.simulation.Time;
import freerails.model.station.EngineShop;
import freerails.model.train.TrainTemplate;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.game.AdvanceClockMove;
import freerails.util.geometry.IntPoint2D;
import freerails.move.TestConstruction;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests {@link StandardSimulation}: its timing and the messages about trains that were not built.
 */
public class StandardSimulationTest {

    /**
     * Tests that a paused game builds ordered trains but does not advance the clock.
     */
    @Test
    public void testPausedGameDoesNotAdvanceTheClock() {
        World world = MapFixtureFactory2.getCopy();
        world.setSpeed(Speed.PAUSE);
        Time before = world.getClock().getCurrentTime();
        StandardSimulation simulation = new StandardSimulation();

        List<Move> moves = new ArrayList<>();
        simulation.update(world, applyingTo(world, moves), (player, message) -> fail(message));
        simulation.update(world, applyingTo(world, moves), (player, message) -> fail(message));

        assertTrue(moves.stream().noneMatch(move -> move instanceof AdvanceClockMove));
        assertEquals(before, world.getClock().getCurrentTime());
    }

    /**
     * Tests that a running game advances the clock once the first tick is due.
     * @throws InterruptedException if interrupted while waiting for the tick.
     */
    @Test
    public void testRunningGameAdvancesTheClock() throws InterruptedException {
        World world = MapFixtureFactory2.getCopy();
        world.setSpeed(Speed.SLOW);
        Time before = world.getClock().getCurrentTime();
        StandardSimulation simulation = new StandardSimulation();
        simulation.restart();
        Thread.sleep(2);

        List<Move> moves = new ArrayList<>();
        simulation.update(world, applyingTo(world, moves), (player, message) -> fail(message));

        assertTrue(moves.stream().anyMatch(move -> move instanceof AdvanceClockMove));
        assertTrue(world.getClock().getCurrentTime().ticks() > before.ticks());
    }

    /**
     * Tests that a late update knows how far it is behind, and that a paused game is not behind.
     * @throws InterruptedException if interrupted while waiting for the ticks.
     */
    @Test
    public void testKnowsHowFarItIsBehind() throws InterruptedException {
        World world = MapFixtureFactory2.getCopy();
        world.setSpeed(Speed.FAST);
        StandardSimulation simulation = new StandardSimulation();
        assertEquals(0, simulation.behindMillis());
        simulation.restart();
        Thread.sleep(60);

        simulation.update(world, applyingTo(world, new ArrayList<>()), (player, message) -> fail(message));
        assertTrue(simulation.behindMillis() >= 50);

        world.setSpeed(Speed.PAUSE);
        simulation.update(world, applyingTo(world, new ArrayList<>()), (player, message) -> fail(message));
        assertEquals(0, simulation.behindMillis());
    }

    /**
     * Tests that the player is told about the ordered trains that were not built.
     */
    @Test
    public void testPlayerIsToldAboutTrainsNotBuilt() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        IntPoint2D stationLocation = buildStationWithTrack(world, player);
        world.addEngineShop(player, new EngineShop(0, stationLocation));
        int engineId = world.getEngines().iterator().next().getId();
        List<TrainTemplate> order = List.of(new TrainTemplate(engineId, List.of(0)),
                new TrainTemplate(engineId, List.of(0)), new TrainTemplate(engineId, List.of(0)));
        world.getEngineShop(player, 0).setProduction(order);
        Money price = world.getEngine(engineId).getPrice();
        Money missing = Money.subtract(price, world.getCurrentBalance(player));
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, missing,
                world.getClock().getCurrentTime()));

        List<String> messages = new ArrayList<>();
        StandardSimulation.buildTrains(world, move -> move.apply(world), (receiver, message) -> {
            assertEquals(player, receiver);
            messages.add(message);
        });

        assertEquals(1, world.getTrains(player).size());
        assertEquals(1, messages.size());
        assertTrue(messages.getFirst().startsWith("2 of 3 trains ordered at "), messages.getFirst());
        assertTrue(messages.getFirst().endsWith("were not built: You can't afford that!"), messages.getFirst());
    }

    /**
     * Tests that a fully affordable order is built without a message.
     */
    @Test
    public void testAffordableOrderIsBuiltWithoutMessage() {
        World world = MapFixtureFactory2.getCopy();
        Player player = world.getPlayer(0);
        IntPoint2D stationLocation = buildStationWithTrack(world, player);
        world.addEngineShop(player, new EngineShop(0, stationLocation));
        int engineId = world.getEngines().iterator().next().getId();
        world.getEngineShop(player, 0).setProduction(List.of(new TrainTemplate(engineId, List.of(0))));
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME,
                world.getEngine(engineId).getPrice(), world.getClock().getCurrentTime()));

        StandardSimulation.buildTrains(world, move -> move.apply(world),
                (receiver, message) -> fail("Unexpected message: " + message));

        assertEquals(1, world.getTrains(player).size());
    }

    /**
     * Returns a move receiver that does what the server does: applies each applicable move. It
     * also records every move.
     *
     * @param world the world to apply the moves to
     * @param moves receives every move
     * @return the move receiver
     */
    private static MoveReceiver applyingTo(World world, List<Move> moves) {
        return move -> {
            moves.add(move);
            if (move.applicable(world).isSuccess()) {
                move.apply(world);
            }
        };
    }

    /**
     * Builds a straight piece of track with a station on it for the player.
     *
     * @param world the world to build in
     * @param player the player who builds
     * @return the location of the station
     */
    private static IntPoint2D buildStationWithTrack(World world, Player player) {
        IntPoint2D location = new IntPoint2D(10, 10);
        TileTransition[] track = {TileTransition.EAST, TileTransition.EAST, TileTransition.EAST,
                TileTransition.EAST, TileTransition.EAST};
        assertTrue(TestConstruction.buildTrack(world, player, location, track).isSuccess());
        assertTrue(TestConstruction.buildTerminal(world, player, location).isSuccess());
        return location;
    }
}
