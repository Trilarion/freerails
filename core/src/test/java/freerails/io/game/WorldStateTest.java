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

package freerails.io.game;

import com.google.gson.GsonBuilder;
import com.google.gson.Gson;
import freerails.model.MapFixtureFactory2;
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.BondItemTransaction;
import freerails.model.economy.transaction.CargoDeliveryTransaction;
import freerails.model.economy.transaction.ItemTransaction;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.simulation.Speed;
import freerails.model.simulation.Time;
import freerails.model.station.EngineShop;
import freerails.model.station.Station;
import freerails.model.train.Train;
import freerails.model.train.TrainTemplate;
import freerails.model.train.motion.CompositeMotion;
import freerails.model.train.motion.ConstantAccelerationMotion;
import freerails.model.train.motion.Motion;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveReceiver;
import freerails.move.TestConstruction;
import freerails.move.automation.BuildTrainMoves;
import freerails.move.automation.MonthEndMoves;
import freerails.move.automation.TrainDispatch;
import freerails.move.automation.YearEndMoves;
import freerails.move.game.AdvanceClockMove;
import freerails.server.storage.GameData;
import freerails.server.storage.PlayerAccount;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests that a game file restores the world exactly. */
public class WorldStateTest {

    private World world;
    private Player player;

    /** Creates a world with everything a game can have, and lets its train run for a while. */
    @BeforeEach
    protected void setUp() {
        world = MapFixtureFactory2.getCopy();
        player = world.getPlayer(0);
        IntPoint2D stationA = new IntPoint2D(10, 10);
        TileTransition[] track = new TileTransition[9];
        Arrays.fill(track, TileTransition.EAST);
        assertTrue(TestConstruction.buildTrack(world, player, stationA, track).isSuccess());
        assertTrue(TestConstruction.buildTerminal(world, player, stationA).isSuccess());
        assertTrue(TestConstruction.buildTerminal(world, player, new IntPoint2D(19, 10)).isSuccess());
        ScheduleState schedule = new ScheduleState()
                .addOrder(TrainOrder.specifiedConsist(1, List.of(0, 1), false))
                .addOrder(TrainOrder.autoConsist(0));
        int engine = world.getEngines().iterator().next().getId();
        Move build = new BuildTrainMoves(engine, Arrays.asList(0, 0), stationA, player, schedule).createMove(world);
        assertTrue(build.applicable(world).isSuccess());
        build.apply(world);
        run(world, 200);
        world.setRailroadName(player, "Erie Railroad");

        Time now = world.getClock().getCurrentTime();
        CargoBatch batch = new CargoBatch(0, new IntPoint2D(3, 4), now, 1);
        CargoBatchBundle cargo = new CargoBatchBundle();
        cargo.addCargo(batch, 7);
        Station station = world.getStations(player).iterator().next();
        station.setCargoBatchBundle(cargo);
        Train train = world.getTrains(player).iterator().next();
        train.setCargoBatchBundle(cargo);
        train.setSchedule(new ScheduleState(train.getSchedule()).addUrgentOrder(TrainOrder.keepConsist(1))
                .withPriority(true));
        EngineShop shop = new EngineShop(3, stationA);
        shop.setProduction(List.of(new TrainTemplate(engine, List.of(0, 0, 1))));
        world.addEngineShop(player, shop);
        world.addTransaction(player, BondItemTransaction.issueBond(5.5, now));
        world.addTransaction(player, ItemTransaction.buyOrSellStock(1, 10_000,
                EconomyConstants.INITIAL_STOCK_PRICE, now));
        world.addTransaction(player, new CargoDeliveryTransaction(new Money(123), now, 7, 1, 0, batch));
        IntPoint2D tile = new IntPoint2D(2, 1);
        world.setTile(tile, world.getTile(tile).withVariant(1));
        world.setSpeed(Speed.FAST);
    }

