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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The seats of a game: a seat is a player of the game, and its index is the player id. A seat has
 * an owner, a user who is identified by the hash of their token and keeps the seat until they leave
 * it or the host releases it. Being logged on is not part of a seat: a seat whose owner is not
 * logged on stays reserved. A seat whose player the computer controls has no owner and never gets
 * one. A table knows nothing about who is logged on.
 *
 * <p>This class is not thread-safe: the server's lock guards every call.
 */
final class SeatTable {

    /** One seat of a table. */
    static final class Seat {
        private String playerName;
        private String ownerHash;
        private String ownerName;
        private final boolean computer;
        private final Set<String> barred = new HashSet<>();

        private Seat(String playerName, String ownerHash, boolean computer) {
            this.playerName = playerName;
            this.ownerHash = ownerHash;
            this.computer = computer;
        }

        /**
         * Returns the name of the seat's player.
         *
         * @return the name
         */
        String playerName() {
            return playerName;
        }

        /**
         * Returns the hash of the token of the seat's owner.
         *
         * @return the hash, or null if the seat is open or the computer's
         */
        String ownerHash() {
            return ownerHash;
        }

        /**
         * Returns the name the owner had when they last held the seat in this server run.
         *
         * @return the name, or null if the seat is open or the owner has not been seen yet
         */
        String ownerName() {
            return ownerName;
        }

        /**
         * Returns whether the seat is free for a user.
         *
         * @return true if it has no owner and is not the computer's
         */
        boolean isOpen() {
            return ownerHash == null && !computer;
        }

        /**
         * Returns whether the computer controls the seat's player.
         *
         * @return true if no user can take the seat
         */
        boolean isComputer() {
            return computer;
        }
    }

    private final List<Seat> seats = new ArrayList<>();

    /** Creates a table without seats. */
    SeatTable() {
    }

    /**
     * Creates a table from the seats a saved game keeps.
     *
     * @param accounts the seats, ordered by player id
     */
    SeatTable(List<PlayerAccount> accounts) {
        for (PlayerAccount account : accounts) {
            seats.add(new Seat(account.username(), account.tokenHash(), account.computer()));
        }
    }

    /**
     * Copies a table, so that the copy can be changed without changing this one.
     *
     * @return the copy
     */
    SeatTable copy() {
        SeatTable copy = new SeatTable();
        for (Seat seat : seats) {
            Seat copied = new Seat(seat.playerName, seat.ownerHash, seat.computer);
            copied.ownerName = seat.ownerName;
            copied.barred.addAll(seat.barred);
            copy.seats.add(copied);
        }
        return copy;
    }

    /**
     * Adds a seat for a user at the end.
     *
     * @param playerName the name of the seat's player
     * @param ownerHash the hash of the owner's token, or null for an open seat
     * @param ownerName the owner's name, or null
     */
    void add(String playerName, String ownerHash, String ownerName) {
        Seat seat = new Seat(Objects.requireNonNull(playerName, "playerName"), ownerHash, false);
        seat.ownerName = ownerName;
        seats.add(seat);
    }

    /**
     * Adds a seat at the end whose player the computer controls.
     *
     * @param playerName the name of the seat's player
     */
    void addComputer(String playerName) {
        seats.add(new Seat(Objects.requireNonNull(playerName, "playerName"), null, true));
    }

    /**
     * Returns the number of seats.
     *
     * @return the number of seats
     */
    int size() {
        return seats.size();
    }

    /**
     * Returns a seat.
     *
     * @param index the seat, which is the player id
     * @return the seat
     */
    Seat get(int index) {
        return seats.get(index);
    }

    /**
     * Returns the seat whose player has a name, ignoring case.
     *
     * @param playerName the name
     * @return the seat, or -1 if there is none
     */
    int indexOfName(String playerName) {
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).playerName.equalsIgnoreCase(playerName)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the seat an owner holds.
     *
     * @param ownerHash the hash of the owner's token
     * @return the seat, or -1 if the owner holds none
     */
    int indexOfOwner(String ownerHash) {
        for (int i = 0; i < seats.size(); i++) {
            if (ownerHash.equals(seats.get(i).ownerHash)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Gives an open seat to an owner.
     *
     * @param index the seat
     * @param ownerHash the hash of the owner's token
     * @param ownerName the owner's name
     */
    void take(int index, String ownerHash, String ownerName) {
        Seat seat = seats.get(index);
        seat.ownerHash = ownerHash;
        seat.ownerName = ownerName;
    }

    /**
     * Makes a seat open.
     *
     * @param index the seat
     * @param bar whether the owner may not take the seat again
     * @return the hash of the token of the owner, or null if the seat was open
     */
    String free(int index, boolean bar) {
        Seat seat = seats.get(index);
        String owner = seat.ownerHash;
        if (bar && owner != null) {
            seat.barred.add(owner);
        }
        seat.ownerHash = null;
        seat.ownerName = null;
        return owner;
    }

    /**
     * Returns whether an owner was removed from a seat by a kick.
     *
     * @param index the seat
     * @param ownerHash the hash of the owner's token
     * @return true if the owner may not take the seat
     */
    boolean isBarred(int index, String ownerHash) {
        return seats.get(index).barred.contains(ownerHash);
    }

    /**
     * Renames the player of a seat.
     *
     * @param index the seat
     * @param playerName the new name
     */
    void rename(int index, String playerName) {
        seats.get(index).playerName = playerName;
    }

    /**
     * Sets the name an owner has now.
     *
     * @param ownerHash the hash of the owner's token
     * @param ownerName the owner's name
     */
    void setOwnerName(String ownerHash, String ownerName) {
        for (Seat seat : seats) {
            if (ownerHash.equals(seat.ownerHash)) {
                seat.ownerName = ownerName;
            }
        }
    }

    /**
     * Returns the names of the players.
     *
     * @return the names, ordered by player id
     */
    List<String> names() {
        return seats.stream().map(seat -> seat.playerName).toList();
    }

    /**
     * Returns the seats as a saved game keeps them.
     *
     * @return the seats, ordered by player id
     */
    List<PlayerAccount> accounts() {
        return seats.stream().map(seat -> new PlayerAccount(seat.playerName, seat.ownerHash, seat.computer))
                .toList();
    }
}
