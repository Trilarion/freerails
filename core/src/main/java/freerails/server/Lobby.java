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

package freerails.server;

import freerails.network.message.SetSeatsCommandToClient;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetSeatsCommandToClient.State;
import freerails.server.storage.PlayerAccount;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The server's lobby and the seats of its game. Logging on enters the lobby: the user gets a user
 * id and a token, but no player. Joining the game is a second step: before a game starts, a user
 * joins the list of players of the next new game; once a game runs, or the host prepared a saved
 * game, a user takes an open seat. A seat is a player of the game; its index is the player id.
 *
 * <p>A user is the one who presents the token the server gave them. The name only labels the user
 * and can change. A user keeps the seat they took until they leave it or the host releases it,
 * also while they are not logged on, and takes it again by logging on with their token.
 *
 * <p>The host is the user who logged on with the server's host token; only the host may start,
 * load, and save games, release seats, and see the server's statistics. The host holds no seat
 * unless they join. Names are told apart regardless of case, as player names in the game world
 * are. The computer controls some players; nobody can take or release their seats. The lobby knows
 * nothing about connections or the game world. This class is not thread-safe: the server's lock
 * guards every call.
 */
final class Lobby {

    /** The longest name a user may have. */
    static final int MAX_NAME_LENGTH = 32;

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * The outcome of a log-on.
     *
     * @param userId the user id if the log-on succeeded, otherwise -1
     * @param token the user's token if the log-on succeeded, otherwise null
     * @param refusal why the log-on was refused, or null if it succeeded
     */
    record LogOnResult(int userId, String token, String refusal) {

        /**
         * Returns a successful log-on.
         *
         * @param userId the user id
         * @param token the user's token
         * @return the result
         */
        static LogOnResult accepted(int userId, String token) {
            return new LogOnResult(userId, Objects.requireNonNull(token, "token"), null);
        }

        /**
         * Returns a refused log-on.
         *
         * @param refusal why the log-on was refused
         * @return the result
         */
        static LogOnResult refused(String refusal) {
            return new LogOnResult(-1, null, Objects.requireNonNull(refusal, "refusal"));
        }

        /**
         * Returns whether the log-on succeeded.
         *
         * @return true if the user is logged on
         */
        boolean success() {
            return refusal == null;
        }
    }

    /**
     * What happened to the user who lost a seat.
     *
     * @param user the id of the user who was logged on and lost the seat, or empty
     * @param running whether the seat is one of the running game, not of a prepared one
     */
    record Removal(OptionalInt user, boolean running) {
    }

    /**
     * A renamed user.
     *
     * @param name the new name
     * @param seat the seat whose player was renamed too, or empty if the user holds no seat of
     *             the running game
     */
    record Renamed(String name, OptionalInt seat) {
    }

    /**
     * The seats of the running game by who has them, and the users who are not in the game.
     *
     * @param held the seats held by a logged-on user
     * @param reserved the seats reserved for a user who is not logged on
     * @param open the seats nobody has
     * @param computer the seats of the computer
     * @param waiting the logged-on users who hold no seat and have not joined
     */
    record Counts(int held, int reserved, int open, int computer, int waiting) {
    }

    private record User(int id, String name, String hash) {
    }

    // The logged-on users by user id; ids grow with each new user.
    private final SortedMap<Integer, User> users = new TreeMap<>();
    // The users who want to play the next new game, in the order they joined.
    private final Set<Integer> roster = new LinkedHashSet<>();
    // The seats of the running game; empty before a game started.
    private SeatTable running = new SeatTable();
    private boolean gameRunning;
    // The seats of the saved game the host prepared, or null.
    private SeatTable prepared;
    private String preparedName;
    private int nextUserId;
    // The host token as UTF-8 bytes, or null if the server has no host.
    private byte[] hostToken;
    private Integer hostUserId;

    /**
     * Sets the host token: the user who logs on with it is the host.
     *
     * @param token the token, or {@code null} for a server without a host
     */
    void setHostToken(String token) {
        hostToken = token == null ? null : token.getBytes(StandardCharsets.UTF_8);
    }

    // ---- Log-on ----

