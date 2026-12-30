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

import freerails.client.i18n.Messages;
import freerails.client.service.construction.BuildMode;
import freerails.client.view.AppIcon;
import freerails.client.view.dialog.AboutDialog;
import freerails.client.view.dialog.BuildTrainDialog;
import freerails.client.view.dialog.ConstructionDialogs;
import freerails.client.view.dialog.GameFileDialogs;
import freerails.client.view.dialog.LoadGameDialog;
import freerails.client.view.dialog.RenameRailroadDialog;
import freerails.client.view.game.Shortcuts.Command;
import freerails.client.view.map.MapView;
import freerails.client.viewmodel.ProgramInfo;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.game.GameViewModel.StatusMessage;
import freerails.client.viewmodel.game.GameViewModelSet;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The game window: the menus, the detailed map, the side panel, and the status bar. It binds to
 * the {@link GameViewModel} and rebuilds the map and side panel bindings for each new game.
 */
public final class GameWindow {

    private final Stage stage = new Stage();
    private final GameViewModel game;
    private final Label dateLabel = new Label();
    private final Label cashLabel = new Label();
    private final Timeline diagnosticsRefresh;
    private final Label statusLabel = new Label();
    private final VBox mapHolder = new VBox();
    private final BuildPanel buildPanel;
    private final SidePanel sidePanel;
    private final ZoomControls zoomControls = new ZoomControls();
    private MapView mapView;
    private ServerConsole serverConsole;
    private boolean closing;

    /**
     * Creates the game window on the JavaFX application thread.
     *
     * @param game the game the window shows
     * @param program what the user can read about the program
     * @param browser shows the page with an address in the system browser
     */
    public GameWindow(GameViewModel game, ProgramInfo program, Consumer<String> browser) {
        this.game = Objects.requireNonNull(game, "game");
        Objects.requireNonNull(program, "program");
        Objects.requireNonNull(browser, "browser");
        buildPanel = new BuildPanel(this::showBuildTrain, this::showBuildEngineShop, this::showBuildIndustry);
        sidePanel = new SidePanel(buildPanel, this::showTrainReport);
        Map<Command, Runnable> actions = commandActions();

        BorderPane root = new BorderPane();
        root.setTop(GameMenus.create(game, actions, this::showRenameRailroad, this::showServerConsole,
                () -> game.openManual(browser), () -> AboutDialog.show(stage, program, browser)));
        root.setCenter(gameplayLayout());

        statusLabel.setMaxWidth(Double.MAX_VALUE);
        statusLabel.setWrapText(true);
        statusLabel.setStyle("-fx-text-fill: #8b0000;");
        // The message grows and so keeps the cash at the right border.
        HBox status = new HBox(18, dateLabel, new SpeedControls(game).content(), zoomControls.content(),
                statusLabel, diagnosticsLabel(), cashLabel);
        status.setAlignment(Pos.CENTER_LEFT);
        status.setPadding(new Insets(5, 8, 5, 8));
        HBox.setHgrow(statusLabel, Priority.ALWAYS);

        BorderPane shell = new BorderPane(root);
        shell.setBottom(status);
        AppIcon.addTo(stage);
        stage.titleProperty().bind(game.titleProperty());
        Scene scene = new Scene(shell, 1100, 750);
        installShortcuts(scene, actions);
        Supplier<Node> worldView = () -> mapView == null ? null : mapView.getMainView();
        FocusCycle.install(scene, worldView, sidePanel::selectedContent);
        // Clicking the build tab must not interrupt building track with the keyboard.
        FocusCycle.returnAfterClick(buildPanel.content(), worldView);
        stage.setScene(scene);
        // The size of the window, also the one it gets when the user leaves full screen.
        var availableBounds = Screen.getPrimary().getVisualBounds();
        double width = availableBounds.getWidth() * 0.9;
        double height = availableBounds.getHeight() * 0.9;
        stage.setMinWidth(Math.min(930, width));
        stage.setMinHeight(Math.min(560, height));
        stage.setWidth(width);
        stage.setHeight(height);
        stage.setX(availableBounds.getMinX() + (availableBounds.getWidth() - width) / 2);
        stage.setY(availableBounds.getMinY() + (availableBounds.getHeight() - height) / 2);
        diagnosticsRefresh = new Timeline(new KeyFrame(Duration.seconds(1), event -> game.diagnostics().refresh()));
        diagnosticsRefresh.setCycleCount(Timeline.INDEFINITE);
        diagnosticsRefresh.play();
        followFullScreen();
        stage.setOnCloseRequest(event -> {
            event.consume();
            confirmExit();
        });

        game.statusMessageProperty().addListener((observable, oldValue, newValue) -> showStatus(newValue));
        showStatus(game.statusMessageProperty().get());
        game.viewModelsProperty().addListener((observable, oldValue, newValue) -> showGame(newValue));
        if (game.viewModelsProperty().get() != null) {
            showGame(game.viewModelsProperty().get());
        }
    }

