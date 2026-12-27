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

package freerails.client.viewmodel.game;

import freerails.client.i18n.Messages;
import freerails.network.message.SetSeatsCommandToClient.Seat;

/**
 * The texts of seats and users in the launcher's lobby and in the server console.
 */
public final class SeatLabels {

    /** Prevents construction of this utility class. */
    private SeatLabels() {
    }

    /**
     * Describes a seat.
     *
     * @param seat the seat
     * @return its player, and whether it is open or who else has it
     */
    public static String of(Seat seat) {
        String player = seat.playerName();
        return switch (seat.state()) {
            case OPEN -> Messages.text("seat.open", player);
            case COMPUTER -> Messages.text("seat.computer", player);
            case HELD -> seat.holder() == null || seat.holder().equalsIgnoreCase(player)
                    ? player : Messages.text("seat.held", player, seat.holder());
            case RESERVED -> seat.holder() == null ? Messages.text("seat.reserved.unknown", player)
                    : Messages.text("seat.reserved", player, seat.holder());
        };
    }

    /**
     * Describes a seat and marks that of the host.
     *
     * @param seat the seat
     * @param hostName the name of the host, or {@code null}
     * @return the text
     */
    public static String of(Seat seat, String hostName) {
        return withHostMark(of(seat), seat.holder(), hostName);
    }

    /**
     * Returns the name of a user, with a mark if the user is the host.
     *
     * @param user the user's name
     * @param hostName the name of the host, or {@code null}
     * @return the text
     */
    public static String user(String user, String hostName) {
        return withHostMark(user, user, hostName);
    }

    /**
     * Marks the host in a text about a user.
     *
     * @param text the text
     * @param user the user's name, or {@code null}
     * @param hostName the name of the host, or {@code null}
     * @return the text, with a mark if the user is the host
     */
    private static String withHostMark(String text, String user, String hostName) {
        return user != null && user.equalsIgnoreCase(hostName) ? Messages.text("seat.host", text) : text;
    }
}
