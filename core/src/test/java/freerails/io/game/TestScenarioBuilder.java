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

import freerails.model.city.City;
import freerails.model.economy.EconomyConstants;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.Transaction;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.scenario.PlayerSetup;
import freerails.model.scenario.ScenarioData;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Speed;
import freerails.model.station.Station;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackCategory;
import freerails.model.train.Engine;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveGenerator;
import freerails.move.MoveReceiver;
import freerails.move.MoveStatus;
import freerails.move.TestConstruction;
import freerails.move.automation.BuildTrainMoves;
import freerails.move.automation.MonthEndMoves;
import freerails.move.automation.TrainDispatch;
import freerails.move.automation.YearEndMoves;
import freerails.move.game.AdvanceClockMove;
import freerails.move.generator.BuildEngineShopMoveGenerator;
import freerails.move.generator.BuildIndustryMoveGenerator;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.move.generator.IssueBondMoveGenerator;
import freerails.move.generator.TradeSharesMoveGenerator;
import freerails.move.generator.UpgradeTrackMoveGenerator;
import freerails.server.storage.GameData;
import freerails.server.storage.PlayerAccount;
import freerails.util.geometry.IntArray2D;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

/**
 * Builds the game of the {@link TestScenario}: a medium map with all kinds of terrain, industries,
 * track, and stations, and four railroads with many trains, two of them the computer's. The game
 * has run for more than a year, so that trains are on their way, cargo is waiting, and the reports
 * have figures. The same definitions always give the same game.
 */
final class TestScenarioBuilder {

    static final int WIDTH = 160;
    static final int HEIGHT = 120;
    /** How long the game has run, in ticks: a year and a half. */
    private static final int TICKS = ScenarioData.DEFAULT_TICKS_PER_YEAR * 3 / 2;
    private static final int RIVER_X = 70;
    /** The first column of the mountain range and the one after its last. */
    private static final int RANGE_START = 38;
    private static final int RANGE_END = 42;
    /** What stands at the stations, in turn: the cargo sources and the places that want the cargo. */
    private static final List<List<String>> SITES = List.of(
            List.of("City", "City", "City", "City", "City"),
            List.of("Cattle_Ranch", "Cattle_Ranch", "Village"),
            List.of("City", "City", "City", "Stock-Yard"),
            List.of("Oil_Well", "Oil_Well", "Village"),
            List.of("City", "City", "City", "Refinery", "Factory"),
            List.of("Grain_Elevator", "Grain_Elevator", "Village"),
            List.of("City", "City", "City", "Food_Proc._Plant"),
            List.of("Lumber_Mill", "Lumber_Mill", "Village"),
            List.of("City", "City", "City", "Factory"),
            List.of("Sugar_Plant.", "Sugar_Plant.", "Village"));
    /** The offsets of these tiles from the station: beside a track in any direction, the nearest first. */
    private static final int[][] SITE_OFFSETS = {{1, 1}, {-1, -1}, {1, -1}, {-1, 1}, {2, 2}};
    private static final String[] CITY_NAMES = {"Testville", "Mocktown", "Sampleton", "Probe City", "Fort Fixture",
            "Checkpoint", "Dry Run", "Stubbs", "Trial Bay", "New Debug", "Assertion", "Port Sample", "Benchmark",
            "Demo Springs", "Placeholder", "Traceback", "Coverage", "Edge Case", "Regression", "Sandbox"};

    private final Random random = new Random(1840);
    private final ScenarioData definitions;
    private final IntArray2D map = new IntArray2D(WIDTH, HEIGHT);
    private final TreeSet<City> cities = new TreeSet<>();
    private World world;

    private TestScenarioBuilder(ScenarioData definitions) {
        this.definitions = definitions;
    }

    /**
     * Builds the game.
     *
     * @param definitions a scenario with the engines, cargo types, terrain types, and so on to use
     * @return the game
     */
    static GameData build(ScenarioData definitions) {
        return new TestScenarioBuilder(definitions).build();
    }