    /**
     * Creates the label of the diagnostics, which takes no room while they are not shown.
     *
     * @return the label
     */
    private Label diagnosticsLabel() {
        Label label = new Label();
        label.textProperty().bind(game.diagnostics().textProperty());
        label.visibleProperty().bind(game.gameOptions().showDiagnosticsProperty());
        label.managedProperty().bind(label.visibleProperty());
        label.setMinWidth(Region.USE_PREF_SIZE);
        Tooltip tooltip = new Tooltip();
        tooltip.textProperty().bind(game.diagnostics().detailsProperty());
        label.setTooltip(tooltip);
        return label;
    }

    /**
     * Keeps the window and the full-screen option in step. The operating system may change the mode,
     * too; what happens while the window closes is not the user's choice.
     */
    private void followFullScreen() {
        BooleanProperty option = game.gameOptions().fullScreenProperty();
        // Esc cancels the track preview on the map, so it must not leave full screen.
        stage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH);
        stage.setFullScreenExitHint("");
        stage.setFullScreen(option.get());
        option.addListener((observable, oldValue, newValue) -> stage.setFullScreen(newValue));
        stage.fullScreenProperty().addListener((observable, oldValue, newValue) -> {
            if (stage.isShowing() && !closing) {
                option.set(newValue);
            }
        });
    }

    /** Shows the server console, where the user joins or leaves the game and the host manages seats. */
    private void showServerConsole() {
        if (serverConsole == null) {
            serverConsole = new ServerConsole(stage, game.server());
        }
        serverConsole.show();
    }

    /**
     * Shows the window.
     */
    public void show() {
        stage.show();
        stage.toFront();
    }

    /**
     * Binds the map and the side panel to a new game.
     *
     * @param viewModels the view models of the game
     */
    private void showGame(GameViewModelSet viewModels) {
        if (mapView != null) {
            mapView.close();
        }
        if (viewModels == null) {
            mapView = null;
            mapHolder.getChildren().clear();
            sidePanel.unbind();
            zoomControls.unbind();
            dateLabel.textProperty().unbind();
            dateLabel.setText("");
            cashLabel.textProperty().unbind();
            cashLabel.setText("");
            return;
        }
        viewModels.setTrainReportHandler(this::showTrainReport);
        mapView = new MapView(viewModels.map(), game.gameOptions());
        mapHolder.getChildren().setAll(mapView.getMainView());
        sidePanel.bind(viewModels, mapView.getOverviewView());
        zoomControls.bind(viewModels.map().zoomProperty(), mapView::zoomAtCenter);
        // Tab starts its cycle from the world view.
        mapView.getMainView().requestFocus();
        dateLabel.textProperty().bind(viewModels.statusBar().dateProperty());
        cashLabel.textProperty().bind(viewModels.statusBar().cashProperty());
    }

    /**
     * Shows a message in the status bar; a message with a duration is cleared after it, unless
     * another message replaced it by then.
     *
     * @param message the message
     */
    private void showStatus(StatusMessage message) {
        statusLabel.setText(message.text());
        if (message.duration() != null) {
            PauseTransition pause = new PauseTransition(Duration.millis(message.duration().toMillis()));
            pause.setOnFinished(event -> {
                if (game.statusMessageProperty().get() == message) {
                    statusLabel.setText("");
                }
            });
            pause.play();
        }
    }

    /**
     * Creates the layout of the map and the side panel.
     *
     * @return the layout
     */
    private HBox gameplayLayout() {
        mapHolder.setMinSize(400, 300);
        VBox.setVgrow(mapHolder, Priority.ALWAYS);
        HBox.setHgrow(mapHolder, Priority.ALWAYS);
        VBox leftSide = new VBox(mapHolder);
        leftSide.setPadding(new Insets(8, 0, 8, 8));
        HBox layout = new HBox(leftSide, sidePanel.content());
        HBox.setHgrow(leftSide, Priority.ALWAYS);
        return layout;
    }

    /**
     * Installs the window-wide shortcuts of {@link Shortcuts}.
     *
     * @param scene the scene
     * @param actions the action of each command
     * @throws IllegalStateException if a command of the table has no action
     */
    private static void installShortcuts(Scene scene, Map<Command, Runnable> actions) {
        for (Shortcuts.Shortcut shortcut : Shortcuts.SHORTCUTS) {
            Runnable action = actions.get(shortcut.command());
            if (action == null) {
                throw new IllegalStateException("No action for " + shortcut.command());
            }
            scene.getAccelerators().put(shortcut.keys(), action);
        }
    }

    /**
     * Returns the action of every command.
     *
     * @return the actions by command
     */
    private Map<Command, Runnable> commandActions() {
        Map<Command, Runnable> actions = new EnumMap<>(Command.class);
        actions.put(Command.CONTROLS, this::showControls);
        actions.put(Command.TERRAIN_INFO, () -> sidePanel.show(Command.TERRAIN_INFO));
        actions.put(Command.CARGO_CHART, this::showCargoChart);
        actions.put(Command.STATION_INFO, () -> sidePanel.show(Command.STATION_INFO));
        actions.put(Command.TRAIN_LIST, () -> sidePanel.show(Command.TRAIN_LIST));
        actions.put(Command.TRAIN_REPORT, this::showTrainReport);
        actions.put(Command.BUILD_TRACK, () -> selectBuildMode(BuildMode.BUILD_TRACK));
        actions.put(Command.UPGRADE_TRACK, () -> selectBuildMode(BuildMode.UPGRADE_TRACK));
        actions.put(Command.BUILD_STATION, () -> selectBuildMode(BuildMode.BUILD_STATION));
        actions.put(Command.REMOVE_TRACK, () -> selectBuildMode(BuildMode.REMOVE_TRACK));
        actions.put(Command.INSPECT, () -> selectBuildMode(BuildMode.INSPECT));
        actions.put(Command.BUILD_INDUSTRY, this::showBuildIndustry);
        actions.put(Command.BUILD_TRAIN, this::showBuildTrain);
        actions.put(Command.BUILD_ENGINE_SHOP, this::showBuildEngineShop);
        actions.put(Command.BROKER, () -> sidePanel.show(Command.BROKER));
        actions.put(Command.REPORTS, () -> sidePanel.show(Command.REPORTS));
        actions.put(Command.NEW_GAME, () -> GameFileDialogs.showNewGame(stage, game.files()));
        actions.put(Command.SAVE_GAME, () -> GameFileDialogs.showSaveGame(stage, game.files(), game.playerName()));
        actions.put(Command.LOAD_GAME, () -> LoadGameDialog.show(stage, game.files()));
        BooleanProperty fullScreen = game.gameOptions().fullScreenProperty();
        actions.put(Command.FULL_SCREEN, () -> fullScreen.set(!fullScreen.get()));
        actions.put(Command.PAUSE, game::togglePause);
        actions.put(Command.EXIT_GAME, this::confirmExit);
        return actions;
    }

    /**
     * Runs an action on the current game, if there is one.
     *
     * @param action the action
     */
    private void withViewModels(Consumer<GameViewModelSet> action) {
        GameViewModelSet viewModels = game.viewModelsProperty().get();
        if (viewModels != null) {
            action.accept(viewModels);
        }
    }

    /**
     * Opens the build train dialog.
     */
    private void showBuildTrain() {
        withViewModels(viewModels -> BuildTrainDialog.show(stage, viewModels.buildTrain()));
    }

    /**
     * Opens the dialog that renames the player's railroad.
     */
    private void showRenameRailroad() {
        withViewModels(viewModels -> RenameRailroadDialog.show(stage, viewModels.railroadName()));
    }

    /**
     * Opens the cargo chart.
     */
    private void showCargoChart() {
        withViewModels(viewModels -> CargoChartDialog.show(stage, viewModels.cargoChart(), sidePanel.consistView()));
    }

    /**
     * Opens the build engine shop dialog.
     */
    private void showBuildEngineShop() {
        withViewModels(viewModels -> ConstructionDialogs.showBuildEngineShop(stage, viewModels.constructionDialogs()));
    }

    /**
     * Opens the build industry dialog for the cursor tile.
     */
    private void showBuildIndustry() {
        withViewModels(viewModels -> ConstructionDialogs.showBuildIndustry(stage, viewModels.constructionDialogs()));
    }

    /**
     * Opens the report of the selected train.
     */
    private void showTrainReport() {
        game.showTrainReport(report -> TrainReportDialog.show(stage, report, sidePanel.consistView(),
                () -> sidePanel.show(Command.TRAIN_LIST)));
    }

    /**
     * Shows the build tab and selects a build mode.
     *
     * @param mode the mode
     */
    private void selectBuildMode(BuildMode mode) {
        sidePanel.show(Command.BUILD_TRACK);
        buildPanel.selectMode(mode);
    }

    /**
     * Shows the keyboard reference.
     */
    private void showControls() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(stage);
        alert.setTitle(Messages.text("controls.title"));
        alert.setHeaderText(Messages.text("controls.header"));
        TextArea text = new TextArea(Shortcuts.reference());
        text.setEditable(false);
        text.setStyle("-fx-font-family: monospace;");
        text.setPrefSize(520, 440);
        alert.getDialogPane().setContent(text);
        alert.showAndWait();
    }

    /**
     * Asks before closing the game.
     */
    private void confirmExit() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, Messages.text("exit.question"), ButtonType.YES,
                ButtonType.NO);
        alert.initOwner(stage);
        alert.setTitle(Messages.text("exit.title"));
        alert.setHeaderText(Messages.text("exit.header"));
        alert.showAndWait().filter(button -> button == ButtonType.YES).ifPresent(button -> {
            closing = true;
            stage.setOnCloseRequest(null);
            closeGame();
            stage.close();
        });
    }

    /**
     * Closes the map view, then stops the game, and ends the application.
     */
    private void closeGame() {
        diagnosticsRefresh.stop();
        if (mapView != null) {
            mapView.close();
        }
        game.stop();
        Platform.exit();
    }
}
