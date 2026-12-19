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

import freerails.client.service.construction.BuildMode;
import freerails.client.view.game.Shortcuts.Command;
import freerails.client.viewmodel.game.BuildPanelViewModel;
import freerails.client.service.game.TrackChoice;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.materialdesign2.MaterialDesignB;
import org.kordamp.ikonli.materialdesign2.MaterialDesignE;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The build tab: the build modes, the track type selectors, and the buttons that build trains,
 * engine shops, and industries. It binds to the {@link BuildPanelViewModel} of the current game.
 */
final class BuildPanel {

    private final ToggleGroup modeGroup = new ToggleGroup();
    private final Map<BuildMode, ToggleButton> modeButtons = new EnumMap<>(BuildMode.class);
    private final ComboBox<TrackChoice> trackSelector = selector();
    private final ComboBox<TrackChoice> bridgeSelector = selector();
    private final ComboBox<TrackChoice> tunnelSelector = selector();
    private final ComboBox<TrackChoice> stationSelector = selector();
    private final ChangeListener<BuildMode> modeListener = (observable, oldValue, newValue) -> showMode(newValue);
    private final VBox content;
    private BuildPanelViewModel viewModel;

    /**
     * Creates the build tab.
     *
     * @param buildTrain opens the build train dialog
     * @param buildEngineShop opens the build engine shop dialog
     * @param buildIndustry opens the build industry dialog
     */
    BuildPanel(Runnable buildTrain, Runnable buildEngineShop, Runnable buildIndustry) {
        HBox modes = new HBox(4,
                // The icon font has no track, so the track modes have icons of our own.
                modeButton(BuildMode.BUILD_TRACK, Icons.drawn("build_track", Icons.BUTTON_SIZE), "Build track",
                        Command.BUILD_TRACK),
                modeButton(BuildMode.UPGRADE_TRACK, Icons.drawn("upgrade_track", Icons.BUTTON_SIZE),
                        "Upgrade track", Command.UPGRADE_TRACK),
                modeButton(BuildMode.BUILD_STATION, Icons.drawn("build_station", Icons.BUTTON_SIZE),
                        "Build a station", Command.BUILD_STATION),
                modeButton(BuildMode.REMOVE_TRACK, Icons.icon(MaterialDesignB.BULLDOZER, Icons.BUTTON_SIZE),
                        "Remove track", Command.REMOVE_TRACK),
                modeButton(BuildMode.INSPECT, Icons.icon(MaterialDesignE.EYE_OUTLINE, Icons.BUTTON_SIZE),
                        "Inspect the map without building", Command.INSPECT));
        modeButtons.get(BuildMode.BUILD_TRACK).setSelected(true);
        stationSelector.setPromptText("Select station type");
        content = new VBox(8, new Label("Map action"), modes,
                new Label("Track type"), trackSelector,
                new Label("Bridge type"), bridgeSelector,
                new Label("Tunnel type"), tunnelSelector,
                new Label("Station type"), stationSelector,
                new Label("Drag across the map to build, upgrade, or remove track. "
                        + "Choose a station type, then click a tile to build a station."),
                actionButton("Build train...", Command.BUILD_TRAIN, "Choose a train to build at a station.", buildTrain),
                actionButton("Build engine shop...", Command.BUILD_ENGINE_SHOP,
                        "Choose a station at which to build an engine shop.", buildEngineShop),
                actionButton("Build industry...", Command.BUILD_INDUSTRY,
                        "Choose an industry to build on the cursor tile.", buildIndustry));
        content.setPadding(new Insets(8));
    }

    /**
     * Returns the content of the tab.
     *
     * @return the content
     */
    Node content() {
        return content;
    }

