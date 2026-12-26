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

import freerails.network.message.SetServerStatsCommandToClient.Load;
import freerails.network.message.SetServerStatsCommandToClient.Stats;

import java.util.List;

/**
 * One of the server's statistics as the server console shows it.
 *
 * @param label what the statistic is about
 * @param value the value with its unit
 */
public record ServerStatistic(String label, String value) {

    private static final long MEGABYTE = 1024 * 1024;
    private static final String UNKNOWN = "—";

    /**
     * Returns the statistics before the server sent any.
     *
     * @return as many statistics as {@link #of} returns, with dashes as values
     */
    static List<ServerStatistic> unknown() {
        return list(UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN,
                UNKNOWN);
    }

    /**
     * Describes the statistics of a server.
     *
     * @param stats the statistics
     * @param insideApplication whether the server runs inside this application, so that the memory
     *                          includes the client's
     * @return the statistics in the order they are shown
     */
    static List<ServerStatistic> of(Stats stats, boolean insideApplication) {
        long seconds = stats.uptimeMillis() / 1000;
        String uptime = String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        String game = stats.gameRunning() ? "in progress, " + stats.gameTicks() + " ticks" : "none";
        String seats = stats.gameRunning()
                ? String.format("%d (%d held, %d reserved, %d open, %d computer)", stats.players(), stats.heldSeats(),
                        stats.reservedSeats(), stats.openSeats(), stats.computerSeats())
                : UNKNOWN;
        String memory = String.format("%d of %d MB", stats.usedMemoryBytes() / MEGABYTE,
                stats.maxMemoryBytes() / MEGABYTE) + (insideApplication ? " (including this client)" : "");
        Load load = stats.load();
        String messages = String.format("%.1f (max %d)", load.waitingMessages(), load.maxWaitingMessages());
        String reaction = load.answeredMoves() == 0 ? UNKNOWN
                : String.format("%.0f ms (max %.0f)", load.reactionMillis(), load.maxReactionMillis());
        String update = String.format("%.1f ms (max %.0f)", load.updateMillis(), load.maxUpdateMillis());
        String behind = stats.gameRunning() ? "at most " + load.maxBehindMillis() + " ms" : UNKNOWN;
        return list(uptime, String.valueOf(stats.users()), String.valueOf(stats.waitingUsers()),
                String.valueOf(stats.openConnections()), messages, reaction, game, seats, memory, update, behind);
    }

    /**
     * Adds the labels to the values.
     *
     * @param uptime how long the server has been running
     * @param users the number of logged-on users
     * @param waiting the number of logged-on users who are not in the game
     * @param connections the number of open connections
     * @param messages the messages from clients that wait at an update
     * @param reaction the time until a move of a client is answered
     * @param game the state of the game
     * @param seats the seats of the game
     * @param memory the Java memory of the server's process
     * @param update the duration of an update
     * @param behind how far the game is behind its schedule
     * @return the statistics in the order they are shown
     */
    private static List<ServerStatistic> list(String uptime, String users, String waiting, String connections,
                                              String messages, String reaction, String game, String seats,
                                              String memory, String update, String behind) {
        return List.of(new ServerStatistic("Uptime", uptime),
                new ServerStatistic("Users logged on", users),
                new ServerStatistic("Users not in the game", waiting),
                new ServerStatistic("Connections", connections),
                new ServerStatistic("Waiting messages", messages),
                new ServerStatistic("Reaction to moves", reaction),
                new ServerStatistic("Game", game),
                new ServerStatistic("Seats", seats),
                new ServerStatistic("Java memory", memory),
                new ServerStatistic("Server update", update),
                new ServerStatistic("Behind schedule", behind));
    }
}
