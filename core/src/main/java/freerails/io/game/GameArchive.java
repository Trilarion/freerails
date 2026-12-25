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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import freerails.io.game.StateFiles.Header;
import freerails.io.game.StateFiles.PlayerEntry;
import freerails.io.game.StateFiles.PlayerState;
import freerails.io.game.StateFiles.Tiles;
import freerails.io.scenario.ScenarioFiles;
import freerails.model.player.Player;
import freerails.model.scenario.ScenarioData;
import freerails.model.world.World;
import freerails.server.storage.GameData;
import freerails.server.storage.PlayerAccount;
import freerails.util.json.JsonFiles;

import java.io.FileNotFoundException;
import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Reads and writes a game file: a zip file with the JSON files of a scenario
 * ({@link ScenarioFiles}), a header, and, for a saved game, the files of the game state
 * ({@link StateFiles}).
 */
final class GameArchive {

    /**
     * Version of the format. Bump it whenever {@code GameFormatTest} reports that the structure of
     * the files changed, then regenerate the test's golden file.
     */
    static final int FORMAT_VERSION = 3;
    static final String HEADER_FILE = "game.json";
    /** The file that makes a game file a saved game. */
    static final String TILES_FILE = "tiles.json";
    static final String PLAYERS_FILE = "players.json";
    /** The most bytes the files read from one game file may have unpacked. */
    private static final long MAX_UNPACKED_BYTES = 4L * 1024 * 1024 * 1024;

    private static final Gson PRETTY_GSON = new GsonBuilder().disableJdkUnsafe().setPrettyPrinting().create();
    private static final Gson COMPACT_GSON = new GsonBuilder().disableJdkUnsafe().create();
    private static final Type PLAYERS_TYPE = new TypeToken<List<PlayerEntry>>() {}.getType();

    /** Prevents instantiation of this utility class. */
    private GameArchive() {}

    /**
     * Returns the name of the file with the possessions of a player.
     *
     * @param playerId the player id
     * @return the file name
     */
    static String playerFile(int playerId) {
        return "player_" + playerId + ".json";
    }

    // ---- Writing ----

