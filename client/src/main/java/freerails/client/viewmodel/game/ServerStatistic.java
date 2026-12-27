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
        String game = stats.gameRunning() ? Messages.text("statistic.game.running", stats.gameTicks())
                : Messages.text("statistic.game.none");
        String seats = stats.gameRunning()
                ? Messages.text("statistic.seats.value", stats.players(), stats.heldSeats(),
                        stats.reservedSeats(), stats.openSeats(), stats.computerSeats())
                : UNKNOWN;
        long usedMemory = stats.usedMemoryBytes() / MEGABYTE;
        long maxMemory = stats.maxMemoryBytes() / MEGABYTE;
        String memory = insideApplication ? Messages.text("statistic.memory.with_client", usedMemory, maxMemory)
                : Messages.text("statistic.memory.value", usedMemory, maxMemory);
        Load load = stats.load();
        String messages = Messages.text("statistic.messages.value", String.format("%.1f", load.waitingMessages()),
                load.maxWaitingMessages());
        String reaction = load.answeredMoves() == 0 ? UNKNOWN
                : Messages.text("diagnostics.time", String.format("%.0f", load.reactionMillis()),
                        String.format("%.0f", load.maxReactionMillis()));
        String update = Messages.text("diagnostics.time", String.format("%.1f", load.updateMillis()),
                String.format("%.0f", load.maxUpdateMillis()));
        String behind = stats.gameRunning() ? Messages.text("statistic.behind.value", load.maxBehindMillis()) : UNKNOWN;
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
        return List.of(new ServerStatistic(Messages.text("statistic.uptime"), uptime),
                new ServerStatistic(Messages.text("statistic.users"), users),
                new ServerStatistic(Messages.text("statistic.waiting_users"), waiting),
                new ServerStatistic(Messages.text("statistic.connections"), connections),
                new ServerStatistic(Messages.text("statistic.messages"), messages),
                new ServerStatistic(Messages.text("statistic.reaction"), reaction),
                new ServerStatistic(Messages.text("statistic.game"), game),
                new ServerStatistic(Messages.text("statistic.seats"), seats),
                new ServerStatistic(Messages.text("statistic.memory"), memory),
                new ServerStatistic(Messages.text("statistic.update"), update),
                new ServerStatistic(Messages.text("statistic.behind"), behind));
    }
}