    private GameData build() {
        // A ring of double track with a link between its long sides, each side with stations.
        List<IntPoint2D> ringStations = points(24, 20, 50, 20, 64, 20, 78, 20, 90, 20, 110, 20, 128, 40, 110, 60, 86, 60,
                64, 60, 50, 60, 24, 60, 12, 40, 100, 40);
        List<IntPoint2D> southStations = points(24, 72, 50, 72, 64, 72, 78, 72, 94, 72, 110, 72, 124, 88, 104, 104,
                80, 104, 60, 104, 26, 104, 12, 88);
        List<IntPoint2D> northStations = points(14, 8, 32, 8, 50, 8, 66, 8, 84, 8, 104, 8, 122, 8);
        List<IntPoint2D> middleStations = points(17, 66, 32, 66, 43, 66, 57, 66, 102, 66, 118, 66);

        paintTerrain();
        int site = 0;
        for (List<IntPoint2D> stations : List.of(ringStations, southStations, northStations, middleStations)) {
            for (IntPoint2D station : stations) {
                paintSite(station, SITES.get(site++ % SITES.size()));
            }
        }
        // A harbor at the bay beside the eastern station of the ring, and a landing on the river.
        set(130, 40, "Harbour");
        set(RIVER_X, 59, "Landing");
        createWorld();

        Player first = addPlayer("Test Player 1", "Test & Main Line");
        Player second = addPlayer("Test Player 2", "Southern Test");
        Player third = addPlayer("Jay Gould", "Northern Test");
        Player fourth = addPlayer("Eudora Switchwell", "Middle Test");

        track(first, points(18, 20, 122, 20, 128, 26, 128, 54, 122, 60, 18, 60, 12, 54, 12, 26, 18, 20));
        track(first, points(96, 20, 100, 24, 100, 56, 104, 60));
        track(second, points(18, 72, 118, 72, 124, 78, 124, 98, 118, 104, 18, 104, 12, 98, 12, 78, 18, 72));
        track(third, points(10, 8, 126, 8));
        track(fourth, points(16, 66, 122, 66));
        doubleTrack(first);
        // Bridges of the other two types, besides the wooden one of the default choice.
        generate(new UpgradeTrackMoveGenerator(new IntPoint2D(RIVER_X, 60), typeId("steel girder bridge"), first));
        generate(new UpgradeTrackMoveGenerator(new IntPoint2D(RIVER_X, 72), typeId("stone masonry bridge"), second));

        stations(first, ringStations);
        stations(second, southStations);
        stations(third, northStations);
        stations(fourth, middleStations);
        require(generate(new BuildIndustryMoveGenerator(new IntPoint2D(52, 21), terrainId("Food_Proc._Plant"), first)));
        require(generate(new IssueBondMoveGenerator(first)));

        trains(first, 40);
        trains(second, 26);
        trains(third, 10);
        trains(fourth, 10);

        require(generate(new TradeSharesMoveGenerator(second.getId(), EconomyConstants.STOCK_BUNDLE_SIZE, first)));
        require(generate(new TradeSharesMoveGenerator(third.getId(), EconomyConstants.STOCK_BUNDLE_SIZE, first)));
        require(generate(new TradeSharesMoveGenerator(first.getId(), EconomyConstants.STOCK_BUNDLE_SIZE, second)));

        run();
        return GameData.ofGame(world, List.of(new PlayerAccount(first.getName()), new PlayerAccount(second.getName()),
                new PlayerAccount(third.getName(), null, true), new PlayerAccount(fourth.getName(), null, true)));
    }

    // ---- Terrain ----

