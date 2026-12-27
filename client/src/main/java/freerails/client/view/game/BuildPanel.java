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
import freerails.client.view.game.Shortcuts.Command;
import freerails.client.viewmodel.game.BuildPanelViewModel;
import freerails.client.service.game.TrackChoice;
import freerails.client.viewmodel.game.ChoiceLabels;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.materialdesign2.MaterialDesignB;
import org.kordamp.ikonli.materialdesign2.MaterialDesignE;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * The build tab: the build modes, the rows of track, bridge, tunnel, and station types, and the
 * buttons that build trains, engine shops, and industries. It binds to the
 * {@link BuildPanelViewModel} of the current game.
 */
final class BuildPanel {

    private static final double BUTTON_EXTENT = 36;

    private final ToggleGroup modeGroup = new ToggleGroup();
    private final Map<BuildMode, ToggleButton> modeButtons = new EnumMap<>(BuildMode.class);
    private final TypeRow trackRow = new TypeRow(Messages.text("build.track_type"), null, null);
    private final TypeRow bridgeRow = new TypeRow(Messages.text("build.bridge_type"), "no_bridges",
            Messages.text("build.no_bridges"));
    private final TypeRow tunnelRow = new TypeRow(Messages.text("build.tunnel_type"), "no_tunnels",
            Messages.text("build.no_tunnels"));
    private final TypeRow stationRow = new TypeRow(Messages.text("build.station_type"), null, null);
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
                modeButton(BuildMode.BUILD_TRACK, Icons.drawn("build_track", Icons.BUTTON_SIZE),
                        Messages.text("build.mode.track"),
                        Command.BUILD_TRACK),
                modeButton(BuildMode.UPGRADE_TRACK, Icons.drawn("upgrade_track", Icons.BUTTON_SIZE),
                        Messages.text("build.mode.upgrade"), Command.UPGRADE_TRACK),
                modeButton(BuildMode.BUILD_STATION, Icons.drawn("build_station", Icons.BUTTON_SIZE),
                        Messages.text("build.mode.station"), Command.BUILD_STATION),
                modeButton(BuildMode.REMOVE_TRACK, Icons.icon(MaterialDesignB.BULLDOZER, Icons.BUTTON_SIZE),
                        Messages.text("build.mode.remove"), Command.REMOVE_TRACK),
                modeButton(BuildMode.INSPECT, Icons.icon(MaterialDesignE.EYE_OUTLINE, Icons.BUTTON_SIZE),
                        Messages.text("build.mode.inspect"), Command.INSPECT));
        modeButtons.get(BuildMode.BUILD_TRACK).setSelected(true);
        Label help = new Label(Messages.text("build.help"));
        help.setWrapText(true);
        content = new VBox(8, new Label(Messages.text("build.map_action")), modes,
                trackRow.content(), bridgeRow.content(), tunnelRow.content(), stationRow.content(),
                help,
                actionButton(Messages.text("build.train"), Command.BUILD_TRAIN, Messages.text("build.train.hint"),
                        buildTrain),
                actionButton(Messages.text("build.engine_shop"), Command.BUILD_ENGINE_SHOP,
                        Messages.text("build.engine_shop.hint"), buildEngineShop),
                actionButton(Messages.text("build.industry"), Command.BUILD_INDUSTRY,
                        Messages.text("build.industry.hint"), buildIndustry));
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
        }
        viewModel = newViewModel;
        trackRow.bind(newViewModel.trackTypes(), newViewModel.selectedTrackProperty(),
                newViewModel.trackTypesShownBinding());
        bridgeRow.bind(newViewModel.bridgeTypes(), newViewModel.selectedBridgeProperty(),
                newViewModel.trackTypesShownBinding());
        tunnelRow.bind(newViewModel.tunnelTypes(), newViewModel.selectedTunnelProperty(),
                newViewModel.tunnelTypesShownBinding());
        stationRow.bind(newViewModel.stationTypes(), newViewModel.selectedStationProperty(),
                newViewModel.stationTypesShownBinding());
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
        ToggleButton button = iconButton(icon, tooltipText);
        button.setToggleGroup(modeGroup);
        button.setOnAction(event -> selectMode(mode));
        modeButtons.put(mode, button);
        return button;
    }

    /**
     * Creates an icon-only toggle button that names what it does in its tooltip.
     *
     * @param icon the icon
     * @param tooltipText what the button does
     * @return the button
     */
    private static ToggleButton iconButton(Node icon, String tooltipText) {
        ToggleButton button = new ToggleButton();
        button.setGraphic(icon);
        button.setTooltip(new Tooltip(tooltipText));
        button.setAccessibleText(tooltipText);
        button.setMinSize(BUTTON_EXTENT, BUTTON_EXTENT);
        button.setPrefSize(BUTTON_EXTENT, BUTTON_EXTENT);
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
     * A labelled row of icon buttons, one for each track type of a category, and optionally a
     * last button that chooses none. The selected button follows the selected type of the view
     * model, and the row is shown only in the build modes that use it.
     */
    private static final class TypeRow {

        private final ToggleGroup group = new ToggleGroup();
        private final HBox buttons = new HBox(4);
        private final VBox content;
        private final String noneIcon;
        private final String noneText;
        private final ChangeListener<TrackChoice> selectionListener =
                (observable, oldValue, newValue) -> showSelection(newValue);
        private final ListChangeListener<TrackChoice> typesListener = change -> rebuild();
        private ObservableList<TrackChoice> types;
        private ObjectProperty<TrackChoice> selection;

        /**
         * Creates an empty row.
         *
         * @param title the label above the buttons
         * @param noneIcon the icon of the button that chooses none, or {@code null} for no such
         *     button
         * @param noneText the tooltip of the button that chooses none
         */
        TypeRow(String title, String noneIcon, String noneText) {
            this.noneIcon = noneIcon;
            this.noneText = noneText;
            content = new VBox(4, new Label(title), buttons);
        }

        /**
         * Returns the label and the buttons.
         *
         * @return the content
         */
        Node content() {
            return content;
        }

        /**
         * Binds the row to the types and the selected type of a new game.
         *
         * @param newTypes the types
         * @param newSelection the selected type
         * @param shown whether the build mode uses the row
         */
        void bind(ObservableList<TrackChoice> newTypes, ObjectProperty<TrackChoice> newSelection,
                  BooleanBinding shown) {
            if (types != null) {
                types.removeListener(typesListener);
                selection.removeListener(selectionListener);
            }
            types = newTypes;
            selection = newSelection;
            types.addListener(typesListener);
            selection.addListener(selectionListener);
            content.visibleProperty().bind(shown);
            content.managedProperty().bind(shown);
            rebuild();
        }

        /**
         * Creates a button for each type, and the button that chooses none.
         */
        private void rebuild() {
            group.getToggles().clear();
            buttons.getChildren().clear();
            for (TrackChoice type : types) {
                addButton(Icons.drawn(type.name().replace(' ', '_'), Icons.BUTTON_SIZE), ChoiceLabels.of(type),
                        type);
            }
            if (noneIcon != null) {
                addButton(Icons.drawn(noneIcon, Icons.BUTTON_SIZE), noneText, null);
            }
            showSelection(selection.get());
        }

        /**
         * Adds a button that selects a type.
         *
         * @param icon the icon
         * @param tooltipText the name of the type
         * @param type the type, or {@code null} for none
         */
        private void addButton(Node icon, String tooltipText, TrackChoice type) {
            ToggleButton button = iconButton(icon, tooltipText);
            button.setUserData(type);
            button.setToggleGroup(group);
            button.setFocusTraversable(false);
            button.setOnAction(event -> {
                // Clicking the selected button keeps it selected, so the row never has none.
                button.setSelected(true);
                selection.set(type);
            });
            buttons.getChildren().add(button);
        }

        /**
         * Selects the button of a type.
         *
         * @param type the type, or {@code null} for none
         */
        private void showSelection(TrackChoice type) {
            for (Toggle toggle : group.getToggles()) {
                toggle.setSelected(Objects.equals(toggle.getUserData(), type));
            }
        }
    }
}
