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

import freerails.client.service.audio.SoundService;
import freerails.client.service.host.HostServices;
import freerails.client.settings.ClientSettings;
import freerails.client.view.FxUiExecutor;
import freerails.client.view.game.GameWindow;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.game.LobbyViewModel;
import freerails.client.viewmodel.launcher.LaunchMode;
import freerails.client.viewmodel.launcher.LauncherViewModel;
import freerails.client.viewmodel.launcher.LauncherViewModel.MessageKind;
import freerails.client.viewmodel.launcher.LauncherViewModel.Step;
import freerails.network.message.SetSeatsCommandToClient.Seat;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The launcher window: its pages are bound to the {@link LauncherViewModel}. It opens the game
 * window once the game of the connected client begins and closes when the launcher is done.
 */
public final class LauncherWizard extends Application {

    private static LaunchRequest launchRequest;

    private final StackPane pageContainer = new StackPane();
    private final Label statusLabel = new Label();
    private final Button backButton = new Button();
    private final Button nextButton = new Button();
    private final ToggleGroup gameTypeGroup = new ToggleGroup();
    private final RadioButton startNetworkButton = new RadioButton("Start a network game");
    private final RadioButton joinNetworkButton = new RadioButton("Join a network game");
    private final RadioButton serverOnlyButton = new RadioButton("Server only");
    private final ListView<String> users = new ListView<>();
    private final ListView<Seat> seats = new ListView<>();
    private final Button takeSeat = new Button("Take seat");
    private final Label seatsHeading = new Label();
    private Stage stage;
    private LauncherViewModel viewModel;
    private Map<Step, Node> pages;
    private GameWindow gameWindow;

    /** Creates the application; JavaFX calls it. */
    public LauncherWizard() {}

    /**
     * Starts JavaFX with the launcher's services, role, settings, and lifecycle callbacks.
     *
     * @param services the operations of the local server, or {@code null} for a client-only role
     * @param forcedMode the launch mode required by the role, or {@code null}
     * @param allowServerOnly whether the server-only mode is available
     * @param settings the user's settings the launcher starts with
     * @param settingsChanged receives the settings whenever the user changes them
     * @param onStarted runs after the launcher is shown
     * @param onStopped runs when the JavaFX application shuts down
     * @param soundService plays the sounds of the games
     */
    public static void launch(
            HostServices services,
            LaunchMode forcedMode,
            boolean allowServerOnly,
            ClientSettings settings,
            Consumer<ClientSettings> settingsChanged,
            Runnable onStarted,
            Runnable onStopped,
            SoundService soundService) {
        launchRequest = new LaunchRequest(
                services,
                forcedMode,
                allowServerOnly,
                Objects.requireNonNull(settings, "settings"),
                Objects.requireNonNull(settingsChanged, "settingsChanged"),
                Objects.requireNonNull(onStarted, "onStarted"),
                Objects.requireNonNull(onStopped, "onStopped"),
                Objects.requireNonNull(soundService, "soundService"));
        Application.launch(LauncherWizard.class);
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
        viewModel = new LauncherViewModel(request.services(), request.forcedMode(), request.allowServerOnly(),
                request.settings(), request.settingsChanged(),
                playerName -> new GameViewModel(playerName, request.soundService(), FxUiExecutor.INSTANCE),
                FxUiExecutor.INSTANCE);
        pages = Map.of(Step.GAME_TYPE, gameTypePage(), Step.MAP_SELECTION, mapSelectionPage(),
                Step.CLIENT_OPTIONS, clientOptionsPage(), Step.LOBBY, lobbyPage(),
                Step.CONNECTED_PLAYERS, connectedPlayersPage());
        bindNavigation();

        HBox navigation = new HBox(8, backButton, nextButton);
        navigation.setAlignment(Pos.CENTER_RIGHT);
        BorderPane root = new BorderPane();
        root.setTop(statusLabel);
        root.setCenter(pageContainer);
        root.setBottom(navigation);
        BorderPane.setMargin(statusLabel, new Insets(10, 12, 4, 12));
        BorderPane.setMargin(pageContainer, new Insets(8, 12, 8, 12));
        BorderPane.setMargin(navigation, new Insets(4, 12, 12, 12));

        stage.setTitle("Freerails Launcher");
        stage.setMinWidth(600);
        stage.setMinHeight(450);
        stage.setScene(new Scene(root, 700, 520));
        stage.show();
        Platform.runLater(() -> {
            stage.toFront();
            stage.requestFocus();
            nextButton.requestFocus();
        });
        request.onStarted().run();
    }

