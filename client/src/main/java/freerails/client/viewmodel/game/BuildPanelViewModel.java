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
import freerails.client.service.construction.BuildMode;
import freerails.client.service.construction.ConstructionService;
import freerails.client.viewmodel.UiResults;
import freerails.client.service.game.TrackChoice;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The build tab: the build mode and the track, bridge, tunnel, and station types to build with.
 * Confined to the user interface thread.
 * <p>
 * Switching to the station mode selects the chosen station type for building; the type stays
 * selected after a station is built. No selected bridge or tunnel type ({@code null}) means
 * building no bridges or no tunnels.
 */
public final class BuildPanelViewModel {

    private final ConstructionService construction;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObjectProperty<BuildMode> buildMode = new SimpleObjectProperty<>(this, "buildMode", BuildMode.BUILD_TRACK);
    private final ObservableList<TrackChoice> trackTypes = FXCollections.observableArrayList();
    private final ObservableList<TrackChoice> bridgeTypes = FXCollections.observableArrayList();
    private final ObservableList<TrackChoice> tunnelTypes = FXCollections.observableArrayList();
    private final ObservableList<TrackChoice> stationTypes = FXCollections.observableArrayList();
    private final ObjectProperty<TrackChoice> selectedTrack = new SimpleObjectProperty<>(this, "selectedTrack");
    private final ObjectProperty<TrackChoice> selectedBridge = new SimpleObjectProperty<>(this, "selectedBridge");
    private final ObjectProperty<TrackChoice> selectedTunnel = new SimpleObjectProperty<>(this, "selectedTunnel");
    private final ObjectProperty<TrackChoice> selectedStation = new SimpleObjectProperty<>(this, "selectedStation");
    private final BooleanBinding trackTypesShown = Bindings.createBooleanBinding(
            () -> buildMode.get() == BuildMode.BUILD_TRACK || buildMode.get() == BuildMode.UPGRADE_TRACK, buildMode);
    private final BooleanBinding tunnelTypesShown = Bindings.createBooleanBinding(
            () -> buildMode.get() == BuildMode.BUILD_TRACK, buildMode);
    private final BooleanBinding stationTypesShown = Bindings.createBooleanBinding(
            () -> buildMode.get() == BuildMode.BUILD_STATION, buildMode);
    private boolean loading;
    /** The build mode before the place station mode, which leaving that mode returns to. */
    private BuildMode modeBeforeStation = BuildMode.BUILD_TRACK;

    /**
     * Creates the build tab. The track types are filled in by {@link #load(List)}.
     *
     * @param construction the construction services of the game
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public BuildPanelViewModel(ConstructionService construction, UiExecutor ui, Consumer<String> errors) {
        this.construction = Objects.requireNonNull(construction, "construction");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
        buildMode.addListener((observable, oldValue, newValue) -> {
            if (newValue == BuildMode.BUILD_STATION && oldValue != BuildMode.BUILD_STATION && oldValue != null) {
                modeBeforeStation = oldValue;
            }
            modeChanged(newValue);
        });
        selectedTrack.addListener((observable, oldValue, newValue) -> updateTrackTypes());
        selectedBridge.addListener((observable, oldValue, newValue) -> updateTrackTypes());
        selectedTunnel.addListener((observable, oldValue, newValue) -> updateTrackTypes());
        selectedStation.addListener((observable, oldValue, newValue) -> chooseStationType());
    }

    /**
     * Returns the build mode.
     *
     * @return the property
     */
    public ObjectProperty<BuildMode> buildModeProperty() {
        return buildMode;
    }

    /**
     * Returns the track types.
     *
     * @return the track types
     */
    public ObservableList<TrackChoice> trackTypes() {
        return trackTypes;
    }

    /**
     * Returns the bridge types.
     *
     * @return the bridge types
     */
    public ObservableList<TrackChoice> bridgeTypes() {
        return bridgeTypes;
    }

    /**
     * Returns the tunnel types.
     *
     * @return the tunnel types
     */
    public ObservableList<TrackChoice> tunnelTypes() {
        return tunnelTypes;
    }

    /**
     * Returns the station types.
     *
     * @return the station types
     */
    public ObservableList<TrackChoice> stationTypes() {
        return stationTypes;
    }