    /**
     * Logs a user on. A user who presents a token the server knows is that user again, also if
     * the user is still logged on through a connection the server has not noticed to be dead; the
     * caller replaces that connection. Anybody else is a new user with the name they ask for. A
     * token the server does not know is kept as the user's token: it may own a seat of a saved game
     * the server has not read yet, such as after a restart.
     *
     * @param name the name the user asks for, used for a new user
     * @param token the token a server gave the user before, or {@code null} for a user without one
     * @param presentedHostToken the host token the user presents, or {@code null} for none; the
     *                           right token makes the user the host, a wrong one refuses the
     *                           log-on, and so does a second host
     * @return the outcome
     */
    LogOnResult logOn(String name, String token, String presentedHostToken) {
        if (presentedHostToken != null && (hostToken == null || !MessageDigest.isEqual(hostToken,
                presentedHostToken.getBytes(StandardCharsets.UTF_8)))) {
            return LogOnResult.refused("Incorrect host token.");
        }
        String hash = token == null ? null : hash(token);
        OptionalInt known = hash == null ? OptionalInt.empty() : userWithHash(hash);
        if (presentedHostToken != null && hostUserId != null
                && !(known.isPresent() && known.getAsInt() == hostUserId)) {
            return LogOnResult.refused("A host is already logged on.");
        }
        if (known.isPresent()) {
            if (presentedHostToken != null) {
                hostUserId = known.getAsInt();
            }
            return LogOnResult.accepted(known.getAsInt(), token);
        }
        String problem = nameProblem(name, hash, -1);
        if (problem != null) {
            return LogOnResult.refused(problem);
        }
        String issued = token != null ? token : newToken();
        String issuedHash = token != null ? hash : hash(issued);
        int userId = nextUserId++;
        String cleanName = name.strip();
        users.put(userId, new User(userId, cleanName, issuedHash));
        if (presentedHostToken != null) {
            hostUserId = userId;
        }
        running.setOwnerName(issuedHash, cleanName);
        if (prepared != null) {
            prepared.setOwnerName(issuedHash, cleanName);
        }
        return LogOnResult.accepted(userId, issued);
    }

    /**
     * Logs a user off. The seat the user holds stays reserved for them; a user who only joined
     * the list of players of the next new game drops off it.
     *
     * @param userId the user id
     * @return true if the user was logged on
     */
    boolean logOff(int userId) {
        if (hostUserId != null && hostUserId == userId) {
            hostUserId = null;
        }
        roster.remove(userId);
        return users.remove(userId) != null;
    }

    /**
     * Returns why a name cannot be used.
     *
     * @param name the name
     * @param ownHash the hash of the token of the user who asks, or null for a new user
     * @param ownUserId the user who asks, whose current name does not count, or -1
     * @return the reason, or null if the name can be used
     */
    private String nameProblem(String name, String ownHash, int ownUserId) {
        String stripped = name.strip();
        if (stripped.isEmpty()) {
            return "Please enter a name.";
        }
        if (stripped.length() > MAX_NAME_LENGTH) {
            return "The name is longer than " + MAX_NAME_LENGTH + " characters.";
        }
        if (stripped.codePoints().anyMatch(Character::isISOControl)) {
            return "The name contains control characters.";
        }
        for (User user : users.values()) {
            if (user.id() != ownUserId && user.name().equalsIgnoreCase(stripped)) {
                return "That name is already taken.";
            }
        }
        for (SeatTable table : tables()) {
            for (int i = 0; i < table.size(); i++) {
                SeatTable.Seat seat = table.get(i);
                if (seat.ownerHash() != null && !seat.ownerHash().equals(ownHash)
                        && userWithHash(seat.ownerHash()).isEmpty()
                        && stripped.equalsIgnoreCase(seat.ownerName())) {
                    return "That name belongs to a user who is not logged on.";
                }
            }
        }
        return null;
    }

    // ---- Users ----

    /**
     * Returns whether a user is the host.
     *
     * @param userId the user id
     * @return true if the user is logged on and logged on with the host token
     */
    boolean isHost(int userId) {
        return hostUserId != null && hostUserId == userId && users.containsKey(userId);
    }

    /**
     * Returns the logged-on host.
     *
     * @return the host's user id, or empty if the host is not logged on
     */
    OptionalInt host() {
        return hostUserId == null ? OptionalInt.empty() : OptionalInt.of(hostUserId);
    }

    /**
     * Returns the name of a logged-on user.
     *
     * @param userId the user id
     * @return the name
     * @throws IllegalArgumentException if the user is not logged on
     */
    String name(int userId) {
        return user(userId).name();
    }

    /**
     * Returns the usernames of the logged-on users.
     *
     * @return the usernames, in the order the users were created
     */
    List<String> userNames() {
        return users.values().stream().map(User::name).toList();
    }

