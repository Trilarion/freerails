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
import freerails.client.service.game.GameActions;
import freerails.client.viewmodel.UiResults;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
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
 * saved game whose seats the users then claim, and loads it. Confined to the user interface thread.
 */
public final class LobbyViewModel {

    private final GameActions actions;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObservableList<String> users = FXCollections.observableArrayList();
    private final ObservableList<Seat> seats = FXCollections.observableArrayList();
    private final ReadOnlyStringWrapper hostName = new ReadOnlyStringWrapper(this, "hostName");
    private final ReadOnlyStringWrapper preparedGame = new ReadOnlyStringWrapper(this, "preparedGame");
    private final ReadOnlyBooleanWrapper host = new ReadOnlyBooleanWrapper(this, "host");

    /**
     * Creates the view model.
     *
     * @param actions sends the commands to the server
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public LobbyViewModel(GameActions actions, UiExecutor ui, Consumer<String> errors) {
        this.actions = Objects.requireNonNull(actions, "actions");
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
        return host.getReadOnlyProperty();
    }

    /**
     * Shows whether the local user is the host, as the server said at the log-on.
     *
     * @param localUserIsHost whether the local user is the host
     */
    void loggedOn(boolean localUserIsHost) {
        host.set(localUserIsHost);
    }

    /**
     * Shows who is logged on.
     *
     * @param userNames the user names, in the order they logged on
     * @param hostUserName the name of the host, or {@code null}
     */
    void usersChanged(List<String> userNames, String hostUserName) {
        users.setAll(userNames);
        hostName.set(hostUserName);
    }

    /**
     * Shows the seats of the prepared saved game.
     *
     * @param savedGame the saved game, or {@code null} if none is prepared
     * @param newSeats the seats
     */
    void seatsChanged(String savedGame, List<Seat> newSeats) {
        preparedGame.set(savedGame);
        seats.setAll(newSeats);
    }

    /**
     * Asks the server to offer the seats of a saved game. Only the host may.
     *
     * @param savedGame the saved game
     */
    public void prepare(String savedGame) {
        UiResults.handle(actions.prepareLoadGame(Objects.requireNonNull(savedGame, "savedGame")), ui,
                ignored -> {}, errors);
    }

    /**
     * Claims a seat of the prepared saved game.
     *
     * @param seat the seat
     */
    public void claim(Seat seat) {
        UiResults.handle(actions.claimSeat(seat.playerName()), ui, ignored -> {}, errors);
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
            UiResults.handle(actions.loadGame(savedGame), ui, ignored -> {}, errors);
        } else if (scenario != null) {
            UiResults.handle(actions.newGame(scenario), ui, ignored -> {}, errors);
        } else {
            errors.accept("Select a scenario or saved game.");
        }
    }
}
