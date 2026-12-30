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

package freerails.client.view.launcher;

import freerails.client.i18n.Messages;
import freerails.client.settings.Language;
import freerails.client.view.AppIcon;
import freerails.client.view.game.GameWindow;
import freerails.client.view.game.ServerConsole;
import freerails.client.viewmodel.LanguageLabels;
import freerails.client.viewmodel.ProgramInfo;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.game.SeatLabels;
import freerails.client.viewmodel.game.ServerViewModel;
import freerails.client.viewmodel.launcher.GameChoice;
import freerails.client.viewmodel.launcher.LauncherViewModel;
import freerails.client.viewmodel.launcher.LauncherViewModel.MessageKind;
import freerails.client.viewmodel.launcher.LauncherViewModel.Step;
import freerails.client.viewmodel.launcher.ServerChoice;
import freerails.network.message.NewGameCommandToServer;
import freerails.network.message.SetSeatsCommandToClient.Phase;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * The launcher window: its two pages, the server to connect to and the server's lobby, are bound to
 * the {@link LauncherViewModel}. It opens the game window once the game of the connected client
 * begins and closes when the launcher is done.
 */
public final class LauncherApplication extends Application {

    private static LaunchRequest launchRequest;

    private final StackPane pageContainer = new StackPane();
    private final Label statusLabel = new Label();
    private final TreeView<String> games = new TreeView<>();
    private final TreeItem<String> newGames = new TreeItem<>(Messages.text("launcher.new_games"));
    private final TreeItem<String> savedGames = new TreeItem<>(Messages.text("launcher.saved_games"));
    private final ListView<Seat> seats = new ListView<>();
    private final Label seatsHeading = heading("");
    private final Label withoutSeat = new Label();
    private final Button takeSeat = new Button(Messages.text("launcher.take_seat"));
    private final Spinner<Integer> extraSeats = new Spinner<>(0, 9, 0);
    private final Spinner<Integer> computerRailroads =
            new Spinner<>(0, NewGameCommandToServer.MAX_COMPUTER_RAILROADS, 0);
    private ServerConsole serverConsole;
    private boolean selectingGame;
    private Stage stage;
    private LauncherViewModel viewModel;
    private Map<Step, Node> pages;

    /** Creates the application; JavaFX calls it. */
    public LauncherApplication() {}

    /**
     * Starts JavaFX with the launcher and the lifecycle callbacks.
     *
     * @param program what the user can read about the program
     * @param launcher creates the launcher's view model, on the JavaFX application thread
     * @param onStarted runs after the launcher is shown
     * @param onStopped runs when the JavaFX application shuts down
     */
    public static void launch(ProgramInfo program, Supplier<LauncherViewModel> launcher, Runnable onStarted,
                              Runnable onStopped) {
        launchRequest = new LaunchRequest(
                Objects.requireNonNull(program, "program"),
                Objects.requireNonNull(launcher, "launcher"),
                Objects.requireNonNull(onStarted, "onStarted"),
                Objects.requireNonNull(onStopped, "onStopped"));
        Application.launch(LauncherApplication.class);
    }

    /**
     * Creates and shows the launcher.
     *
     * @param primaryStage the primary window
     */
    @Override
    public void start(Stage primaryStage) {
        LaunchRequest request = Objects.requireNonNull(launchRequest, "launchRequest");
        stage = primaryStage;
        viewModel = request.launcher().get();
        Button connect = new Button(Messages.text("launcher.connect"));
        pages = Map.of(Step.CONNECT, connectPage(connect), Step.LOBBY, lobbyPage());
        bindWindow();

        BorderPane root = new BorderPane();
        root.setTop(statusLabel);
        root.setCenter(pageContainer);
        BorderPane.setMargin(statusLabel, new Insets(10, 12, 4, 12));
        BorderPane.setMargin(pageContainer, new Insets(4, 12, 4, 12));
        Label version = new Label(request.program().versionText());
        version.setStyle("-fx-text-fill: #666666;");
        root.setBottom(version);
        BorderPane.setAlignment(version, Pos.CENTER_RIGHT);
        BorderPane.setMargin(version, new Insets(0, 12, 8, 12));

        AppIcon.addTo(stage);
        AppIcon.showInDock();
        stage.setTitle(Messages.text("launcher.title"));
        stage.setMinWidth(640);
        stage.setMinHeight(480);
        stage.setScene(new Scene(root, 720, 540));
        stage.show();
        Platform.runLater(() -> {
            stage.toFront();
            stage.requestFocus();
            connect.requestFocus();
        });
        request.onStarted().run();
    }