    /**
     * Returns the ids of the logged-on users.
     *
     * @return the user ids, in the order the users were created
     */
    List<Integer> userIds() {
        return List.copyOf(users.keySet());
    }

    /**
     * Changes the name of a user, and the name of the player of the seat the user holds in the
     * running game.
     *
     * @param userId the user id
     * @param newName the new name
     * @return the name and the renamed seat
     * @throws IllegalArgumentException if the name cannot be used
     */
    Renamed rename(int userId, String newName) {
        User user = user(userId);
        String problem = nameProblem(newName, user.hash(), userId);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        String cleanName = newName.strip();
        int seat = gameRunning ? running.indexOfOwner(user.hash()) : -1;
        if (seat >= 0) {
            int other = running.indexOfName(cleanName);
            if (other >= 0 && other != seat) {
                throw new IllegalArgumentException("There is already a player named like " + cleanName + '.');
            }
        }
        users.put(userId, new User(userId, cleanName, user.hash()));
        for (SeatTable table : tables()) {
            table.setOwnerName(user.hash(), cleanName);
        }
        if (seat >= 0) {
            running.rename(seat, cleanName);
        }
        return new Renamed(cleanName, seat >= 0 ? OptionalInt.of(seat) : OptionalInt.empty());
    }

    // ---- Seats ----

    /**
     * Joins the game. Without a game, the user joins the list of players of the next new game;
     * otherwise the user takes an open seat, of the saved game the host prepared if there is one.
     *
     * @param userId the user id
     * @param playerName the name of the seat to take, or {@code null} for the first open seat
     * @throws IllegalArgumentException if the user cannot take the seat
     */
    void join(int userId, String playerName) {
        User user = user(userId);
        SeatTable table = activeTable();
        if (table == null) {
            if (playerName != null) {
                throw new IllegalArgumentException("There is no game with seats yet.");
            }
            roster.add(userId);
            return;
        }
        int seat = -1;
        if (playerName == null) {
            seat = firstFreeSeat(table, user);
            if (seat < 0) {
                throw new IllegalArgumentException("There is no open seat.");
            }
        } else {
            seat = table.indexOfName(playerName);
            if (seat < 0) {
                throw new IllegalArgumentException("The game has no player " + playerName + '.');
            }
        }
        int held = table.indexOfOwner(user.hash());
        if (held == seat) {
            return;
        }
        SeatTable.Seat target = table.get(seat);
        if (target.isComputer()) {
            throw new IllegalArgumentException("The computer controls " + target.playerName() + '.');
        }
        if (!target.isOpen()) {
            throw new IllegalArgumentException(target.playerName() + " is taken by "
                    + Objects.requireNonNullElse(holderName(target), "a user who is not connected")
                    + ". Only the host can free the seat.");
        }
        if (table.isBarred(seat, user.hash())) {
            throw new IllegalArgumentException("The host removed you from the seat of " + target.playerName() + '.');
        }
        if (held >= 0) {
            if (table == running) {
                throw new IllegalArgumentException("You hold the seat of " + table.get(held).playerName()
                        + ". Leave it first.");
            }
            table.free(held, false);
        }
        table.take(seat, user.hash(), user.name());
        if (table == prepared) {
            // The user wants to play, also if the host starts a new game after all.
            roster.add(userId);
        }
    }

    /**
     * Leaves the game: drops off the list of players of the next new game and gives up the seats
     * the user holds. They become open at once.
     *
     * @param userId the user id
     */
    void leave(int userId) {
        User user = user(userId);
        roster.remove(userId);
        for (SeatTable table : tables()) {
            int seat = table.indexOfOwner(user.hash());
            if (seat >= 0) {
                table.free(seat, false);
            }
        }
    }