    private void paintTerrain() {
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                set(x, y, "Clear");
            }
        }
        String[] patches = {"Jungle", "Desert", "Farm", "Farm", "Foothills"};
        for (int i = 0; i < 150; i++) {
            paintPatch(random.nextInt(130), random.nextInt(112), patches[i % patches.length]);
        }
        for (int y = 0; y < HEIGHT; y++) {
            set(RANGE_START, y, "Foothills");
            set(RANGE_START + 1, y, "Mountain");
            set(RANGE_START + 2, y, random.nextInt(3) == 0 ? "Hills" : "Mountain");
            set(RANGE_END - 1, y, "Hills");
            set(RIVER_X, y, "River");
            // The coast, with a bay at the harbor.
            int coast = y >= 36 && y <= 44 ? 130 : 133 + (int) Math.round(3 * Math.sin(y / 6.0)) + y / 20;
            for (int x = coast; x < WIDTH; x++) {
                set(x, y, "Ocean");
            }
        }
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 112 + (int) Math.round(2 * Math.sin(x / 7.0)); y < HEIGHT; y++) {
                set(x, y, "Ocean");
            }
        }
    }

    private void paintPatch(int centerX, int centerY, String terrain) {
        for (int i = 0; i < 14; i++) {
            int x = centerX + (int) Math.round(random.nextGaussian() * 2);
            int y = centerY + (int) Math.round(random.nextGaussian() * 2);
            if (x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT) {
                set(x, y, terrain);
            }
        }
    }

    /**
     * Places what a station serves, with the name of a city if there is one.
     *
     * @param station the tile of the station
     * @param terrains the terrain of the tiles around it
     */
    private void paintSite(IntPoint2D station, List<String> terrains) {
        // Stations cannot be built on hills.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                set(station.x() + dx, station.y() + dy, "Clear");
            }
        }
        for (int i = 0; i < terrains.size(); i++) {
            set(station.x() + SITE_OFFSETS[i][0], station.y() + SITE_OFFSETS[i][1], terrains.get(i));
        }
        if (terrains.getFirst().equals("City")) {
            int id = cities.size();
            cities.add(new City(id, CITY_NAMES[id], new IntPoint2D(station.x() + 1, station.y() + 1)));
        }
    }

    private void set(int x, int y, String terrain) {
        map.set(x, y, terrainId(terrain));
    }

    private int terrainId(String name) {
        return definitions.terrainTypes().stream().filter(type -> type.getName().equals(name))
                .mapToInt(Terrain::getId).findFirst().orElseThrow(() -> new IllegalArgumentException(name));
    }

    private void createWorld() {
        world = new ScenarioData(definitions.engines(), cities, definitions.cargos(), definitions.terrainTypes(),
                definitions.trackTypes(), definitions.sentiments(), definitions.rules(), map,
                ScenarioData.defaultClock(), definitions.currentSentimentId(), true, definitions.railroadNames())
                .toWorldBuilder().build();
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                int type = map.get(x, y);
                world.setTile(new IntPoint2D(x, y),
                        new TerrainTile(type).withVariant(world.getTerrain(type).chooseVariant(random)));
            }
        }
    }

    // ---- Railroads ----

    private Player addPlayer(String name, String railroadName) {
        Player player = new Player(world.getPlayers().size(), name);
        PlayerSetup.addPlayer(world, player);
        world.setRailroadName(player, railroadName);
        // Enough money to build everything, and to go on building in a test.
        world.addTransaction(player, new Transaction(TransactionCategory.MISC_INCOME, new Money(12_000_000),
                world.getClock().getCurrentTime()));
        return player;
    }

    /**
     * Builds track along straight lines between points.
     *
     * @param player the owner
     * @param corners the points
     */
    private void track(Player player, List<IntPoint2D> corners) {
        List<TileTransition> steps = new ArrayList<>();
        for (int i = 1; i < corners.size(); i++) {
            int dx = corners.get(i).x() - corners.get(i - 1).x();
            int dy = corners.get(i).y() - corners.get(i - 1).y();
            for (int step = 0; step < Math.max(Math.abs(dx), Math.abs(dy)); step++) {
                steps.add(TileTransition.getInstance(new IntPoint2D(Integer.signum(dx), Integer.signum(dy))));
            }
        }
        require(TestConstruction.buildTrack(world, player, corners.getFirst(), steps.toArray(new TileTransition[0])));
    }

    /** Doubles all of a player's track where that is possible; bridges and tunnels stay single. */
    private void doubleTrack(Player player) {
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                IntPoint2D tile = new IntPoint2D(x, y);
                if (world.getTile(tile).hasTrack()
                        && world.getTile(tile).trackPiece().playerId() == player.getId()
                        && world.getTile(tile).trackPiece().trackType().getCategory() == TrackCategory.TRACK) {
                    generate(new UpgradeTrackMoveGenerator(tile, typeId("double track"), player));
                }
            }
        }
    }

    /**
     * Builds stations of all types in turn, and an engine shop at every third one.
     *
     * @param player the owner
     * @param locations the tiles of the stations
     */
    private void stations(Player player, List<IntPoint2D> locations) {
        String[] types = {"terminal", "station", "depot"};
        for (int i = 0; i < locations.size(); i++) {
            require(generate(new BuildStationMoveGenerator(locations.get(i), typeId(types[i % types.length]), player)));
            if (i % 3 == 0) {
                require(generate(new BuildEngineShopMoveGenerator(locations.get(i), player)));
            }
        }
    }

    /**
     * Builds trains with schedules of all kinds: wagons chosen automatically, kept, or specified
     * with or without waiting for a full load, a stop that is made only once, and priority services.
     *
     * @param player the owner
     * @param count the number of trains
     */
    private void trains(Player player, int count) {
        List<Station> stations = List.copyOf(world.getStations(player));
        List<Integer> engines = world.getEngines().stream().map(Engine::getId).toList();
        int cargos = world.getCargos().size();
        for (int i = 0; i < count; i++) {
            Station start = stations.get(i % stations.size());
            int here = start.getId();
            int next = stations.get((i + 1 + i / stations.size()) % stations.size()).getId();
            int far = stations.get((i + stations.size() / 2) % stations.size()).getId();
            List<Integer> freight = List.of(i % cargos, (i + 1) % cargos, i % cargos, 0);
            ScheduleState schedule = switch (i % 5) {
                case 0 -> new ScheduleState().addOrder(TrainOrder.autoConsist(next)).addOrder(TrainOrder.autoConsist(here));
                case 1 -> new ScheduleState().addOrder(TrainOrder.keepConsist(far)).addOrder(TrainOrder.keepConsist(next))
                        .addOrder(TrainOrder.keepConsist(here));
                case 2 -> new ScheduleState().addOrder(TrainOrder.specifiedConsist(far, List.of(1, 1, 0), false))
                        .addOrder(TrainOrder.specifiedConsist(here, List.of(0, 1, 1, 1, 0, 1), false));
                case 3 -> new ScheduleState().addOrder(TrainOrder.specifiedConsist(next, freight, false))
                        .addOrder(TrainOrder.keepConsist(far)).addOrder(TrainOrder.autoConsist(here));
                default -> new ScheduleState().addOrder(TrainOrder.autoConsist(far))
                        .addOrder(TrainOrder.specifiedConsist(here, List.of(1, 0), i % 10 == 9));
            };
            if (i % 7 == 3) {
                schedule = schedule.addUrgentOrder(TrainOrder.keepConsist(far).asOneShot());
            }
            schedule = schedule.withPriority(i % 6 == 0);
            List<Integer> wagons = i % 5 == 0 ? List.of(0, 1) : i % 5 == 3 ? freight : List.of(1, 1, 0);
            require(apply(new BuildTrainMoves(engines.get(i % engines.size()), wagons, start.getLocation(), player,
                    schedule).createMove(world)));
        }
    }

    /** Lets the game run like the simulation of the server does, but as fast as possible. */
    private void run() {
        MoveReceiver receiver = this::apply;
        for (int tick = 0; tick < TICKS; tick++) {
            receiver.process(new AdvanceClockMove(Player.AUTHORITATIVE));
            TrainDispatch.advanceTrains(world, receiver);
            Clock clock = world.getClock();
            if (clock.isLastTickOfYear()) {
                YearEndMoves.submitAll(world, receiver, random);
            }
            if (clock.isLastTickOfMonth()) {
                MonthEndMoves.submitAll(world, receiver);
            }
        }
        world.setSpeed(Speed.PAUSE);
    }

    // ---- Helpers ----

    private int typeId(String trackType) {
        return TestConstruction.trackTypeId(world, trackType);
    }

    private MoveStatus generate(MoveGenerator generator) {
        return apply(generator.generate(world));
    }

    private MoveStatus apply(Move move) {
        MoveStatus status = move.applicable(world);
        if (status.isSuccess()) {
            move.apply(world);
        }
        return status;
    }

    private static void require(MoveStatus status) {
        if (!status.isSuccess()) {
            throw new IllegalStateException("The test scenario cannot be built: " + status.getMessage());
        }
    }

    private static List<IntPoint2D> points(int... coordinates) {
        List<IntPoint2D> points = new ArrayList<>();
        for (int i = 0; i < coordinates.length; i += 2) {
            points.add(new IntPoint2D(coordinates[i], coordinates[i + 1]));
        }
        return points;
    }
}
