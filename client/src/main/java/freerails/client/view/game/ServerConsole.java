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

import freerails.client.view.AppIcon;
import freerails.client.viewmodel.game.ServerStatistic;
import freerails.client.viewmodel.game.ServerViewModel;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;

/**
 * The server console: who is logged on and who holds which seat, what every user can do about
 * their own place in the game (join, take an open seat, leave, change the name), and, for the
 * host, what only the host can do (release a seat, kick a user from a seat) and the server's
 * statistics. It follows a {@link ServerViewModel} and asks the server for statistics while it is
 * shown. Used in the launcher's lobby and from the game window.
 */
public final class ServerConsole {

    /** The number of rows the statistics are laid out in, filled column by column. */
    private static final int STATISTICS_ROWS = 6;
    private static final double MIN_LIST_HEIGHT = 80;

    private final Stage stage = new Stage();
    private final ServerViewModel server;
    private final ListView<Seat> seats = new ListView<>();
    private final ListView<String> users = new ListView<>();
    private final GridPane statistics = new GridPane(12, 4);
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
        AppIcon.addTo(stage);
        stage.setTitle("Server console");
        stage.setScene(new Scene(content(), 760, 580));
        stage.setMinWidth(660);
        stage.setMinHeight(520);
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

    /** Closes the console, such as when the user disconnects from its server. */
    public void close() {
        stage.close();
    }

    /**
     * Creates the content of the window: the user's name at the top, the seats and the users side by
     * side in the middle, which take all the remaining height and scroll, and the host's part at the
     * bottom.
     *
     * @return the content
     */
    private BorderPane content() {
        GridPane lists = new GridPane(12, 0);
        lists.addRow(0, seatsPane(), usersPane());
        lists.getColumnConstraints().addAll(percentWidth(60), percentWidth(40));
        RowConstraints row = new RowConstraints();
        row.setVgrow(Priority.ALWAYS);
        lists.getRowConstraints().add(row);
        BorderPane.setMargin(lists, new Insets(12, 0, 12, 0));

        BorderPane content = new BorderPane(lists);
        content.setTop(namePane());
        content.setBottom(serverPane());
        content.setPadding(new Insets(12));
        return content;
    }

    /**
     * Creates the row in which the user changes their name.
     *
     * @return the row
     */
    private HBox namePane() {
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
        return nameRow;
    }

    /**
     * Creates the list of seats with the buttons that act on them.
     *
     * @return the pane
     */
    private VBox seatsPane() {
        Label heading = heading("");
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
        fillHeight(seats);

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
        for (Button hostOnly : List.of(release, kick)) {
            hostOnly.disableProperty().bind(Bindings.createBooleanBinding(
                    () -> !server.hostProperty().get()
                            || !ServerViewModel.canRelease(seats.getSelectionModel().getSelectedItem()),
                    server.hostProperty(), seats.getSelectionModel().selectedItemProperty()));
        }
        HBox hostButtons = new HBox(8, new Label("Host:"), release, kick);
        hostButtons.setAlignment(Pos.CENTER_LEFT);
        showToHostOnly(hostButtons);
        return new VBox(8, heading, seats, userButtons, hostButtons);
    }

    /**
     * Creates the list of logged-on users.
     *
     * @return the pane
     */
    private VBox usersPane() {
        users.setItems(server.users());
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
        fillHeight(users);
        return new VBox(8, heading("Logged on"), users);
    }

    /**
     * Creates the host's part about the server as a whole: its statistics and the button that shuts
     * it down.
     *
     * @return the pane, which never gets smaller than its content
     */
    private VBox serverPane() {
        Button shutdown = new Button("Shut down server");
        shutdown.setOnAction(event -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "Shut down the server? Everyone is disconnected and the game ends; save it first.",
                    ButtonType.OK, ButtonType.CANCEL);
            confirm.initOwner(stage);
            confirm.showAndWait().filter(button -> button == ButtonType.OK).ifPresent(button -> server.shutdownServer());
        });
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox top = new HBox(8, heading("Server statistics"), gap, shutdown);
        top.setAlignment(Pos.CENTER_LEFT);

        server.statisticsProperty().addListener((observable, oldValue, newValue) -> showStatistics(newValue));
        showStatistics(server.statisticsProperty().get());
        VBox pane = new VBox(8, top, statistics);
        pane.setMinHeight(Region.USE_PREF_SIZE);
        showToHostOnly(pane);
        return pane;
    }

    /**
     * Shows the statistics as pairs of a label and a value.
     *
     * @param values the statistics
     */
    private void showStatistics(List<ServerStatistic> values) {
        statistics.getChildren().clear();
        for (int i = 0; i < values.size(); i++) {
            int column = i / STATISTICS_ROWS * 2;
            int row = i % STATISTICS_ROWS;
            Label label = new Label(values.get(i).label() + ":");
            label.setMinWidth(Region.USE_PREF_SIZE);
            Label value = new Label(values.get(i).value());
            // Keeps the second pair of columns in place when the short values of the first change.
            value.setMinWidth(column == 0 ? 110 : Region.USE_PREF_SIZE);
            statistics.add(label, column, row);
            statistics.add(value, column + 1, row);
        }
    }

    /**
     * Creates a heading.
     *
     * @param text the text
     * @return the label
     */
    private static Label heading(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold;");
        return label;
    }

    /**
     * Creates a column that takes a share of the width.
     *
     * @param percent the share in percent
     * @return the column
     */
    private static ColumnConstraints percentWidth(double percent) {
        ColumnConstraints column = new ColumnConstraints();
        column.setPercentWidth(percent);
        return column;
    }

    /**
     * Lets a list take the height its pane has left, but never less than a few rows.
     *
     * @param list the list
     */
    private static void fillHeight(ListView<?> list) {
        list.setMinHeight(MIN_LIST_HEIGHT);
        list.setPrefHeight(MIN_LIST_HEIGHT);
        VBox.setVgrow(list, Priority.ALWAYS);
    }

    /**
     * Shows a part of the window only while the local user is the host.
     *
     * @param node the part
     */
    private void showToHostOnly(Node node) {
        node.visibleProperty().bind(server.hostProperty());
        node.managedProperty().bind(server.hostProperty());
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
            case COMPUTER -> seat.playerName() + " — computer";
            case HELD -> seat.holder() == null || seat.holder().equalsIgnoreCase(seat.playerName())
                    ? seat.playerName() : seat.playerName() + " — held by " + seat.holder();
            case RESERVED -> seat.playerName() + " — reserved for "
                    + (seat.holder() == null ? "a user who is not connected" : seat.holder() + " (not connected)");
        };
    }
}
