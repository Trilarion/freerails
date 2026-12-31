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

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.scenario.ScenarioData;
import freerails.model.simulation.Speed;
import freerails.model.simulation.Time;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.model.train.Train;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.server.GameServer;
import freerails.server.GameServerInspector;
import freerails.server.simulation.StandardSimulation;
import freerails.server.storage.GameData;
import freerails.server.storage.GameEntry;
import freerails.server.storage.PlayerAccount;
import freerails.util.TestUtils;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests the bundled {@link TestScenario}, and writes its game file when run with
 * {@code ./gradlew :core:test --tests freerails.io.game.TestScenarioTest
 * -Dfreerails.updateTestScenario=true}. That is needed when the format of game files or the
 * definitions of the scenarios change. In a build without the scenario there is nothing to test.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class TestScenarioTest {

    private static final String UPDATE_PROPERTY = "freerails.updateTestScenario";
    private static final Path FILE = Path.of("src", "main", "resources").resolve(TestScenario.RESOURCE.substring(1));
    private static final String HINT = "Regenerate " + FILE + " with -D" + UPDATE_PROPERTY + "=true.";

    private FileGameStore store;

    /**
     * Creates a store without a folder, which has only the bundled scenarios. Skips the tests if the
     * scenario was removed from this build.
     */
    @BeforeEach
    protected void setUp() {
        assumeTrue(TestScenario.isIncluded() || Boolean.getBoolean(UPDATE_PROPERTY));
        store = new FileGameStore(Path.of("does-not-exist"), "test build");
    }

    /** Writes the game file if that is asked for, before the other tests read it. */
    @Test
    @Order(1)
    public void testWriteFile() throws Exception {
        if (Boolean.getBoolean(UPDATE_PROPERTY)) {
            GameData game = TestScenarioBuilder.build(new ClasspathScenarioSource().load("South America"));
            try (OutputStream out = Files.newOutputStream(FILE)) {
                GameArchive.write(out, game, "test scenario");
            }
        }
    }

    /** Tests that the scenario is offered for new games under a name that says what it is for. */
    @Test
    public void testIsOfferedAsAScenario() {
        assertTrue(TestScenario.NAME.contains("only for testing"));
        assertTrue(store.list().contains(new GameEntry(TestScenario.NAME, false)));
        TestUtils.assertThrows(IOException.class, () -> store.save(TestScenario.NAME, store.load(TestScenario.NAME)));
    }

    /** Tests that the file has the current definitions of the scenarios. */
    @Test
    public void testHasTheCurrentDefinitions() throws Exception {
        ScenarioData expected = new ClasspathScenarioSource().load("South America");
        ScenarioData actual = store.load(TestScenario.NAME).scenario();

        assertEquals(expected.engines(), actual.engines(), HINT);
        assertEquals(expected.cargos(), actual.cargos(), HINT);
        assertEquals(expected.terrainTypes(), actual.terrainTypes(), HINT);
        assertEquals(expected.trackTypes(), actual.trackTypes(), HINT);
        assertEquals(expected.rules(), actual.rules(), HINT);
    }

    /** Tests that the scenario shows as many features of the game as possible. */
    @Test
    public void testCoversTheFeatures() throws Exception {
        GameData game = store.load(TestScenario.NAME);
        World world = game.world();
        Set<Integer> terrains = new TreeSet<>();
        Set<Integer> trackTypes = new TreeSet<>();
        for (int x = 0; x < world.getMapSize().x(); x++) {
            for (int y = 0; y < world.getMapSize().y(); y++) {
                TerrainTile tile = world.getTile(new IntPoint2D(x, y));
                terrains.add(tile.terrainTypeId());
                if (tile.hasTrack()) {
                    trackTypes.add(tile.trackPiece().trackType().getId());
                }
            }
        }
        // The terrain type Terminal is not used by any scenario.
        assertEquals(world.getTerrains().stream().filter(type -> !type.getName().equals("Terminal"))
                .map(Terrain::getId).collect(Collectors.toCollection(TreeSet::new)), terrains);
        assertEquals(world.getTrackTypes().stream().map(TrackType::getId)
                .collect(Collectors.toCollection(TreeSet::new)), trackTypes);

        assertEquals(2, game.accounts().stream().filter(PlayerAccount::computer).count());
        Set<TransactionCategory> transactions = EnumSet.noneOf(TransactionCategory.class);
        int trains = 0;
        int stations = 0;
        for (Player player : world.getPlayers()) {
            trains += world.getTrains(player).size();
            stations += world.getStations(player).size();
            assertFalse(world.getEngineShops(player).isEmpty());
            assertTrue(world.getStations(player).stream().anyMatch(
                    station -> station.getCargoBatchBundle().size() > 0));
            world.getTransactions(player).forEach(transaction -> transactions.add(transaction.getCategory()));
        }
        assertEquals(86, trains);
        assertEquals(39, stations);
        assertEquals(EnumSet.allOf(TransactionCategory.class), transactions);
    }

    /** Tests that a new game starts from the position, and that most trains then move. */
    @Test
    public void testNewGameRuns() {
        GameServer server = new GameServer(store, new StandardSimulation(), "token");
        server.newGame(TestScenario.NAME);
        World world = (World) GameServerInspector.world(server);
        Time start = world.getClock().getCurrentTime();
        assertEquals(Speed.PAUSE, world.getSpeed());

        long moving = world.getPlayers().stream().flatMap(player -> world.getTrains(player).stream())
                .filter((Train train) -> train.isMoving(start)).count();
        assertTrue(moving >= 50, "Only " + moving + " trains move.");
    }
}
