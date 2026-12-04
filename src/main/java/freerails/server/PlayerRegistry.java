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

import java.util.*;

/**
 * The players registered on a server and who of them is logged on. It decides log-ons, but knows
 * nothing about connections, messages, or the game world.
 *
 * <p>A player's id is their index in the list of accounts, which is also their player id in the
 * game world. Usernames are told apart regardless of case, as player names in the game world are.
 * This class is not thread-safe: the server's lock guards every call.
 */
final class PlayerRegistry {

    /**
     * The outcome of a log-on.
     *
     * @param id the player id if the log-on succeeded, otherwise -1
     * @param refusal why the log-on was refused, or null if it succeeded
     */
    record LogOnResult(int id, String refusal) {

        /**
         * Returns a successful log-on.
         *
         * @param id the player id
         * @return the result
         */
        static LogOnResult accepted(int id) {
            return new LogOnResult(id, null);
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
         * @return true if the player is logged on
         */
        boolean success() {
            return refusal == null;
        }
    }

    // Registered players; the index is the player id.
    private List<PlayerAccount> accounts = new ArrayList<>();
    // Ids of the players who are currently logged on.
    private final SortedSet<Integer> loggedOn = new TreeSet<>();

    /**
     * Checks a player's username and password and, on success, marks the player as logged on. A
     * player who is not registered yet gets an account with the next id, if new players are allowed.
     *
     * @param credentials the username and password the player logs on with
     * @param newPlayersAllowed whether a player who is not registered yet may join
     * @return the outcome
     */
    LogOnResult logOn(PlayerAccount credentials, boolean newPlayersAllowed) {
        int id = findPlayerId(credentials.username());

        if (id < 0) {
            if (!newPlayersAllowed) {
                return LogOnResult.refused("New logins not allowed.");
            }
            accounts.add(credentials);
            id = accounts.size() - 1;
        } else {
            if (!accounts.get(id).password().equals(credentials.password())) {
                return LogOnResult.refused("Incorrect password.");
            }
            if (loggedOn.contains(id)) {
                return LogOnResult.refused("Already logged on.");
            }
        }
        loggedOn.add(id);
        return LogOnResult.accepted(id);
    }

    /**
     * Logs off the player with the specified id.
     *
     * @param id the player id
     * @return true if the player was logged on
     */
    boolean logOff(int id) {
        return loggedOn.remove(id);
    }

    /**
     * Returns whether the player with the specified id is logged on.
     *
     * @param id the player id
     * @return true if the player is logged on
     */
    boolean isLoggedOn(int id) {
        return loggedOn.contains(id);
    }

    /**
     * Returns the accounts of all registered players.
     *
     * @return the accounts, ordered by player id
     */
    List<PlayerAccount> accounts() {
        return List.copyOf(accounts);
    }

    /**
     * Returns the usernames of all registered players, whether or not they are logged on.
     *
     * @return the usernames, ordered by player id
     */
    List<String> names() {
        return accounts.stream().map(PlayerAccount::username).toList();
    }

    /**
     * Returns the usernames of the players who are logged on.
     *
     * @return the usernames, ordered by player id
     */
    List<String> loggedOnNames() {
        return loggedOn.stream().map(id -> accounts.get(id).username()).toList();
    }

    /**
     * Replaces the registered players, for example with those of a loaded game. A logged-on player
     * stays logged on, under their new id, only if the new accounts contain the same account,
     * password included; everyone else is logged off.
     *
     * @param newAccounts the new accounts, ordered by player id
     * @return the old id mapped to the new id of each player who stays logged on
     */
    Map<Integer, Integer> replaceAccounts(List<PlayerAccount> newAccounts) {
        List<PlayerAccount> replacement = new ArrayList<>(newAccounts);
        Map<Integer, Integer> newIds = new HashMap<>();
        for (int oldId : loggedOn) {
            int newId = replacement.indexOf(accounts.get(oldId));
            if (newId >= 0) {
                newIds.put(oldId, newId);
            }
        }
        accounts = replacement;
        loggedOn.clear();
        loggedOn.addAll(newIds.values());
        return newIds;
    }

    /**
     * Returns the id of the registered player with the specified username, ignoring case.
     *
     * @param username the username
     * @return the player id, or -1 if no such player is registered
     */
    private int findPlayerId(String username) {
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).username().equalsIgnoreCase(username)) return i;
        }
        return -1;
    }
}
