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

import freerails.server.storage.PlayerAccount;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The server's lobby and the seats of the running game. Logging on enters the lobby: the user gets
 * a user id, in the order of the log-ons, but no player. A seat is a player of the running game;
 * its index is the player id. A logged-on user holds at most one seat; users without a seat get
 * nothing of the game.
 *
 * <p>The host is the user who logged on with the server's host token; only the host may start, load,
 * and save games, and the host always holds the first seat, the player that may change the game
 * speed. Usernames are told apart regardless of case, as player names in the game world are. It
 * knows nothing about connections, messages, or the game world. This class is not thread-safe:
 * the server's lock guards every call.
 */
final class Lobby {

    /**
     * The outcome of a log-on.
     *
     * @param userId the user id if the log-on succeeded, otherwise -1
     * @param refusal why the log-on was refused, or null if it succeeded
     */
    record LogOnResult(int userId, String refusal) {

        /**
         * Returns a successful log-on.
         *
         * @param userId the user id
         * @return the result
         */
        static LogOnResult accepted(int userId) {
            return new LogOnResult(userId, null);
        }

        /**
         * Returns a refused log-on.
         *
         * @param refusal why the log-on was refused
         * @return the result
         */
        static LogOnResult refused(String refusal) {
            return new LogOnResult(-1, Objects.requireNonNull(refusal, "refusal"));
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

    // The logged-on users by user id; ids grow with each log-on.
    private final SortedMap<Integer, PlayerAccount> users = new TreeMap<>();
    // The seat of each user who holds one, by seat.
    private final Map<Integer, Integer> holders = new HashMap<>();
    // The accounts of the running game's players; the index is the player id.
    private List<PlayerAccount> seats = List.of();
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

    /**
     * Logs an ordinary user on. See {@link #logOn(PlayerAccount, String)}.
     *
     * @param credentials the username and password the user logs on with
     * @return the outcome
     */
    LogOnResult logOn(PlayerAccount credentials) {
        return logOn(credentials, null);
    }

    /**
     * Logs a user on. A user who logs on with the name of a free seat takes it, if the password
     * matches; with the wrong password the log-on is refused, so nobody else can take a player's
     * seat. Other users stay without a seat.
     *
     * @param credentials the username and password the user logs on with
     * @param presentedToken the host token the user presents, or {@code null} for none; the right
     *                       token makes the user the host, a wrong one refuses the log-on, and so
     *                       does a second host
     * @return the outcome
     */
    LogOnResult logOn(PlayerAccount credentials, String presentedToken) {
        if (presentedToken != null) {
            if (hostToken == null || !MessageDigest.isEqual(hostToken,
                    presentedToken.getBytes(StandardCharsets.UTF_8))) {
                return LogOnResult.refused("Incorrect host token.");
            }
            if (hostUserId != null) {
                return LogOnResult.refused("A host is already logged on.");
            }
        }
        if (userNamed(credentials.username()).isPresent()) {
            return LogOnResult.refused("Already logged on.");
        }
        int seat = seatNamed(credentials.username());
        boolean takesSeat = seat >= 0 && !holders.containsKey(seat);
        if (takesSeat && !seats.get(seat).password().equals(credentials.password())) {
            return LogOnResult.refused("Incorrect password.");
        }
        int userId = nextUserId++;
        users.put(userId, credentials);
        if (presentedToken != null) {
            hostUserId = userId;
        }
        if (takesSeat) {
            holders.put(seat, userId);
        }
        return LogOnResult.accepted(userId);
    }

    /**
     * Logs a user off; the seat the user held becomes free.
     *
     * @param userId the user id
     * @return true if the user was logged on
     */
    boolean logOff(int userId) {
        if (hostUserId != null && hostUserId == userId) {
            hostUserId = null;
        }
        holders.values().remove(userId);
        return users.remove(userId) != null;
    }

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
     * Returns the account of a logged-on user.
     *
     * @param userId the user id
     * @return the account
     * @throws IllegalArgumentException if the user is not logged on
     */
    PlayerAccount user(int userId) {
        PlayerAccount user = users.get(userId);
        if (user == null) {
            throw new IllegalArgumentException("User " + userId + " is not logged on.");
        }
        return user;
    }

    /**
     * Returns the usernames of the logged-on users.
     *
     * @return the usernames, in the order the users logged on
     */
    List<String> userNames() {
        return users.values().stream().map(PlayerAccount::username).toList();
    }

    /**
     * Returns the ids of the logged-on users.
     *
     * @return the user ids, in the order the users logged on
     */
    List<Integer> userIds() {
        return List.copyOf(users.keySet());
    }

    /**
     * Returns the ids of the users who hold a seat.
     *
     * @return the user ids, ordered by seat
     */
    List<Integer> seatedUserIds() {
        return new TreeMap<>(holders).values().stream().toList();
    }

    /**
     * Returns the seat a user holds.
     *
     * @param userId the user id
     * @return the seat, which is the player id, or empty if the user holds none
     */
    OptionalInt seatOf(int userId) {
        for (Map.Entry<Integer, Integer> entry : holders.entrySet()) {
            if (entry.getValue() == userId) {
                return OptionalInt.of(entry.getKey());
            }
        }
        return OptionalInt.empty();
    }

    /**
     * Returns the user who holds a seat.
     *
     * @param seat the seat, which is the player id
     * @return the user id, or empty if the seat is free
     */
    OptionalInt holderOf(int seat) {
        Integer userId = holders.get(seat);
        return userId == null ? OptionalInt.empty() : OptionalInt.of(userId);
    }

    /**
     * Returns the accounts of the running game's players.
     *
     * @return the accounts, ordered by player id
     */
    List<PlayerAccount> seats() {
        return seats;
    }

    /**
     * Returns the usernames of the running game's players.
     *
     * @return the usernames, ordered by player id
     */
    List<String> seatNames() {
        return seats.stream().map(PlayerAccount::username).toList();
    }

    /**
     * Gives every logged-on user a seat of a new game: the host first, then the others in the
     * order they logged on.
     *
     * @return the usernames of the new game's players, ordered by player id
     */
    List<String> seatEveryone() {
        List<Integer> order = new ArrayList<>();
        host().ifPresent(order::add);
        for (int userId : users.keySet()) {
            if (!order.contains(userId)) {
                order.add(userId);
            }
        }
        List<PlayerAccount> newSeats = new ArrayList<>();
        holders.clear();
        for (int userId : order) {
            holders.put(newSeats.size(), userId);
            newSeats.add(users.get(userId));
        }
        seats = List.copyOf(newSeats);
        return seatNames();
    }

    /**
     * Takes the seats of a loaded game. The claimed seats go to the users who claimed them, if they
     * are still logged on; then each user without a seat takes the free seat of the same name, if
     * its password matches.
     *
     * @param accounts the accounts of the game's players, ordered by player id
     * @param claims the user id that claimed each seat
     */
    void seatLoaded(List<PlayerAccount> accounts, Map<Integer, Integer> claims) {
        seats = List.copyOf(accounts);
        holders.clear();
        claims.forEach((seat, userId) -> {
            if (users.containsKey(userId) && seat >= 0 && seat < seats.size()) {
                holders.put(seat, userId);
            }
        });
        for (Map.Entry<Integer, PlayerAccount> user : users.entrySet()) {
            int seat = seatNamed(user.getValue().username());
            if (seatOf(user.getKey()).isEmpty() && seat >= 0 && !holders.containsKey(seat)
                    && seats.get(seat).password().equals(user.getValue().password())) {
                holders.put(seat, user.getKey());
            }
        }
    }

    /**
     * Returns the id of the logged-on user with a username, ignoring case.
     *
     * @param username the username
     * @return the user id, or empty if no such user is logged on
     */
    private OptionalInt userNamed(String username) {
        for (Map.Entry<Integer, PlayerAccount> user : users.entrySet()) {
            if (user.getValue().username().equalsIgnoreCase(username)) {
                return OptionalInt.of(user.getKey());
            }
        }
        return OptionalInt.empty();
    }

    /**
     * Returns the seat whose player has a username, ignoring case.
     *
     * @param username the username
     * @return the seat, or -1 if the running game has no such player
     */
    private int seatNamed(String username) {
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).username().equalsIgnoreCase(username)) {
                return i;
            }
        }
        return -1;
    }
}
