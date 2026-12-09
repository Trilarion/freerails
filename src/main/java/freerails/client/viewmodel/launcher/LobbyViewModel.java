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

package freerails.client.viewmodel.launcher;

import freerails.client.concurrent.UiExecutor;
import freerails.client.viewmodel.UiResults;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.client.service.game.ServerCommands;
import freerails.client.session.SessionListener;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The server's lobby as the local user sees it before a game starts: who is logged on, who is the
 * host, and the seats of a saved game the host prepared. The host starts a scenario, or prepares a
 * saved game whose seats the users then claim, and loads it. It follows the session as a
 * {@link SessionListener}. Confined to the user interface thread.
 */
public final class LobbyViewModel implements SessionListener {

    private final ServerCommands commands;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObservableList<String> users = FXCollections.observableArrayList();
    private final ObservableList<Seat> seats = FXCollections.observableArrayList();
    private final ReadOnlyStringWrapper hostName = new ReadOnlyStringWrapper(this, "hostName");
    private final ReadOnlyStringWrapper preparedGame = new ReadOnlyStringWrapper(this, "preparedGame");
    private final ReadOnlyBooleanProperty host;

    /**
     * Creates the view model.
     *
     * @param commands sends the commands to the server
     * @param host whether the local user is the host
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public LobbyViewModel(ServerCommands commands, ReadOnlyBooleanProperty host, UiExecutor ui,
                          Consumer<String> errors) {
        this.commands = Objects.requireNonNull(commands, "actions");
        this.host = Objects.requireNonNull(host, "host");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Returns the logged-on users.
     *
     * @return the user names, in the order they logged on
     */
    public ObservableList<String> users() {
        return users;
    }

    /**
     * Returns the seats of the prepared saved game.
     *
     * @return the seats, ordered by player id; empty if no saved game is prepared
     */
    public ObservableList<Seat> seats() {
        return seats;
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
     * Returns whether the local user is the host, who alone may start games.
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
    }

    @Override
    public void seatsChanged(String savedGame, List<Seat> newSeats) {
        preparedGame.set(savedGame);
        seats.setAll(newSeats);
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
     * Claims a seat of the prepared saved game.
     *
     * @param seat the seat
     */
    public void claim(Seat seat) {
        UiResults.handle(commands.claimSeat(seat.playerName()), ui, ignored -> {}, errors);
    }

    /**
     * Starts a game: loads the saved game if one is given, otherwise starts the scenario. Only the
     * host may; the game begins when the server sends its world.
     *
     * @param scenario the scenario, or {@code null}
     * @param savedGame the saved game, or {@code null}
     */
    public void start(String scenario, String savedGame) {
        if (savedGame != null) {
            UiResults.handle(commands.loadGame(savedGame), ui, ignored -> {}, errors);
        } else if (scenario != null) {
            UiResults.handle(commands.newGame(scenario), ui, ignored -> {}, errors);
        } else {
            errors.accept("Select a scenario or saved game.");
        }
    }
}