    /**
     * Writes a game.
     *
     * @param out the stream of the game file; it is not closed
     * @param game the game
     * @param build description of this build, for information
     * @throws IOException if the stream cannot be written
     */
    static void write(OutputStream out, GameData game, String build) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out);
        World world = game.world();
        write(zip, PRETTY_GSON, HEADER_FILE,
                new Header(FORMAT_VERSION, build, world == null ? null : world.getSpeed()));
        ScenarioFiles.save(name -> createEntry(zip, name), game.scenario());
        if (world != null) {
            write(zip, COMPACT_GSON, TILES_FILE, WorldState.tilesOf(world));
            List<PlayerEntry> players = new ArrayList<>();
            for (Player player : world.getPlayers()) {
                PlayerAccount account = game.accounts().get(players.size());
                players.add(new PlayerEntry(player.getId(), player.getName(), account.tokenHash(),
                        account.computer(), world.getRailroadName(player)));
            }
            write(zip, PRETTY_GSON, PLAYERS_FILE, players);
            for (Player player : world.getPlayers()) {
                write(zip, PRETTY_GSON, playerFile(player.getId()), WorldState.stateOf(world, player));
            }
        }
        zip.finish();
    }

    private static void write(ZipOutputStream zip, Gson gson, String name, Object value) throws IOException {
        try (OutputStream out = createEntry(zip, name)) {
            JsonFiles.write(gson, out, value);
        }
    }

    /**
     * Begins a file of a zip file.
     *
     * @param zip the zip file
     * @param name the file name
     * @return a stream that ends the file, but not the zip file, when it is closed
     * @throws IOException if the zip file cannot be written
     */
    private static OutputStream createEntry(ZipOutputStream zip, String name) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        return new FilterOutputStream(zip) {
            @Override
            public void write(byte[] bytes, int offset, int length) throws IOException {
                out.write(bytes, offset, length);
            }

            @Override
            public void close() throws IOException {
                zip.closeEntry();
            }
        };
    }

    // ---- Reading ----

    /**
     * Returns whether a game file holds a saved game and not only a scenario. It only looks for the
     * file of the map tiles.
     *
     * @param file the game file
     * @return true for a saved game
     * @throws IOException if the file is not a readable zip file
     */
    static boolean hasState(Path file) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            return zip.getEntry(TILES_FILE) != null;
        }
    }

    /**
     * Reads a game.
     *
     * @param file the game file
     * @param build description of this build, for the message about a file of another format
     * @return the game
     * @throws IOException if the file is not a readable game file of the current format
     */
    static GameData read(Path file, String build) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            Unpacker unpacker = new Unpacker(zip);
            Header header = unpacker.read(HEADER_FILE, Header.class);
            if (header.formatVersion() != FORMAT_VERSION) {
                throw new IOException("It has format " + header.formatVersion() + " (written by build "
                        + header.build() + "), but this build (" + build + ") only supports format "
                        + FORMAT_VERSION);
            }
            ScenarioData scenario = ScenarioFiles.load(unpacker::open);
            return zip.getEntry(TILES_FILE) == null ? GameData.ofScenario(scenario)
                    : readState(unpacker, header, scenario);
        } catch (RuntimeException e) {
            // The values are checked where they are used, by the model and by Gson.
            throw new IOException("It has invalid content: " + e.getMessage(), e);
        }
    }

    private static GameData readState(Unpacker unpacker, Header header, ScenarioData scenario) throws IOException {
        World world = scenario.toWorldBuilder().build();
        world.setSpeed(header.speed());
        WorldState.setTiles(world, scenario.terrainMap(), unpacker.read(TILES_FILE, Tiles.class));
        List<PlayerEntry> players = unpacker.read(PLAYERS_FILE, PLAYERS_TYPE);
        List<PlayerAccount> accounts = new ArrayList<>();
        for (PlayerEntry entry : players) {
            Player player = new Player(entry.id(), entry.name());
            world.addPlayer(player);
            world.setRailroadName(player, entry.railroadName());
            PlayerState state = unpacker.read(playerFile(entry.id()), PlayerState.class);
            WorldState.restore(world, player, state);
            accounts.add(new PlayerAccount(entry.name(), entry.tokenHash(), entry.computer()));
        }
        return new GameData(scenario, world, accounts);
    }

    /** Opens the files of a zip file and refuses to unpack more than a game can need. */
    private static final class Unpacker {

        private final ZipFile zip;
        private long remaining = MAX_UNPACKED_BYTES;

        private Unpacker(ZipFile zip) {
            this.zip = zip;
        }

        /**
         * Opens a file.
         *
         * @param name the file name
         * @return the stream, or null if there is no such file
         * @throws IOException if the file cannot be opened
         */
        private InputStream open(String name) throws IOException {
            ZipEntry entry = zip.getEntry(name);
            return entry == null ? null : new FilterInputStream(zip.getInputStream(entry)) {
                @Override
                public int read() throws IOException {
                    int value = in.read();
                    if (value >= 0) {
                        count(1);
                    }
                    return value;
                }

                @Override
                public int read(byte[] bytes, int offset, int length) throws IOException {
                    int read = in.read(bytes, offset, length);
                    count(Math.max(0, read));
                    return read;
                }
            };
        }

        private void count(int bytes) throws IOException {
            remaining -= bytes;
            if (remaining < 0) {
                throw new IOException("It is too large.");
            }
        }

        /**
         * Reads a required file.
         *
         * @param name the file name
         * @param type the type of the content
         * @param <E> the type of the content
         * @return the content
         * @throws IOException if the file is missing or cannot be read
         */
        private <E> E read(String name, Type type) throws IOException {
            try (InputStream in = open(name)) {
                if (in == null) {
                    throw new FileNotFoundException("It has no file " + name + '.');
                }
                E value = JsonFiles.load(COMPACT_GSON, in, type);
                if (value == null) {
                    throw new IOException("Its file " + name + " is empty.");
                }
                return value;
            }
        }
    }
}
