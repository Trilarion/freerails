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

package freerails.client.view.game;

import freerails.client.viewmodel.game.ServerViewModel;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import freerails.network.message.SetServerStatsCommandToClient.Stats;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Objects;

/**
 * The server console: who is logged on and who holds which seat, what every user can do about
 * their own place in the game (join, take an open seat, leave, change the name), and, for the
 * host, what only the host can do (release a seat, kick a user from a seat) and the server's
 * statistics. It follows a {@link ServerViewModel} and asks the server for statistics while it is
 * shown. Used in the launcher's lobby and from the game window.
 */
public final class ServerConsole {

    private static final double MEGABYTE = 1024.0 * 1024.0;

    private final Stage stage = new Stage();
    private final ServerViewModel server;
    private final ListView<Seat> seats = new ListView<>();
    private final ListView<String> users = new ListView<>();
    private final Label statistics = new Label();
    private final Timeline refresh;

    /**
     * Creates the console on the JavaFX application thread.
     *
     * @param owner the window the console belongs to
     * @param server the server as the local user sees it
     */
    public ServerConsole(Stage owner, ServerViewModel server) {
        this.server = Objects.requireNonNull(server, "server");
        stage.initOwner(owner);
        stage.setTitle("Server console");
        stage.setScene(new Scene(content(), 620, 560));
        refresh = new Timeline(new KeyFrame(Duration.seconds(2), event -> server.refreshStats()));
        refresh.setCycleCount(Timeline.INDEFINITE);
        stage.setOnHidden(event -> refresh.stop());
    }

    /** Shows the console, or brings it to the front if it is already shown. */
    public void show() {
        if (!stage.isShowing()) {
            stage.show();
            if (server.hostProperty().get()) {
                server.refreshStats();
                refresh.play();
            }
        }
        stage.toFront();
    }