    /**
     * Returns the selected track type.
     *
     * @return the property
     */
    public ObjectProperty<TrackChoice> selectedTrackProperty() {
        return selectedTrack;
    }

    /**
     * Returns the selected bridge type.
     *
     * @return the property
     */
    public ObjectProperty<TrackChoice> selectedBridgeProperty() {
        return selectedBridge;
    }

    /**
     * Returns the selected tunnel type.
     *
     * @return the property
     */
    public ObjectProperty<TrackChoice> selectedTunnelProperty() {
        return selectedTunnel;
    }

    /**
     * Returns the selected station type.
     *
     * @return the property
     */
    public ObjectProperty<TrackChoice> selectedStationProperty() {
        return selectedStation;
    }

    /**
     * Leaves the place station mode for the build mode before it, as after building a station
     * or cancelling. Does nothing in the other modes.
     */
    public void leaveStationMode() {
        if (buildMode.get() == BuildMode.BUILD_STATION) {
            buildMode.set(modeBeforeStation);
        }
    }

    /**
     * Returns whether the build mode uses the track and bridge types: building and upgrading
     * track.
     *
     * @return the binding
     */
    public BooleanBinding trackTypesShownBinding() {
        return trackTypesShown;
    }

    /**
     * Returns whether the build mode uses the tunnel types: building track.
     *
     * @return the binding
     */
    public BooleanBinding tunnelTypesShownBinding() {
        return tunnelTypesShown;
    }

    /**
     * Returns whether the build mode uses the station types: building stations.
     *
     * @return the binding
     */
    public BooleanBinding stationTypesShownBinding() {
        return stationTypesShown;
    }

    /**
     * Fills in the track types of the game, selects the first type of each category, and
     * selects building track.
     *
     * @param types the track types of the game
     */
    public void load(List<TrackChoice> types) {
        loading = true;
        try {
            List<TrackChoice> track = new ArrayList<>();
            List<TrackChoice> bridges = new ArrayList<>();
            List<TrackChoice> tunnels = new ArrayList<>();
            List<TrackChoice> stations = new ArrayList<>();
            for (TrackChoice type : types) {
                switch (type.category()) {
                    case TRACK -> track.add(type);
                    case BRIDGE -> bridges.add(type);
                    case TUNNEL -> tunnels.add(type);
                    case STATION -> stations.add(type);
                }
            }
            trackTypes.setAll(track);
            bridgeTypes.setAll(bridges);
            tunnelTypes.setAll(tunnels);
            stationTypes.setAll(stations);
            selectedTrack.set(track.isEmpty() ? null : track.getFirst());
            selectedBridge.set(bridges.isEmpty() ? null : bridges.getFirst());
            selectedTunnel.set(tunnels.isEmpty() ? null : tunnels.getFirst());
            selectedStation.set(stations.isEmpty() ? null : stations.getFirst());
        } finally {
            loading = false;
        }
        buildMode.set(BuildMode.BUILD_TRACK);
        modeChanged(BuildMode.BUILD_TRACK);
        updateTrackTypes();
    }

    /**
     * Selects the build mode in the construction services, with the chosen station type in the
     * station mode.
     *
     * @param mode the new build mode
     */
    private void modeChanged(BuildMode mode) {
        TrackChoice station = selectedStation.get();
        UiResults.handle(construction.selectMode(mode, station == null ? null : station.id()), ui,
                ignored -> {}, errors);
    }

    /**
     * Selects the chosen track, bridge, and tunnel types for building track.
     */
    private void updateTrackTypes() {
        if (loading || selectedTrack.get() == null) {
            return;
        }
        List<Integer> ids = new ArrayList<>();
        ids.add(selectedTrack.get().id());
        ids.add(selectedBridge.get() == null ? null : selectedBridge.get().id());
        ids.add(selectedTunnel.get() == null ? null : selectedTunnel.get().id());
        UiResults.handle(construction.selectTrackTypes(ids), ui, ignored -> {}, errors);
    }

    /**
     * Selects the chosen station type for building, in the station mode.
     */
    private void chooseStationType() {
        TrackChoice station = selectedStation.get();
        if (loading || station == null || buildMode.get() != BuildMode.BUILD_STATION) {
            return;
        }
        UiResults.handle(construction.chooseStationType(station.id()), ui, ignored -> {}, errors);
    }
}
