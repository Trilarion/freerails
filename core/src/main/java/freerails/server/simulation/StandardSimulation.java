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

import freerails.model.player.Player;
import freerails.model.simulation.Clock;
import freerails.model.station.Station;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveReceiver;
import freerails.move.automation.MonthEndMoves;
import freerails.move.automation.TrainDispatch;
import freerails.move.automation.TrainProduction;
import freerails.move.automation.TrainProduction.UnbuiltTrains;
import freerails.move.automation.YearEndMoves;
import freerails.move.game.AdvanceClockMove;

import java.util.Random;

/**
 * The simulation of the actual game. It runs the game's ticks in real time, at the game speed of
 * the world, and on each tick decides which of the server's moves are due; the moves themselves
 * are created in {@link freerails.move.automation}.
 *
 * <p>Saved games store only the world and the player accounts, so
 * this simulation holds no persistent state of its own. It is not thread-safe: the server calls
 * it while holding its lock.
 */
public class StandardSimulation implements GameSimulation {

    private final Random random = new Random();
    private long nextTickDue;
    private long behindMillis;

    /**
     * Creates a simulation whose first tick is due now.
     */
    public StandardSimulation() {
        restart();
    }

    /**
     * Runs all ticks that are due: builds ordered trains and, unless the game is paused, advances
     * the clock, moves the trains, and handles the ends of months and years.
     *
     * @param world the world of the running game
     * @param moveReceiver checks and applies the moves the simulation makes
     * @param messageReceiver receives messages for single players
     */
    @Override
    public void update(UnmodifiableWorld world, MoveReceiver moveReceiver, PlayerMessageReceiver messageReceiver) {
        long frameStartTime = System.currentTimeMillis();
        behindMillis = world.getSpeed().getTicksPerSecond() > 0 ? Math.max(0, frameStartTime - nextTickDue) : 0;

        while (nextTickDue <= frameStartTime) {
            // Trains are built whether or not the game is paused.
            buildTrains(world, moveReceiver, messageReceiver);

            int ticksPerSecond = world.getSpeed().getTicksPerSecond();
            if (ticksPerSecond <= 0) {
                // Paused: no ticks to catch up on.
                nextTickDue = frameStartTime + 1;
                break;
            }

            // The clock goes first, since the other updates may need the current time.
            moveReceiver.process(new AdvanceClockMove(Player.AUTHORITATIVE));
            TrainDispatch.advanceTrains(world, moveReceiver);

            Clock clock = world.getClock();
            if (clock.isLastTickOfYear()) {
                YearEndMoves.submitAll(world, moveReceiver, random);
            }
            if (clock.isLastTickOfMonth()) {
                MonthEndMoves.submitAll(world, moveReceiver);
            }

            // The "ideal world" time of the next tick.
            nextTickDue += 1000 / ticksPerSecond;
        }
    }

    /**
     * Makes the next tick due now.
     */
    @Override
    public void restart() {
        nextTickDue = System.currentTimeMillis();
    }

    /** {@inheritDoc} */
    @Override
    public long behindMillis() {
        return behindMillis;
    }

    /**
     * Builds the trains ordered at each engine shop and tells each player, once per engine shop,
     * about the ordered trains that were not built.
     *
     * @param world the world, which the move receiver updates with each move it applies
     * @param moveReceiver applies the generated moves
     * @param messageReceiver receives the messages about trains that were not built
     */
    static void buildTrains(UnmodifiableWorld world, MoveReceiver moveReceiver,
                            PlayerMessageReceiver messageReceiver) {
        for (UnbuiltTrains unbuilt : TrainProduction.buildOrderedTrains(world, moveReceiver)) {
            messageReceiver.send(unbuilt.player(), notBuiltMessage(world, unbuilt));
        }
    }

    /**
     * Returns the message about ordered trains that were not built at an engine shop.
     *
     * @param world the world
     * @param unbuilt the trains that were not built
     * @return the message
     */
    private static String notBuiltMessage(UnmodifiableWorld world, UnbuiltTrains unbuilt) {
        String shop = world.getStations(unbuilt.player()).stream()
                .filter(station -> station.getLocation().equals(unbuilt.engineShop().getLocation()))
                .map(Station::getStationName)
                .findFirst()
                .orElse("the engine shop");
        String reason = unbuilt.reason();
        String why = reason == null || reason.isBlank() ? "" : ": " + reason;
        if (unbuilt.ordered() == 1) {
            return "The train ordered at " + shop + " was not built" + why;
        }
        return unbuilt.notBuilt() + " of " + unbuilt.ordered() + " trains ordered at " + shop
                + " were not built" + why;
    }
}