    /** Tests that everything in the world is restored. */
    @Test
    public void testRestoresTheWorld() throws Exception {
        assertFalse(world.getTrains(player).iterator().next().getLastMotion()
                .getStartTime() <= 0, "The train has moved.");

        World restored = writeAndRead(world);

        assertEquals(world, restored);
        assertEquals(describe(world),
                describe(restored), "Also what the equality of the world leaves out is the same.");
        assertEquals(world.getCurrentBalance(player), restored.getCurrentBalance(player));
        assertEquals(Speed.FAST, restored.getSpeed());
    }

    /** Tests that a train of a saved game from before priority services has no priority. */
    @Test
    public void testMissingPriority() {
        StateFiles.TrainEntry entry = new GsonBuilder().disableJdkUnsafe().create()
                .fromJson("{\"id\": 7, \"currentOrder\": -1}", StateFiles.TrainEntry.class);
        assertEquals(7, entry.id());
        assertFalse(entry.priority());
    }

    /** Tests that a restored game goes on exactly as the original does, over the end of a year. */
    @Test
    public void testRestoredGameContinuesIdentically() throws Exception {
        World restored = writeAndRead(world);
        int ticks = world.getClock().getTicksPerYear() + 100;

        run(world, ticks);
        run(restored, ticks);

        assertEquals(describe(world), describe(restored));
        assertEquals(world, restored);
    }

    /** Tests that a motion with acceleration, which is made of several motions, is restored. */
    @Test
    public void testRestoresACompositeMotion() throws Exception {
        Train train = world.getTrains(player).iterator().next();
        TrainMotion last = train.getLastMotion();
        double distance = last.getPath().getTotalDistance();
        Motion speeds = new CompositeMotion(
                ConstantAccelerationMotion.fromSpeedAccelerationTime(0, 0.1, 7.3),
                ConstantAccelerationMotion.fromSpeedAccelerationDistance(0.73, 0, distance));
        train.addActivity(TrainMotion.restore(last.getPath(), last.getInitialPosition(), last.getTrainLength(), speeds,
                12.345, last.getTrainState(), last.getStartTime()));

        assertEquals(describe(world), describe(writeAndRead(world)));
    }

    /**
     * Advances a world as the simulation does, with random choices that are the same at each call.
     *
     * @param world the world
     * @param ticks the number of ticks
     */
    private static void run(World world, int ticks) {
        Random random = new Random(1);
        MoveReceiver receiver = move -> {
            if (move.applicable(world).isSuccess()) {
                move.apply(world);
            }
        };
        for (int i = 0; i < ticks; i++) {
            receiver.process(new AdvanceClockMove(Player.AUTHORITATIVE));
            TrainDispatch.advanceTrains(world, receiver);
            if (world.getClock().isLastTickOfYear()) {
                YearEndMoves.submitAll(world, receiver, random);
            }
            if (world.getClock().isLastTickOfMonth()) {
                MonthEndMoves.submitAll(world, receiver);
            }
        }
    }

    private static World writeAndRead(World world) throws IOException {
        List<PlayerAccount> accounts = world.getPlayers().stream()
                .map(player -> player.getId() == 1 ? new PlayerAccount(player.getName(), null, true)
                        : new PlayerAccount(player.getName(), "hash of " + player.getId())).toList();
        Path file = Files.createTempFile("freerails-game", ".zip");
        try {
            try (OutputStream out = Files.newOutputStream(file)) {
                GameArchive.write(out, GameData.ofGame(world, accounts), "test");
            }
            GameData loaded = GameArchive.read(file, "test");
            assertEquals(accounts, loaded.accounts());
            return loaded.world();
        } finally {
            Files.delete(file);
        }
    }

    /**
     * Describes the state of a world in full, including the times of the train motions.
     *
     * @param world the world
     * @return the description
     */
    private static String describe(World world) {
        Gson gson = new Gson();
        StringBuilder text = new StringBuilder(gson.toJson(WorldState.tilesOf(world)));
        for (Player player : world.getPlayers()) {
            text.append(world.getRailroadName(player));
            text.append(gson.toJson(WorldState.stateOf(world, player)));
        }
        return text.toString();
    }
}