    /**
     * Makes a seat open that is shown to the users: of the prepared saved game if there is one,
     * otherwise of the running game, or, before a game, takes a user off the list of players of
     * the next new game.
     *
     * @param playerName the name of the seat's player, or of the user on the list
     * @param kick whether the user who had the seat may not take it again
     * @return who lost the seat
     * @throws IllegalArgumentException if there is no such seat or it is the computer's
     */
    Removal release(String playerName, boolean kick) {
        SeatTable table = activeTable();
        if (table == null) {
            for (int id : List.copyOf(roster)) {
                if (users.get(id).name().equalsIgnoreCase(playerName)) {
                    roster.remove(id);
                    return new Removal(OptionalInt.of(id), false);
                }
            }
            throw new IllegalArgumentException("There is no player " + playerName + '.');
        }
        int seat = table.indexOfName(playerName);
        if (seat < 0) {
            throw new IllegalArgumentException("The game has no player " + playerName + '.');
        }
        if (table.get(seat).isComputer()) {
            throw new IllegalArgumentException("The computer controls " + table.get(seat).playerName() + '.');
        }
        String owner = table.free(seat, kick);
        OptionalInt user = owner == null ? OptionalInt.empty() : userWithHash(owner);
        return new Removal(user, table == running);
    }

    /**
     * Returns whether the seats shown to the users are those of the running game.
     *
     * @return false while the host has prepared a saved game, and before a game started
     */
    boolean showsRunningGame() {
        return prepared == null && gameRunning;
    }

    /**
     * Returns whether a game is in progress.
     *
     * @return true if the seats of a game exist
     */
    boolean isGameRunning() {
        return gameRunning;
    }

    /**
     * Returns the seat a user holds in the running game.
     *
     * @param userId the user id
     * @return the seat, which is the player id, or empty if the user holds none
     */
    OptionalInt seatOf(int userId) {
        User user = users.get(userId);
        if (user == null || !gameRunning) {
            return OptionalInt.empty();
        }
        int seat = running.indexOfOwner(user.hash());
        return seat < 0 ? OptionalInt.empty() : OptionalInt.of(seat);
    }

    /**
     * Returns the logged-on user who holds a seat of the running game.
     *
     * @param seat the seat, which is the player id
     * @return the user id, or empty if the seat is open, the computer's, or reserved for a user
     * who is not logged on
     */
    OptionalInt holderOf(int seat) {
        if (!gameRunning || seat < 0 || seat >= running.size() || running.get(seat).isOpen()) {
            return OptionalInt.empty();
        }
        return userWithHash(running.get(seat).ownerHash());
    }

    /**
     * Returns the ids of the logged-on users who hold a seat of the running game.
     *
     * @return the user ids, ordered by seat
     */
    List<Integer> seatedUserIds() {
        List<Integer> ids = new ArrayList<>();
        for (int seat = 0; gameRunning && seat < running.size(); seat++) {
            holderOf(seat).ifPresent(ids::add);
        }
        return ids;
    }

    /**
     * Returns the names of the running game's players.
     *
     * @return the names, ordered by player id
     */
    List<String> seatNames() {
        return running.names();
    }

    /**
     * Returns the seats of the running game as a saved game keeps them.
     *
     * @return the seats, ordered by player id
     */
    List<PlayerAccount> seatAccounts() {
        return running.accounts();
    }

    /**
     * Returns how the seats of the running game are held.
     *
     * @return the counts
     */
    Counts counts() {
        int held = 0;
        int reserved = 0;
        int open = 0;
        int computer = 0;
        int seated = 0;
        for (int seat = 0; gameRunning && seat < running.size(); seat++) {
            if (running.get(seat).isComputer()) {
                computer++;
            } else if (running.get(seat).isOpen()) {
                open++;
            } else if (holderOf(seat).isPresent()) {
                held++;
                seated++;
            } else {
                reserved++;
            }
        }
        int waiting = gameRunning ? users.size() - seated : users.size() - roster.size();
        return new Counts(held, reserved, open, computer, waiting);
    }

    // ---- Starting games ----

    /**
     * Returns the users who play a new game: those who hold a seat of the running game, by seat,
     * then those who joined the list of players, in the order they joined.
     *
     * @return the user ids
     */
    private List<Integer> participants() {
        Set<Integer> ids = new LinkedHashSet<>();
        for (int seat = 0; gameRunning && seat < running.size(); seat++) {
            holderOf(seat).ifPresent(ids::add);
        }
        ids.addAll(roster);
        return List.copyOf(ids);
    }

    /**
     * Returns the seats of a new game: one for each user who plays on or joined, in the order they
     * joined, then some open seats, then those of the computer. It changes nothing;
     * {@link #seatNewGame} starts the game with them.
     *
     * @param extraSeats the number of open seats
     * @param computerRailroads the number of seats of the computer
     * @return the seats, ordered by player id
     */
    SeatTable newGameSeats(int extraSeats, int computerRailroads) {
        SeatTable table = new SeatTable();
        for (int userId : participants()) {
            User user = users.get(userId);
            table.add(user.name(), user.hash(), user.name());
        }
        addSeats(table, extraSeats, computerRailroads);
        return table;
    }