    /**
     * Creates the content of the window.
     *
     * @return the content
     */
    private VBox content() {
        TextField name = new TextField();
        name.setPromptText("Your name");
        name.textProperty().set(server.ownNameProperty().get());
        server.ownNameProperty().addListener((observable, oldValue, newValue) -> name.setText(newValue));
        Button rename = new Button("Change name");
        rename.setOnAction(event -> server.rename(name.getText()));
        name.setOnAction(event -> server.rename(name.getText()));
        HBox nameRow = new HBox(8, new Label("Your name:"), name, rename);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(name, Priority.ALWAYS);

        Label heading = new Label();
        heading.setStyle("-fx-font-weight: bold;");
        heading.textProperty().bind(Bindings.createStringBinding(this::seatsHeading,
                server.phaseProperty(), server.preparedGameProperty()));
        seats.setItems(server.seats());
        seats.setPlaceholder(new Label("Nobody has joined yet."));
        seats.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Seat seat, boolean empty) {
                super.updateItem(seat, empty);
                setText(empty || seat == null ? null : describe(seat));
            }
        });
        VBox.setVgrow(seats, Priority.ALWAYS);

        Button join = new Button();
        join.textProperty().bind(Bindings.when(server.joinedProperty()).then("Leave the game")
                .otherwise("Join the game"));
        join.setOnAction(event -> {
            if (server.joinedProperty().get()) {
                server.leave();
            } else {
                server.join();
            }
        });
        Button take = new Button("Take the selected seat");
        take.setOnAction(event -> server.take(seats.getSelectionModel().getSelectedItem()));
        take.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            Seat selected = seats.getSelectionModel().getSelectedItem();
            return selected == null || !selected.isOpen() || server.phaseProperty().get() == Phase.ROSTER;
        }, seats.getSelectionModel().selectedItemProperty(), server.phaseProperty(), server.seats()));
        HBox userButtons = new HBox(8, join, take);

        Button release = new Button("Release seat");
        release.setOnAction(event -> server.release(seats.getSelectionModel().getSelectedItem()));
        Button kick = new Button("Kick from seat");
        kick.setOnAction(event -> server.kick(seats.getSelectionModel().getSelectedItem()));
        for (Button hostOnly : new Button[] {release, kick}) {
            hostOnly.disableProperty().bind(server.hostProperty().not()
                    .or(seats.getSelectionModel().selectedItemProperty().isNull()));
        }
        Button shutdown = new Button("Shut down server");
        shutdown.setOnAction(event -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "Shut down the server? Everyone is disconnected and the game ends; save it first.",
                    ButtonType.OK, ButtonType.CANCEL);
            confirm.initOwner(stage);
            confirm.showAndWait().filter(button -> button == ButtonType.OK).ifPresent(button -> server.shutdownServer());
        });
        HBox hostButtons = new HBox(8, new Label("Host:"), release, kick, shutdown);
        hostButtons.setAlignment(Pos.CENTER_LEFT);
        hostButtons.visibleProperty().bind(server.hostProperty());
        hostButtons.managedProperty().bind(server.hostProperty());

        users.setItems(server.users());
        users.setPrefHeight(110);
        users.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(String user, boolean empty) {
                super.updateItem(user, empty);
                setText(empty || user == null ? null
                        : user.equalsIgnoreCase(Objects.requireNonNullElse(server.hostNameProperty().get(), ""))
                        ? user + " (host)" : user);
            }
        });
        server.hostNameProperty().addListener((observable, oldValue, newValue) -> users.refresh());
        Label usersHeading = new Label("Logged on");
        usersHeading.setStyle("-fx-font-weight: bold;");

        Label statsHeading = new Label("Server statistics");
        statsHeading.setStyle("-fx-font-weight: bold;");
        statistics.setWrapText(true);
        VBox statsBox = new VBox(4, statsHeading, statistics);
        statsBox.visibleProperty().bind(server.hostProperty());
        statsBox.managedProperty().bind(server.hostProperty());
        server.statsProperty().addListener((observable, oldValue, newValue) -> statistics.setText(format(newValue)));

        VBox box = new VBox(10, nameRow, heading, seats, userButtons, hostButtons, usersHeading, users, statsBox);
        box.setPadding(new Insets(12));
        return box;
    }

    private String seatsHeading() {
        return switch (server.phaseProperty().get()) {
            case ROSTER -> "Players of the next new game";
            case PREPARED -> "Seats of " + server.preparedGameProperty().get();
            case RUNNING -> "Seats of the running game";
        };
    }

    private static String describe(Seat seat) {
        return switch (seat.state()) {
            case OPEN -> seat.playerName() + " — open";
            case HELD -> seat.holder() == null || seat.holder().equalsIgnoreCase(seat.playerName())
                    ? seat.playerName() : seat.playerName() + " — held by " + seat.holder();
            case RESERVED -> seat.playerName() + " — reserved for "
                    + (seat.holder() == null ? "a user who is not connected" : seat.holder() + " (not connected)");
        };
    }

    private static String format(Stats stats) {
        if (stats == null) {
            return "";
        }
        long seconds = stats.uptimeMillis() / 1000;
        String uptime = String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        StringBuilder text = new StringBuilder();
        text.append("Running for ").append(uptime).append(", ").append(stats.users()).append(" users logged on, ")
                .append(stats.openConnections()).append(" connections, ")
                .append(String.format("%.0f", stats.usedMemoryBytes() / MEGABYTE)).append(" MB used.\n");
        if (stats.gameRunning()) {
            text.append("Game in progress: ").append(stats.players()).append(" seats, ")
                    .append(stats.heldSeats()).append(" held, ").append(stats.reservedSeats()).append(" reserved, ")
                    .append(stats.openSeats()).append(" open; ").append(stats.waitingUsers())
                    .append(" users without a seat; ").append(stats.gameTicks()).append(" ticks.");
        } else {
            text.append("No game in progress; ").append(stats.waitingUsers()).append(" users have not joined.");
        }
        return text.toString();
    }
}
