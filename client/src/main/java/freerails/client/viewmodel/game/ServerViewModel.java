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

import freerails.client.concurrent.UiExecutor;
import freerails.client.i18n.Messages;
import freerails.client.service.game.ServerCommands;
import freerails.client.session.SessionListener;
import freerails.client.viewmodel.UiResults;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetSeatsCommandToClient.State;
import freerails.network.message.SetServerStatsCommandToClient.Stats;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The server as the local user sees it, in the launcher's lobby and in the game's server console:
 * who is logged on, who is the host, the seats, and the server's statistics. Joining a game is a
 * step of its own after logging on: the user joins the game or takes a seat, leaves it again, and
 * changes their name, all without logging on again. The host also starts games, releases and
 * kicks, and reads the statistics. It follows the session as a {@link SessionListener}. Confined to
 * the user interface thread.
 */
public final class ServerViewModel implements SessionListener {

    private final ServerCommands commands;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObservableList<String> users = FXCollections.observableArrayList();
    private final ObservableList<String> usersWithoutSeat = FXCollections.observableArrayList();
    private final ObservableList<Seat> seats = FXCollections.observableArrayList();
    private final ReadOnlyStringWrapper hostName = new ReadOnlyStringWrapper(this, "hostName");
    private final ReadOnlyStringWrapper preparedGame = new ReadOnlyStringWrapper(this, "preparedGame");
    private final ReadOnlyStringWrapper ownName = new ReadOnlyStringWrapper(this, "ownName", "");
    private final ReadOnlyObjectWrapper<Phase> phase = new ReadOnlyObjectWrapper<>(this, "phase", Phase.ROSTER);
    private final ReadOnlyBooleanWrapper joined = new ReadOnlyBooleanWrapper(this, "joined");
    private final ReadOnlyIntegerWrapper seatUpdates = new ReadOnlyIntegerWrapper(this, "seatUpdates");
    private final ReadOnlyObjectWrapper<List<ServerStatistic>> statistics =
            new ReadOnlyObjectWrapper<>(this, "statistics", ServerStatistic.unknown());
    private final ReadOnlyBooleanProperty host;
    private boolean insideApplication;

    /**
     * Creates the view model.
     *
     * @param commands sends the commands to the server
     * @param host whether the local user is the host
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public ServerViewModel(ServerCommands commands, ReadOnlyBooleanProperty host, UiExecutor ui,
                           Consumer<String> errors) {
        this.commands = Objects.requireNonNull(commands, "commands");
        this.host = Objects.requireNonNull(host, "host");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Returns the logged-on users.
     *
     * @return the user names, in the order the users were created
     */
    public ObservableList<String> users() {
        return users;
    }

    /**
     * Returns the logged-on users who are not in the game: neither on the list of players of the
     * next new game nor holding a seat.
     *
     * @return the user names, in the order the users were created
     */
    public ObservableList<String> usersWithoutSeat() {
        return usersWithoutSeat;
    }

    /**
     * Returns the seats the server shows: the users who will play the next new game, the seats of
     * the prepared saved game, or the seats of the running game.
     *
     * @return the seats
     */
    public ObservableList<Seat> seats() {
        return seats;
    }

    /**
     * Returns which seats {@link #seats()} lists.
     *
     * @return the property
     */
    public ReadOnlyObjectProperty<Phase> phaseProperty() {
        return phase.getReadOnlyProperty();
    }

    /**
     * Returns the name of the host.
     *
     * @return the property; {@code null} while the host is not logged on
     */
    public ReadOnlyStringProperty hostNameProperty() {
        return hostName.getReadOnlyProperty();
    }

    /**
     * Returns the saved game the host prepared.
     *
     * @return the property; {@code null} if none is prepared
     */
    public ReadOnlyStringProperty preparedGameProperty() {
        return preparedGame.getReadOnlyProperty();
    }

    /**
     * Returns the name the server knows the local user by.
     *
     * @return the property; empty until the server says it
     */
    public ReadOnlyStringProperty ownNameProperty() {
        return ownName.getReadOnlyProperty();
    }

    /**
     * Returns whether the local user is in the game: on the list of players of the next new game,
     * or holding a seat.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty joinedProperty() {
        return joined.getReadOnlyProperty();
    }

    /**
     * Returns how often the server has told the seats. It changes after the phase, the prepared game,
     * and the seats are all up to date, also when a game without any seat replaces another one, which
     * the list of seats does not show.
     *
     * @return the property
     */
    public ReadOnlyIntegerProperty seatUpdatesProperty() {
        return seatUpdates.getReadOnlyProperty();
    }

    /**
     * Returns the server's latest statistics, which only the host receives, as they are shown. The
     * list always has the same length.
     *
     * @return the property; the values are dashes before the statistics arrived
     */
    public ReadOnlyObjectProperty<List<ServerStatistic>> statisticsProperty() {
        return statistics.getReadOnlyProperty();
    }

    /**
     * Notes that the server runs inside this application, so that its memory use includes the
     * client's.
     */
    public void setInsideApplication() {
        insideApplication = true;
    }

    /**
     * Returns whether the local user is the host, who alone may start games, release seats, and
     * read the statistics.
     *
     * @return the property
     */
    public ReadOnlyBooleanProperty hostProperty() {
        return host;
    }

    @Override
    public void connectedPlayersChanged(List<String> userNames, String hostUserName) {
        users.setAll(userNames);
        hostName.set(hostUserName);
        updateUsersWithoutSeat(List.copyOf(seats));
    }