    /**
     * Adds open seats and then seats of the computer, all with names nobody has.
     *
     * @param table the seats to add to
     * @param extraSeats the number of open seats
     * @param computerRailroads the number of seats of the computer
     */
    private void addSeats(SeatTable table, int extraSeats, int computerRailroads) {
        for (int i = 0; i < extraSeats; i++) {
            table.add(openSeatName(table.names()), null, null);
        }
        List<String> used = new ArrayList<>(table.names());
        used.addAll(userNames());
        Moguls.choose(computerRailroads, used, RANDOM).forEach(table::addComputer);
    }

    /**
     * Seats a new game. The prepared saved game, if any, is dropped.
     *
     * @param table the seats that {@link #newGameSeats} or {@link #positionSeats} returned
     */
    void seatNewGame(SeatTable table) {
        startGame(table);
    }

    /**
     * Returns the seats of a new game that starts from the position of a saved game. It changes
     * nothing; {@link #seatNewGame} starts the game with them. The players of the saved game keep
     * their ids and names, but not their owners: the seats are open, unless the game was prepared
     * and a user who is logged on holds one. The users who play on or joined take the open seats,
     * preferably that of their own name; for those who find none and for the extra seats, players
     * are added at the end. The computer keeps the players it controls.
     *
     * @param name the name of the saved game
     * @param accounts the seats of the saved game, ordered by player id
     * @param extraSeats the number of open seats to add
     * @param computerRailroads the number of seats of the computer to add
     * @return the seats, those of the saved game first
     */
    SeatTable positionSeats(String name, List<PlayerAccount> accounts, int extraSeats, int computerRailroads) {
        boolean usePrepared = isPrepared(name);
        SeatTable table = usePrepared ? prepared.copy() : new SeatTable(accounts);
        for (int seat = 0; seat < table.size(); seat++) {
            String owner = table.get(seat).ownerHash();
            if (owner != null && (!usePrepared || userWithHash(owner).isEmpty())) {
                table.free(seat, false);
            }
        }
        List<User> standing = new ArrayList<>();
        for (int userId : participants()) {
            User user = users.get(userId);
            if (table.indexOfOwner(user.hash()) < 0) {
                int seat = table.indexOfName(user.name());
                if (seat >= 0 && isFree(table, seat, user)) {
                    table.take(seat, user.hash(), user.name());
                } else {
                    standing.add(user);
                }
            }
        }
        for (User user : standing) {
            int seat = firstFreeSeat(table, user);
            if (seat >= 0) {
                table.take(seat, user.hash(), user.name());
            } else {
                String playerName = user.name();
                for (int number = 2; containsIgnoreCase(table.names(), playerName); number++) {
                    playerName = user.name() + ' ' + number;
                }
                table.add(playerName, user.hash(), user.name());
            }
        }
        addSeats(table, extraSeats, computerRailroads);
        return table;
    }

    /**
     * Returns a name for an open seat that no other seat has.
     *
     * @param names the names of the other seats
     * @return the name
     */
    private static String openSeatName(List<String> names) {
        int number = 1;
        while (containsIgnoreCase(names, "Open seat " + number)) {
            number++;
        }
        return "Open seat " + number;
    }

    private static boolean isFree(SeatTable table, int seat, User user) {
        return table.get(seat).isOpen() && !table.isBarred(seat, user.hash());
    }

    /**
     * Returns the first seat a user can take.
     *
     * @param table the seats
     * @param user the user
     * @return the index of the seat, or -1 if there is none
     */
    private static int firstFreeSeat(SeatTable table, User user) {
        for (int seat = 0; seat < table.size(); seat++) {
            if (isFree(table, seat, user)) {
                return seat;
            }
        }
        return -1;
    }

    /**
     * Offers the seats of a saved game, which the users take before the host loads it.
     *
     * @param name the name of the saved game
     * @param accounts the seats of the saved game, ordered by player id
     */
    void prepare(String name, List<PlayerAccount> accounts) {
        prepared = new SeatTable(accounts);
        preparedName = name;
        nameOwners(prepared);
    }

    /**
     * Returns whether the host prepared a saved game.
     *
     * @param name the name of the saved game
     * @return true if that game is prepared
     */
    boolean isPrepared(String name) {
        return prepared != null && preparedName.equals(name);
    }