    /**
     * Stops the game, closes the sound service, and reports that the application stopped.
     */
    @Override
    public void stop() {
        if (viewModel != null) {
            viewModel.stop();
        }
        if (launchRequest != null) {
            launchRequest.soundService().close();
            launchRequest.onStopped().run();
        }
    }

    /**
     * Binds the status, the buttons, and the pages to the view model.
     */
    private void bindNavigation() {
        statusLabel.setWrapText(true);
        statusLabel.setMinHeight(26);
        statusLabel.setMaxWidth(Double.MAX_VALUE);
        statusLabel.textProperty().bind(viewModel.statusProperty());
        viewModel.statusKindProperty().addListener((observable, oldValue, newValue) -> styleStatus(newValue));
        styleStatus(viewModel.statusKindProperty().get());
        backButton.setText("Back...");
        backButton.setOnAction(event -> viewModel.back());
        backButton.disableProperty().bind(viewModel.backEnabledProperty().not());
        backButton.visibleProperty().bind(viewModel.backVisibleProperty());
        backButton.managedProperty().bind(viewModel.backVisibleProperty());
        nextButton.setOnAction(event -> viewModel.next());
        nextButton.textProperty().bind(viewModel.nextTextProperty());
        nextButton.disableProperty().bind(viewModel.nextEnabledProperty().not());
        pageContainer.disableProperty().bind(viewModel.busyProperty());
        viewModel.currentStepProperty().addListener((observable, oldValue, newValue) -> showStep(newValue));
        showStep(viewModel.currentStepProperty().get());
        viewModel.gameProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                gameWindow = new GameWindow(viewModel.fullScreenProperty().get(), newValue);
                bindLobby(newValue.lobby());
            }
        });
        viewModel.finishedProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue) {
                if (gameWindow != null) {
                    gameWindow.show();
                }
                stage.close();
            }
        });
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
     * Creates the page that chooses the launch mode.
     *
     * @return the page
     */
    private Node gameTypePage() {
        Map<LaunchMode, RadioButton> buttons = Map.of(LaunchMode.HOST_GAME, startNetworkButton,
                LaunchMode.JOIN_GAME, joinNetworkButton, LaunchMode.SERVER_ONLY, serverOnlyButton);
        buttons.forEach((mode, button) -> {
            button.setToggleGroup(gameTypeGroup);
            button.setUserData(mode);
            button.setDisable(!viewModel.isModeSelectable(mode));
        });
        serverOnlyButton.setVisible(viewModel.isServerOnlyOffered());
        serverOnlyButton.setManaged(viewModel.isServerOnlyOffered());
        buttons.get(viewModel.modeProperty().get()).setSelected(true);
        gameTypeGroup.selectedToggleProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                viewModel.modeProperty().set((LaunchMode) newValue.getUserData());
            }
        });
        VBox page = new VBox(12, new Label("Select Game Type"), startNetworkButton, joinNetworkButton, serverOnlyButton);
        page.setPadding(new Insets(16));
        page.setAlignment(Pos.TOP_LEFT);
        return page;
    }

    /**
     * Creates the lists of scenarios and saved games, bound to the view model.
     *
     * @return the lists side by side
     */
    private HBox mapChoice() {
        ListView<String> scenarioList = new ListView<>();
        ListView<String> saveGameList = new ListView<>();
        scenarioList.setPlaceholder(new Label("No scenarios are available."));
        saveGameList.setPlaceholder(new Label("No saved games are available."));
        bindList(scenarioList, viewModel.scenarios(), viewModel.selectedScenarioProperty());
        bindList(saveGameList, viewModel.savedGames(), viewModel.selectedSavedGameProperty());
        VBox newGame = titledList("New Game", scenarioList);
        VBox loadGame = titledList("Load game", saveGameList);
        HBox choices = new HBox(12, newGame, loadGame);
        choices.disableProperty().bind(viewModel.mapChoiceEnabledProperty().not());
        HBox.setHgrow(newGame, Priority.ALWAYS);
        HBox.setHgrow(loadGame, Priority.ALWAYS);
        return choices;
    }

    /**
     * Creates the page of the server-only role that chooses a scenario or saved game and the
     * server port.
     *
     * @return the page
     */
    private Node mapSelectionPage() {
        HBox choices = mapChoice();
        VBox page = new VBox(12, choices, serverPortRow());
        page.setPadding(new Insets(8));
        VBox.setVgrow(choices, Priority.ALWAYS);
        return page;
    }

    /**
     * Creates a row with a field for the port of the local server.
     *
     * @return the row
     */
    private HBox serverPortRow() {
        TextField serverPortField = new TextField();
        serverPortField.setPromptText("Port (0-65535)");
        serverPortField.textProperty().bindBidirectional(viewModel.serverPortProperty());
        HBox serverPort = new HBox(8, new Label("Server port:"), serverPortField);
        serverPort.setAlignment(Pos.CENTER_LEFT);
        return serverPort;
    }

    /**
     * Shows a list and keeps its selection and a property in step.
     *
     * @param list the list
     * @param items the items
     * @param selection the selected item
     */
    private static void bindList(ListView<String> list, ObservableList<String> items, StringProperty selection) {
        list.setItems(items);
        list.getSelectionModel().select(selection.get());
        list.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            // Replacing the items clears the selection; that is not a choice of the user.
            if (newValue != null || !items.contains(selection.get())) {
                selection.set(newValue);
            }
        });
        selection.addListener((observable, oldValue, newValue) -> {
            if (newValue == null) {
                list.getSelectionModel().clearSelection();
            } else {
                list.getSelectionModel().select(newValue);
            }
        });
    }

    /**
     * Creates the page with the player name, the local or remote server, and the screen mode.
     *
     * @return the page
     */
    private Node clientOptionsPage() {
        TextField playerNameField = new TextField();
        playerNameField.textProperty().bindBidirectional(viewModel.playerNameProperty());
        GridPane playerRow = new GridPane();
        playerRow.setHgap(8);
        playerRow.add(new Label("Player name:"), 0, 0);
        playerRow.add(playerNameField, 1, 0);
        GridPane.setHgrow(playerNameField, Priority.ALWAYS);
        PasswordField passwordField = new PasswordField();
        passwordField.textProperty().bindBidirectional(viewModel.passwordProperty());
        passwordField.setPromptText("Optional, protects your seat");
        playerRow.setVgap(8);
        playerRow.add(new Label("Password:"), 0, 1);
        playerRow.add(passwordField, 1, 1);

        HBox serverPort = serverPortRow();
        VBox localServerBox = titledBox("Local server", serverPort);
        localServerBox.visibleProperty().bind(viewModel.serverPortVisibleProperty());
        localServerBox.managedProperty().bind(viewModel.serverPortVisibleProperty());

        TextField remoteHostField = new TextField();
        TextField remotePortField = new TextField();
        remoteHostField.textProperty().bindBidirectional(viewModel.remoteHostProperty());
        remotePortField.textProperty().bindBidirectional(viewModel.remotePortProperty());
        GridPane remoteGrid = new GridPane();
        remoteGrid.setHgap(8);
        remoteGrid.setVgap(8);
        remoteGrid.add(new Label("Host name:"), 0, 0);
        remoteGrid.add(remoteHostField, 1, 0);
        remoteGrid.add(new Label("Port:"), 0, 1);
        remoteGrid.add(remotePortField, 1, 1);
        GridPane.setHgrow(remoteHostField, Priority.ALWAYS);
        VBox remoteServerBox = titledBox("Remote server address", remoteGrid);
        remoteServerBox.visibleProperty().bind(viewModel.remoteServerVisibleProperty());
        remoteServerBox.managedProperty().bind(viewModel.remoteServerVisibleProperty());

        ToggleGroup screenModeGroup = new ToggleGroup();
        RadioButton windowedButton = new RadioButton("Windowed");
        RadioButton fullScreenButton = new RadioButton("Full screen");
        windowedButton.setToggleGroup(screenModeGroup);
        fullScreenButton.setToggleGroup(screenModeGroup);
        fullScreenButton.selectedProperty().bindBidirectional(viewModel.fullScreenProperty());
        windowedButton.setSelected(!viewModel.fullScreenProperty().get());

        VBox page = new VBox(12, titledBox("Player Details", playerRow), localServerBox, remoteServerBox,
                titledBox("Screen Mode", new VBox(6, windowedButton, fullScreenButton)));
        page.setPadding(new Insets(8));
        return page;
    }

    /**
     * Creates the lobby page: the host's choice of a game, who is logged on, and the seats of a
     * prepared saved game.
     *
     * @return the page
     */
    private Node lobbyPage() {
        HBox choices = mapChoice();
        users.setPlaceholder(new Label("Nobody is logged on."));
        seats.setPlaceholder(new Label("The host has not chosen a saved game."));
        takeSeat.setOnAction(event -> viewModel.claimSeat(seats.getSelectionModel().getSelectedItem()));
        takeSeat.disableProperty().bind(seats.getSelectionModel().selectedItemProperty().isNull());
        VBox usersBox = titledList("Logged on", users);
        VBox seatsBox = new VBox(8, seatsHeading, seats, takeSeat);
        seatsHeading.setStyle("-fx-font-weight: bold;");
        VBox.setVgrow(seats, Priority.ALWAYS);
        HBox people = new HBox(12, usersBox, seatsBox);
        HBox.setHgrow(usersBox, Priority.ALWAYS);
        HBox.setHgrow(seatsBox, Priority.ALWAYS);
        VBox page = new VBox(12, choices, people);
        page.setPadding(new Insets(8));
        VBox.setVgrow(choices, Priority.ALWAYS);
        VBox.setVgrow(people, Priority.ALWAYS);
        return page;
    }

    /**
     * Shows the lobby of the connected client on the lobby page.
     *
     * @param lobby the lobby
     */
    private void bindLobby(LobbyViewModel lobby) {
        users.setItems(lobby.users());
        users.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                setText(empty || name == null ? null
                        : name.equalsIgnoreCase(Objects.requireNonNullElse(lobby.hostNameProperty().get(), ""))
                        ? name + " (host)" : name);
            }
        });
        lobby.hostNameProperty().addListener((observable, oldValue, newValue) -> users.refresh());
        seats.setItems(lobby.seats());
        seats.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Seat seat, boolean empty) {
                super.updateItem(seat, empty);
                setText(empty || seat == null ? null
                        : seat.playerName() + " — " + (seat.holder() == null ? "free" : seat.holder()));
            }
        });
        seatsHeading.textProperty().bind(Bindings.createStringBinding(() -> lobby.preparedGameProperty().get() == null
                ? "Seats" : "Seats of " + lobby.preparedGameProperty().get(), lobby.preparedGameProperty()));
    }

    /**
     * Creates the page of the server-only role with the players connected to the local server.
     *
     * @return the page
     */
    private Node connectedPlayersPage() {
        ListView<String> connectedPlayersList = new ListView<>();
        Label heading = new Label("Connected Players");
        heading.setStyle("-fx-font-weight: bold;");
        connectedPlayersList.setPlaceholder(new Label("No players are connected."));
        connectedPlayersList.setItems(viewModel.connectedPlayers());
        VBox page = new VBox(10, heading, connectedPlayersList);
        page.setPadding(new Insets(16));
        VBox.setVgrow(connectedPlayersList, Priority.ALWAYS);
        return page;
    }

    /**
     * Creates a titled list section.
     *
     * @param title the title
     * @param list the list
     * @return the section
     */
    private static VBox titledList(String title, ListView<?> list) {
        VBox section = titledBox(title, list);
        VBox.setVgrow(list, Priority.ALWAYS);
        return section;
    }

    /**
     * Creates a titled group.
     *
     * @param title the title
     * @param content the content
     * @return the group
     */
    private static VBox titledBox(String title, Node content) {
        Label heading = new Label(title);
        heading.setStyle("-fx-font-weight: bold;");
        VBox section = new VBox(8, heading, content);
        section.setPadding(new Insets(8));
        section.setStyle("-fx-border-color: derive(-fx-base, -25%); -fx-border-radius: 3;");
        return section;
    }

    /**
     * The launch configuration and lifecycle callbacks of the running application.
     *
     * @param services the operations of the local server, or {@code null}
     * @param forcedMode the launch mode required by the role, or {@code null}
     * @param allowServerOnly whether the server-only mode is available
     * @param settings the user's settings the launcher starts with
     * @param settingsChanged receives the settings whenever the user changes them
     * @param onStarted runs after the launcher is shown
     * @param onStopped runs when JavaFX shuts down
     * @param soundService plays the sounds of the games
     */
    private record LaunchRequest(
            HostServices services,
            LaunchMode forcedMode,
            boolean allowServerOnly,
            ClientSettings settings,
            Consumer<ClientSettings> settingsChanged,
            Runnable onStarted,
            Runnable onStopped,
            SoundService soundService) {}
}