    /**
     * Binds the tab to the build panel of a new game.
     *
     * @param newViewModel the build panel
     */
    void bind(BuildPanelViewModel newViewModel) {
        if (viewModel != null) {
            viewModel.buildModeProperty().removeListener(modeListener);
            trackSelector.valueProperty().unbindBidirectional(viewModel.selectedTrackProperty());
            bridgeSelector.valueProperty().unbindBidirectional(viewModel.selectedBridgeProperty());
            tunnelSelector.valueProperty().unbindBidirectional(viewModel.selectedTunnelProperty());
            stationSelector.valueProperty().unbindBidirectional(viewModel.selectedStationProperty());
        }
        viewModel = newViewModel;
        bindSelector(trackSelector, newViewModel.trackTypes(), newViewModel);
        bindSelector(bridgeSelector, newViewModel.bridgeTypes(), newViewModel);
        bindSelector(tunnelSelector, newViewModel.tunnelTypes(), newViewModel);
        stationSelector.setItems(newViewModel.stationTypes());
        trackSelector.valueProperty().bindBidirectional(newViewModel.selectedTrackProperty());
        bridgeSelector.valueProperty().bindBidirectional(newViewModel.selectedBridgeProperty());
        tunnelSelector.valueProperty().bindBidirectional(newViewModel.selectedTunnelProperty());
        stationSelector.valueProperty().bindBidirectional(newViewModel.selectedStationProperty());
        stationSelector.disableProperty().bind(newViewModel.stationTypesDisabledBinding());
        newViewModel.buildModeProperty().addListener(modeListener);
        showMode(newViewModel.buildModeProperty().get());
    }

    /**
     * Selects a build mode.
     *
     * @param mode the mode
     */
    void selectMode(BuildMode mode) {
        if (viewModel != null) {
            viewModel.buildModeProperty().set(mode);
        }
        showMode(mode);
    }

    /**
     * Shows the items of a track selector and disables it in the modes that build no track.
     *
     * @param selector the selector
     * @param items the track types
     * @param newViewModel the build panel
     */
    private static void bindSelector(ComboBox<TrackChoice> selector, javafx.collections.ObservableList<TrackChoice> items,
                                     BuildPanelViewModel newViewModel) {
        selector.setItems(items);
        selector.disableProperty().bind(newViewModel.trackTypesDisabledBinding());
    }

    /**
     * Selects the button of a build mode.
     *
     * @param mode the mode
     */
    private void showMode(BuildMode mode) {
        ToggleButton button = modeButtons.get(mode);
        if (button != null) {
            button.setSelected(true);
        }
    }

    /**
     * Creates the icon-only toggle of a build mode.
     *
     * @param mode the mode
     * @param icon the icon
     * @param description what the mode does
     * @param command the command that selects the mode
     * @return the button
     */
    private ToggleButton modeButton(BuildMode mode, Node icon, String description, Command command) {
        String tooltipText = Shortcuts.withKey(description, command);
        ToggleButton button = new ToggleButton();
        button.setGraphic(icon);
        button.setTooltip(new Tooltip(tooltipText));
        button.setAccessibleText(tooltipText);
        button.setToggleGroup(modeGroup);
        button.setMinSize(36, 36);
        button.setPrefSize(36, 36);
        button.setOnAction(event -> selectMode(mode));
        modeButtons.put(mode, button);
        return button;
    }

    /**
     * Creates a full-width button whose text names its shortcut.
     *
     * @param text the text
     * @param command the command the button runs
     * @param tooltipText what the button does
     * @param action the action
     * @return the button
     */
    private static Button actionButton(String text, Command command, String tooltipText, Runnable action) {
        Button button = new Button(Shortcuts.withKey(text, command));
        button.setMaxWidth(Double.MAX_VALUE);
        button.setTooltip(new Tooltip(tooltipText));
        button.setOnAction(event -> action.run());
        return button;
    }

    /**
     * Creates a selector that shows track types by name.
     *
     * @return the selector
     */
    private static ComboBox<TrackChoice> selector() {
        ComboBox<TrackChoice> selector = new ComboBox<>(FXCollections.observableArrayList(List.of()));
        selector.setCellFactory(list -> trackCell());
        selector.setButtonCell(trackCell());
        return selector;
    }

    /**
     * Creates a cell that shows a track type's name.
     *
     * @return the cell
     */
    private static ListCell<TrackChoice> trackCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(TrackChoice type, boolean empty) {
                super.updateItem(type, empty);
                setText(empty || type == null ? null : type.name());
            }
        };
    }
}