    /**
     * Returns whether the host prepared a saved game.
     *
     * @return true if a game is prepared
     */
    boolean hasPrepared() {
        return prepared != null;
    }

    /** Forgets the prepared saved game. */
    void dropPrepared() {
        prepared = null;
        preparedName = null;
    }

    /**
     * Takes the seats of a loaded game. If the saved game was prepared, the seats the users took
     * stay theirs; otherwise the owners the saved game kept hold their seats when they are logged
     * on, or when they log on, and the other seats are open.
     *
     * @param accounts the seats of the saved game, ordered by player id
     * @param usePrepared whether the prepared saved game is the one that is loaded
     */
    void seatLoaded(List<PlayerAccount> accounts, boolean usePrepared) {
        startGame(usePrepared && prepared != null ? prepared : new SeatTable(accounts));
    }

    /**
     * Makes a table the running game's.
     *
     * @param table the seats
     */
    private void startGame(SeatTable table) {
        running = table;
        gameRunning = true;
        roster.clear();
        dropPrepared();
        nameOwners(running);
    }

    /**
     * Tells a table the names of the owners who are logged on.
     *
     * @param table the table
     */
    private void nameOwners(SeatTable table) {
        for (User user : users.values()) {
            table.setOwnerName(user.hash(), user.name());
        }
    }

    // ---- Views ----

    /**
     * Returns the seats the users can see: those of the prepared saved game, otherwise of the
     * running game, otherwise the list of users who will play the next new game.
     *
     * @return the command that tells a client the seats
     */
    SetSeatsCommandToClient seats() {
        if (prepared != null) {
            return new SetSeatsCommandToClient(Phase.PREPARED, preparedName, seatsOf(prepared));
        }
        if (gameRunning) {
            return new SetSeatsCommandToClient(Phase.RUNNING, null, seatsOf(running));
        }
        List<Seat> joined = new ArrayList<>();
        for (int userId : roster) {
            String name = users.get(userId).name();
            joined.add(new Seat(name, name, State.HELD));
        }
        return new SetSeatsCommandToClient(Phase.ROSTER, null, joined);
    }

    /**
     * Returns the seats of a table as they are shown to the users.
     *
     * @param table the table
     * @return the seats, ordered by player id
     */
    private List<Seat> seatsOf(SeatTable table) {
        List<Seat> seats = new ArrayList<>();
        for (int i = 0; i < table.size(); i++) {
            SeatTable.Seat seat = table.get(i);
            if (seat.isComputer()) {
                seats.add(new Seat(seat.playerName(), null, State.COMPUTER));
            } else if (seat.isOpen()) {
                seats.add(new Seat(seat.playerName(), null, State.OPEN));
            } else if (userWithHash(seat.ownerHash()).isPresent()) {
                seats.add(new Seat(seat.playerName(), holderName(seat), State.HELD));
            } else {
                seats.add(new Seat(seat.playerName(), seat.ownerName(), State.RESERVED));
            }
        }
        return seats;
    }

    /**
     * Returns the name of the logged-on user who holds a seat.
     *
     * @param seat the seat
     * @return the name, or null if the seat is open or its owner is not logged on
     */
    private String holderName(SeatTable.Seat seat) {
        if (seat.isOpen()) {
            return null;
        }
        OptionalInt user = userWithHash(seat.ownerHash());
        return user.isPresent() ? users.get(user.getAsInt()).name() : seat.ownerName();
    }

    // ---- Helpers ----

    private User user(int userId) {
        User user = users.get(userId);
        if (user == null) {
            throw new IllegalArgumentException("User " + userId + " is not logged on.");
        }
        return user;
    }

    private OptionalInt userWithHash(String hash) {
        for (User user : users.values()) {
            if (user.hash().equals(hash)) {
                return OptionalInt.of(user.id());
            }
        }
        return OptionalInt.empty();
    }

    private SeatTable activeTable() {
        return prepared != null ? prepared : gameRunning ? running : null;
    }

    private List<SeatTable> tables() {
        return prepared == null ? List.of(running) : List.of(running, prepared);
    }

    private static boolean containsIgnoreCase(List<String> names, String candidate) {
        return names.stream().anyMatch(name -> name.equalsIgnoreCase(candidate));
    }

    /**
     * Returns the hash a server keeps of a token.
     *
     * @param token the token
     * @return the hash
     */
    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is part of every Java platform.", e);
        }
    }

    private static String newToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