    @Override
    public void seatsChanged(Phase newPhase, String savedGame, List<Seat> newSeats) {
        phase.set(newPhase);
        preparedGame.set(savedGame);
        updateJoined(newSeats);
        updateUsersWithoutSeat(newSeats);
        seats.setAll(newSeats);
        seatUpdates.set(seatUpdates.get() + 1);
    }

    @Override
    public void nameChanged(String name) {
        ownName.set(name);
        updateJoined(seats);
    }

    @Override
    public void serverStatsChanged(Stats newStats) {
        statistics.set(ServerStatistic.of(newStats, insideApplication));
    }

    /**
     * Works out whether a seat is held under the local user's name.
     *
     * @param currentSeats the seats
     */
    private void updateJoined(List<Seat> currentSeats) {
        joined.set(holds(currentSeats, ownName.get()));
    }

    /**
     * Works out which logged-on users hold no seat.
     *
     * @param currentSeats the seats
     */
    private void updateUsersWithoutSeat(List<Seat> currentSeats) {
        usersWithoutSeat.setAll(users.stream().filter(user -> !holds(currentSeats, user)).toList());
    }

    /**
     * Returns whether a user holds a seat.
     *
     * @param currentSeats the seats
     * @param user the user's name
     * @return whether one of the seats is held under that name
     */
    private static boolean holds(List<Seat> currentSeats, String user) {
        return currentSeats.stream().anyMatch(seat -> seat.state() == State.HELD && seat.holder() != null
                && seat.holder().equalsIgnoreCase(user));
    }

    /**
     * Joins the game: before a game starts, the user will play the next new game; otherwise the
     * user takes the first open seat.
     */
    public void join() {
        UiResults.handle(commands.joinGame(null), ui, ignored -> {}, errors);
    }

    /**
     * Takes an open seat of the prepared saved game or of the running game.
     *
     * @param seat the seat, which must be open
     */
    public void take(Seat seat) {
        if (seat == null || !seat.isOpen() || phase.get() == Phase.ROSTER) {
            errors.accept(Messages.text("console.no_seat_selected"));
            return;
        }
        UiResults.handle(commands.joinGame(seat.playerName()), ui, ignored -> {}, errors);
    }

    /** Leaves the game and stays logged on; the seat becomes open. */
    public void leave() {
        UiResults.handle(commands.leaveGame(), ui, ignored -> {}, errors);
    }

    /**
     * Changes the user's name, and the name of their player, without logging on again.
     *
     * @param name the new name
     */
    public void rename(String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty()) {
            errors.accept(Messages.text("console.no_name"));
            return;
        }
        UiResults.handle(commands.rename(trimmed), ui, ignored -> {}, errors);
    }

    /**
     * Returns whether the host can release a seat or kick its user.
     *
     * @param seat the seat, or {@code null}
     * @return false without a seat and for a seat of the computer
     */
    public static boolean canRelease(Seat seat) {
        return seat != null && seat.state() != State.COMPUTER;
    }

    /**
     * Makes a seat open again, whoever holds or has reserved it. Only the host may.
     *
     * @param seat the seat
     */
    public void release(Seat seat) {
        if (canRelease(seat)) {
            UiResults.handle(commands.releaseSeat(seat.playerName(), false), ui, ignored -> {}, errors);
        }
    }

    /**
     * Removes the user from a seat, who may not take it again. Only the host may.
     *
     * @param seat the seat
     */
    public void kick(Seat seat) {
        if (canRelease(seat)) {
            UiResults.handle(commands.releaseSeat(seat.playerName(), true), ui, ignored -> {}, errors);
        }
    }

    /** Asks the server to shut down. Only the host may, and only if the server's owner allows it. */
    public void shutdownServer() {
        UiResults.handle(commands.shutdownServer(), ui, ignored -> {}, errors);
    }

    /** Asks the server for its statistics. Only the host may. */
    public void refreshStats() {
        UiResults.handle(commands.requestServerStats(), ui, ignored -> {}, errors);
    }

    /**
     * Asks the server to offer the seats of a saved game. Only the host may.
     *
     * @param savedGame the saved game
     */
    public void prepare(String savedGame) {
        UiResults.handle(commands.prepareLoadGame(Objects.requireNonNull(savedGame, "savedGame")), ui,
                ignored -> {}, errors);
    }

    /**
     * Starts a game: loads the saved game if one is given, otherwise starts the scenario. Only the
     * host may; the game begins when the server sends its world to the users who hold a seat.
     *
     * @param scenario the scenario, or {@code null}
     * @param savedGame the saved game, or {@code null}
     * @param extraSeats the number of open seats a new game gets besides those of the users who
     *                   joined
     * @param computerRailroads the number of computer-controlled railroads a new game gets
     */
    public void start(String scenario, String savedGame, int extraSeats, int computerRailroads) {
        if (savedGame != null) {
            UiResults.handle(commands.loadGame(savedGame), ui, ignored -> {}, errors);
        } else if (scenario != null) {
            UiResults.handle(commands.newGame(scenario, extraSeats, computerRailroads), ui, ignored -> {}, errors);
        } else {
            errors.accept(Messages.text("console.no_game_selected"));
        }
    }

    /**
     * Starts a new game from the position of a saved game, whose players the users take over, whoever
     * owned them. Only the host may.
     *
     * @param savedGame the saved game
     * @param extraSeats the number of open seats that are added
     * @param computerRailroads the number of computer-controlled railroads that are added
     */
    public void startAsNewGame(String savedGame, int extraSeats, int computerRailroads) {
        UiResults.handle(commands.newGame(Objects.requireNonNull(savedGame, "savedGame"), extraSeats,
                computerRailroads), ui, ignored -> {}, errors);
    }
}
