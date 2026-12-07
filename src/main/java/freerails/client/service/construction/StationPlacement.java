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

package freerails.client.service.construction;

import freerails.client.session.GameSession;
import freerails.model.track.TrackType;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;

import java.util.HashSet;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Coordinates station selection, placement, and cancellation independently of the UI toolkit.
 * The chosen station type is kept in the {@link BuildSettings}.
 */
public class StationPlacement {

    private final StationBuilder stationBuilder;
    private final BuildSettings settings;
    private final Consumer<String> cursorMessages;
    private final Set<Integer> stationTypeIds = new HashSet<>();

    /**
     * Creates a station build model for the current world.
     *
     * @param stationBuilder builds stations in the current world
     * @param gameSession provides the current game model
     * @param settings holds the chosen station type
     * @param cursorMessages receives the message to show at the cursor after building, or
     *                       {@code null} for none
     */
    public StationPlacement(StationBuilder stationBuilder, GameSession gameSession, BuildSettings settings,
                            Consumer<String> cursorMessages) {
        this.stationBuilder = Objects.requireNonNull(stationBuilder, "stationBuilder");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.cursorMessages = Objects.requireNonNull(cursorMessages, "cursorMessages");
        for (TrackType stationType : TrackType.stationTypes(gameSession.getWorld().getTrackTypes())) {
            stationTypeIds.add(stationType.getId());
        }
    }

    /**
     * Selects a station type for placement.
     *
     * @param ruleId station track-type identifier
     * @throws IllegalArgumentException if the world has no such station type
     */
    public void chooseStationType(int ruleId) {
        if (!stationTypeIds.contains(ruleId)) {
            throw new IllegalArgumentException("Unknown station track type: " + ruleId);
        }
        settings.setStationType(OptionalInt.of(ruleId));
    }

    /**
     * Builds a station at the supplied map location using the selected type.
     *
     * @param location target map tile
     * @return the station build status
     */
    public MoveStatus buildStationAt(IntPoint2D location) {
        OptionalInt stationType = settings.stationType();
        if (stationType.isEmpty()) {
            return MoveStatus.fail("Select a station type before building a station.");
        }
        stationBuilder.setStationType(stationType.getAsInt());
        MoveStatus status = stationBuilder.buildStation(location);
        cursorMessages.accept(status.isSuccess() ? null : status.getMessage());
        if (status.isSuccess()) {
            settings.setStationType(OptionalInt.empty());
        }
        return status;
    }

    /**
     * Cancels station placement and clears its active build state.
     */
    public void cancelStationPlacement() {
        settings.setStationType(OptionalInt.empty());
    }

    /**
     * Returns whether a station type is currently selected for placement.
     *
     * @return whether the model has an active station type
     */
    public boolean isStationTypeSelected() {
        return settings.stationType().isPresent();
    }
}