    /**
     * Stops the game and reports that the application stopped.
     */
    @Override
    public void stop() {
        try {
            if (viewModel != null) {
                viewModel.stop();
            }
        } finally {
            if (launchRequest != null) {
                launchRequest.onStopped().run();
            }
        }
    }

    /**
     * Binds the status, the shown page, and the end of the launcher to the view model.
     */
    private void bindWindow() {
        statusLabel.setWrapText(true);
        statusLabel.setMinHeight(26);
        statusLabel.setMaxWidth(Double.MAX_VALUE);
        statusLabel.textProperty().bind(viewModel.statusProperty());
        viewModel.statusKindProperty().addListener((observable, oldValue, newValue) -> styleStatus(newValue));
        styleStatus(viewModel.statusKindProperty().get());
        pageContainer.disableProperty().bind(viewModel.busyProperty());
        viewModel.currentStepProperty().addListener((observable, oldValue, newValue) -> showStep(newValue));
        showStep(viewModel.currentStepProperty().get());
        viewModel.gameProperty().addListener((observable, oldValue, newValue) -> {
            if (serverConsole != null) {
                serverConsole.close();
                serverConsole = null;
            }
            if (newValue != null) {
                bindLobby(newValue.server());
            }
        });
        viewModel.finishedProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue) {
                showGame(viewModel.gameProperty().get());
            }
        });
        // The user may have started or stopped a server in another window meanwhile.
        stage.focusedProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue) {
                viewModel.lookForServer();
            }
        });
        stage.setOnCloseRequest(event -> {
            if (!confirm(viewModel.disconnectWarning())) {
                event.consume();
            }
        });
    }

    /**
     * Opens the game window and closes the launcher.
     *
     * @param game the game
     */
    private void showGame(GameViewModel game) {
        if (serverConsole != null) {
            serverConsole.close();
        }
        new GameWindow(game, launchRequest.program(), getHostServices()::showDocument).show();
        stage.close();
    }

    /**
     * Shows a page.
     *
     * @param step the page
     */
    private void showStep(Step step) {
        pageContainer.getChildren().setAll(pages.get(step));
    }

    /**
     * Colors the status message by its kind.
     *
     * @param kind the kind, or {@code null} without a message
     */
    private void styleStatus(MessageKind kind) {
        if (kind == null) {
            statusLabel.setStyle("");
            return;
        }
        String color = switch (kind) {
            case INFO -> "#333333";
            case WARNING -> "#9a6700";
            case ERROR -> "#b42318";
        };
        statusLabel.setStyle("-fx-text-fill: " + color + ";");
    }

    /**
     * Asks the user to go on despite a warning.
     *
     * @param warning the warning, or an empty string to go on without asking
     * @return whether to go on
     */
    private boolean confirm(String warning) {
        if (warning.isEmpty()) {
            return true;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, Messages.text("launcher.continue"),
                ButtonType.YES, ButtonType.NO);
        alert.initOwner(stage);
        alert.setTitle(Messages.text("launcher.title"));
        alert.setHeaderText(warning);
        return alert.showAndWait().filter(button -> button == ButtonType.YES).isPresent();
    }

    // ---- The first page ----

    /**
     * Creates the page with the player's name and the server to connect to.
     *
     * @param connect the button that connects
     * @return the page
     */
    private Node connectPage(Button connect) {
        TextField playerName = new TextField();
        playerName.textProperty().bindBidirectional(viewModel.form().playerNameProperty());
        HBox nameRow = new HBox(8, new Label(Messages.text("launcher.your_name")), playerName);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(playerName, Priority.ALWAYS);

        ToggleGroup servers = new ToggleGroup();
        VBox thisComputer = serverBox(Messages.text("launcher.this_computer"), ServerChoice.THIS_COMPUTER, servers,
                thisComputerFields());
        VBox otherServer = serverBox(Messages.text("launcher.another_server"), ServerChoice.OTHER_SERVER, servers,
                otherServerFields());

        connect.setDefaultButton(true);
        connect.disableProperty().bind(viewModel.connectEnabledProperty().not());
        connect.setOnAction(event -> viewModel.connect());
        HBox buttons = new HBox(8, languageRow(), gap(), connect);
        buttons.setAlignment(Pos.CENTER_LEFT);

        VBox page = new VBox(12, nameRow, thisComputer, otherServer, gap(), buttons);
        page.setPadding(new Insets(8));
        return page;
    }

    /**
     * Creates the choice of the language, with a note once the user has chosen another one than the
     * application uses.
     *
     * @return the row
     */
    private Node languageRow() {
        ComboBox<Language> language = new ComboBox<>(FXCollections.observableArrayList(Language.values()));
        language.setConverter(new StringConverter<>() {
            @Override
            public String toString(Language value) {
                return value == null ? "" : LanguageLabels.of(value);
            }

            @Override
            public Language fromString(String text) {
                throw new UnsupportedOperationException("The language is not typed.");
            }
        });
        language.valueProperty().bindBidirectional(viewModel.form().languageProperty());
        Label note = new Label(Messages.text("language.restart"));
        note.visibleProperty().bind(viewModel.form().languageChangedBinding());
        HBox row = new HBox(8, new Label(Messages.text("launcher.language")), language, note);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * Creates a choice of a server with the fields it needs; a choice the role does not offer is left
     * out.
     *
     * @param text the text of the choice
     * @param server the server
     * @param servers the group of the choices
     * @param fields the fields, which are only enabled while the server is chosen
     * @return the section
     */
    private VBox serverBox(String text, ServerChoice server, ToggleGroup servers, Node fields) {
        RadioButton button = new RadioButton(text);
        button.setStyle("-fx-font-weight: bold;");
        button.setToggleGroup(servers);
        button.setSelected(viewModel.form().serverChoiceProperty().get() == server);
        button.selectedProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue) {
                viewModel.form().serverChoiceProperty().set(server);
            }
        });
        fields.disableProperty().bind(button.selectedProperty().not());
        VBox.setMargin(fields, new Insets(0, 0, 0, 24));
        VBox box = new VBox(8, button, fields);
        box.setPadding(new Insets(8));
        box.setStyle("-fx-border-color: derive(-fx-base, -25%); -fx-border-radius: 3;");
        box.setVisible(viewModel.isOffered(server));
        box.setManaged(viewModel.isOffered(server));
        return box;
    }

    /**
     * Creates the fields of the server of this computer. A server that runs already has its port.
     *
     * @return the fields
     */
    private Node thisComputerFields() {
        Label text = new Label();
        text.setWrapText(true);
        text.textProperty().bind(viewModel.thisComputerTextProperty());
        if (!viewModel.startsServer()) {
            return new VBox(text);
        }
        CheckBox openToNetwork = new CheckBox(Messages.text("launcher.open_to_network"));
        openToNetwork.selectedProperty().bindBidirectional(viewModel.form().openToNetworkProperty());
        TextField port = portField(viewModel.form().serverPortProperty());
        HBox row = new HBox(8, openToNetwork, gap(), new Label(Messages.text("launcher.port")), port);
        row.setAlignment(Pos.CENTER_LEFT);
        return new VBox(8, text, row);
    }

    /**
     * Creates the fields of another server.
     *
     * @return the fields
     */
    private Node otherServerFields() {
        TextField host = new TextField();
        host.textProperty().bindBidirectional(viewModel.form().remoteHostProperty());
        PasswordField hostToken = new PasswordField();
        hostToken.textProperty().bindBidirectional(viewModel.form().hostTokenProperty());
        hostToken.setPromptText(Messages.text("launcher.host_token.hint"));
        GridPane grid = new GridPane(8, 8);
        grid.addRow(0, new Label(Messages.text("launcher.host_name")), host, new Label(Messages.text("launcher.port")),
                portField(viewModel.form().remotePortProperty()));
        grid.addRow(1, new Label(Messages.text("launcher.host_token")), hostToken);
        GridPane.setColumnSpan(hostToken, 3);
        GridPane.setHgrow(host, Priority.ALWAYS);
        return grid;
    }

    /**
     * Creates a field for a port.
     *
     * @param port the entered port
     * @return the field
     */
    private static TextField portField(StringProperty port) {
        TextField field = new TextField();
        field.setPrefColumnCount(6);
        field.setPromptText("0-65535");
        field.textProperty().bindBidirectional(port);
        return field;
    }

    // ---- The lobby ----

    /**
     * Creates the lobby page: the game, which the host chooses, and who plays it.
     *
     * @return the page
     */
    private Node lobbyPage() {
        GridPane columns = new GridPane(12, 0);
        columns.addRow(0, gamePane(), playersPane());
        for (int i = 0; i < 2; i++) {
            ColumnConstraints half = new ColumnConstraints();
            half.setPercentWidth(50);
            columns.getColumnConstraints().add(half);
        }
        RowConstraints row = new RowConstraints();
        row.setVgrow(Priority.ALWAYS);
        columns.getRowConstraints().add(row);
        VBox.setVgrow(columns, Priority.ALWAYS);

        Button disconnect = new Button(Messages.text("launcher.disconnect"));
        disconnect.setOnAction(event -> {
            if (confirm(viewModel.disconnectWarning())) {
                viewModel.disconnect();
            }
        });
        Button console = new Button(Messages.text("launcher.server_console"));
        console.setOnAction(event -> {
            if (serverConsole == null) {
                serverConsole = new ServerConsole(stage, viewModel.lobby());
            }
            serverConsole.show();
        });
        Button start = new Button(Messages.text("launcher.start"));
        start.setDefaultButton(true);
        start.disableProperty().bind(viewModel.startEnabledProperty().not());
        showToHostOnly(start);
        start.setOnAction(event -> {
            if (confirm(viewModel.startWarning())) {
                viewModel.startGame();
            }
        });
        Button startAsNew = new Button(Messages.text("launcher.start_as_new"));
        startAsNew.setTooltip(new Tooltip(
                Messages.text("launcher.start_as_new.hint")));
        startAsNew.disableProperty().bind(viewModel.startAsNewEnabledProperty().not());
        showToHostOnly(startAsNew);
        startAsNew.setOnAction(event -> {
            if (confirm(viewModel.startWarning())) {
                viewModel.startAsNewGame();
            }
        });
        HBox buttons = new HBox(8, disconnect, console, gap(), startAsNew, start);
        VBox page = new VBox(12, columns, buttons);
        page.setPadding(new Insets(8));
        return page;
    }

    /**
     * Creates the part about the game: what the lobby waits for, and the host's choice.
     *
     * @return the pane
     */
    private VBox gamePane() {
        Label text = new Label();
        text.setWrapText(true);
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.textProperty().bind(viewModel.lobbyTextProperty());

        TreeItem<String> root = new TreeItem<>();
        root.getChildren().setAll(List.of(newGames, savedGames));
        games.setRoot(root);
        games.setShowRoot(false);
        newGames.setExpanded(true);
        savedGames.setExpanded(true);
        bindGames();
        VBox.setVgrow(games, Priority.ALWAYS);
        showToHostOnly(games);

        extraSeats.setPrefWidth(70);
        extraSeats.valueProperty().addListener((observable, oldValue, newValue) -> {
            IntegerProperty property = viewModel.extraSeatsProperty();
            if (newValue != null && property != null) {
                property.set(newValue);
            }
        });
        HBox extraSeatsRow = new HBox(8, new Label(Messages.text("launcher.extra_seats")), extraSeats);
        extraSeatsRow.setAlignment(Pos.CENTER_LEFT);
        // A saved game that is continued has the seats it was saved with; only a new game gets more.
        extraSeatsRow.disableProperty().bind(viewModel.choice().selectedScenarioProperty().isNull()
                .and(viewModel.choice().selectedSavedGameProperty().isNull()));
        showToHostOnly(extraSeatsRow);

        computerRailroads.setPrefWidth(70);
        computerRailroads.valueProperty().addListener((observable, oldValue, newValue) -> {
            IntegerProperty property = viewModel.computerRailroadsProperty();
            if (newValue != null && property != null) {
                property.set(newValue);
            }
        });
        HBox computerRow = new HBox(8, new Label(Messages.text("launcher.computer_railroads")), computerRailroads);
        computerRow.setAlignment(Pos.CENTER_LEFT);
        computerRow.disableProperty().bind(extraSeatsRow.disableProperty());
        showToHostOnly(computerRow);
        return new VBox(8, heading(Messages.text("launcher.game")), text, games, extraSeatsRow, computerRow);
    }

    /**
     * Keeps the tree of games and the view model's choice in step. Selecting a heading of the tree
     * chooses no game.
     */
    private void bindGames() {
        GameChoice choice = viewModel.choice();
        followGames(newGames, choice.scenarios());
        followGames(savedGames, choice.savedGames());
        choice.selectedScenarioProperty().addListener((observable, oldValue, newValue) -> selectChosenGame());
        choice.selectedSavedGameProperty().addListener((observable, oldValue, newValue) -> selectChosenGame());
        games.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (selectingGame) {
                return;
            }
            if (newValue == null || newValue.getParent() == games.getRoot()) {
                choice.clear();
            } else if (newValue.getParent() == newGames) {
                choice.selectedScenarioProperty().set(newValue.getValue());
            } else {
                choice.selectedSavedGameProperty().set(newValue.getValue());
            }
        });
        selectChosenGame();
    }

    /**
     * Fills a heading of the tree with games, now and whenever they change.
     *
     * @param heading the heading
     * @param names the names of the games
     */
    private void followGames(TreeItem<String> heading, ObservableList<String> names) {
        Runnable fill = () -> {
            // Replacing the items moves the selection; that is not a choice of the user.
            selectingGame = true;
            heading.getChildren().setAll(names.stream().map(TreeItem::new).toList());
            selectingGame = false;
            selectChosenGame();
        };
        names.addListener((ListChangeListener<String>) change -> fill.run());
        fill.run();
    }

    /** Selects the chosen game in the tree; without one the selection stays on the heading, if any. */
    private void selectChosenGame() {
        GameChoice choice = viewModel.choice();
        String scenario = choice.selectedScenarioProperty().get();
        String name = scenario != null ? scenario : choice.selectedSavedGameProperty().get();
        TreeItem<String> heading = scenario != null ? newGames : savedGames;
        selectingGame = true;
        heading.getChildren().stream().filter(item -> item.getValue().equals(name)).findFirst()
                .ifPresent(item -> games.getSelectionModel().select(item));
        selectingGame = false;
    }

    /**
     * Creates the part about the players: the seats, who is logged on without one, and whether the
     * user plays.
     *
     * @return the pane
     */
    private VBox playersPane() {
        seats.setPlaceholder(new Label(Messages.text("launcher.nobody_plays")));
        VBox.setVgrow(seats, Priority.ALWAYS);
        withoutSeat.setWrapText(true);
        withoutSeat.setMinHeight(Region.USE_PREF_SIZE);

        CheckBox playing = new CheckBox(Messages.text("launcher.playing"));
        playing.setSelected(viewModel.playingProperty().get());
        viewModel.playingProperty().addListener((observable, oldValue, newValue) -> playing.setSelected(newValue));
        playing.setOnAction(event -> {
            // The box shows what the server says, which may refuse a seat.
            boolean play = playing.isSelected();
            playing.setSelected(viewModel.playingProperty().get());
            viewModel.setPlaying(play);
        });
        takeSeat.setOnAction(event -> viewModel.takeSeat(seats.getSelectionModel().getSelectedItem()));
        HBox row = new HBox(8, playing, gap(), takeSeat);
        row.setAlignment(Pos.CENTER_LEFT);
        return new VBox(8, seatsHeading, seats, withoutSeat, row);
    }

    /**
     * Shows the lobby of the connected client on the lobby page.
     *
     * @param lobby the lobby
     */
    private void bindLobby(ServerViewModel lobby) {
        extraSeats.getValueFactory().setValue(0);
        computerRailroads.getValueFactory().setValue(0);
        seats.setItems(lobby.seats());
        seats.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Seat seat, boolean empty) {
                super.updateItem(seat, empty);
                setText(empty || seat == null ? null : SeatLabels.of(seat, lobby.hostNameProperty().get()));
            }
        });
        lobby.hostNameProperty().addListener((observable, oldValue, newValue) -> seats.refresh());
        seatsHeading.textProperty().bind(Bindings.createStringBinding(() -> switch (lobby.phaseProperty().get()) {
            case ROSTER -> Messages.text("launcher.players");
            case PREPARED -> Messages.text("launcher.players.prepared", lobby.preparedGameProperty().get());
            case RUNNING -> Messages.text("launcher.players.running");
        }, lobby.phaseProperty(), lobby.preparedGameProperty()));
        withoutSeat.textProperty().bind(Bindings.createStringBinding(() -> lobby.usersWithoutSeat().isEmpty() ? ""
                        : Messages.text("launcher.without_seat", String.join(", ", lobby.usersWithoutSeat().stream()
                        .map(user -> SeatLabels.user(user, lobby.hostNameProperty().get())).toList())),
                lobby.usersWithoutSeat(), lobby.hostNameProperty()));
        takeSeat.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            Seat selected = seats.getSelectionModel().getSelectedItem();
            return selected == null || !selected.isOpen() || lobby.phaseProperty().get() == Phase.ROSTER;
        }, seats.getSelectionModel().selectedItemProperty(), lobby.phaseProperty(), lobby.seats()));
    }

    // ---- Helpers ----

    /**
     * Shows a control only while the user is the host.
     *
     * @param node the control
     */
    private void showToHostOnly(Node node) {
        node.visibleProperty().bind(viewModel.lobbyHostProperty());
        node.managedProperty().bind(viewModel.lobbyHostProperty());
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
     * Creates an empty space that takes what is left in its row or column.
     *
     * @return the space
     */
    private static Region gap() {
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        VBox.setVgrow(gap, Priority.ALWAYS);
        return gap;
    }

    /**
     * What the application is started with.
     *
     * @param program what the user can read about the program
     * @param launcher creates the launcher's view model
     * @param onStarted runs after the launcher is shown
     * @param onStopped runs when JavaFX shuts down
     */
    private record LaunchRequest(ProgramInfo program, Supplier<LauncherViewModel> launcher, Runnable onStarted,
                                 Runnable onStopped) {}
}
