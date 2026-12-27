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

import freerails.client.i18n.Messages;
import freerails.model.track.TrackType;
import freerails.move.Move;
import freerails.client.session.MoveExecutor;
import freerails.move.MoveStatus;
import freerails.move.generator.BuildStationMoveGenerator;
import freerails.util.geometry.IntPoint2D;

import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.Consumer;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

/**
 * Builds stations of the station type selected in the {@link BuildSettings}, and reports why a
 * station could not be built as the cursor message.
 */
public class StationBuilder {

    private static final TaggedLogger logger = Logger.tag("StationBuilder");

    private final MoveExecutor executor;
    private final BuildSettings settings;
    private final Consumer<String> cursorMessages;

    /**
     * Creates a station builder.
     *
     * @param executor sends the moves
     * @param settings holds the selected station type
     * @param cursorMessages receives the message to show at the cursor, or {@code null} to clear it
     */
    public StationBuilder(MoveExecutor executor, BuildSettings settings, Consumer<String> cursorMessages) {
        this.executor = Objects.requireNonNull(executor, "executor");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.cursorMessages = Objects.requireNonNull(cursorMessages, "cursorMessages");
    }

    /**
     * Selects the station type that the next station is built with.
     *
     * @param trackTypeId the station's track type
     * @throws IllegalArgumentException if the game has no such station type
     */
    public void chooseStationType(int trackTypeId) {
        boolean known = TrackType.stationTypes(executor.getWorld().getTrackTypes()).stream()
                .anyMatch(type -> type.getId() == trackTypeId);
        if (!known) {
            throw new IllegalArgumentException("Unknown station track type: " + trackTypeId);
        }
        settings.setStationType(OptionalInt.of(trackTypeId));
    }

    /**
     * Returns whether a station type is selected.
     *
     * @return whether a station can be built
     */
    public boolean isStationTypeSelected() {
        return settings.stationType().isPresent();
    }

    /**
     * Returns whether a station of the selected type could be built, without building it.
     *
     * @param location the tile of the station
     * @return success, or the reason it cannot be built
     */
    public MoveStatus tryBuildingStation(IntPoint2D location) {
        OptionalInt stationType = settings.stationType();
        if (stationType.isEmpty()) {
            return MoveStatus.fail(Messages.text("track.no_station_type"));
        }
        // The generated move checks every reason a station cannot be built: off the map, no
        // connected track, a station there that cannot be upgraded, overlap with another station, terrain,
        // another player's track, and not enough money. The server checks it again.
        Move move = generator(location, stationType.getAsInt()).generate(executor.getWorld());
        return executor.tryMove(move);
    }

    /**
     * Returns what the cursor shows at a tile in the station mode: the radius of the selected
     * station type and whether the station can be built there.
     *
     * @param location the tile
     * @return the preview, or {@code null} without a selected station type
     */
    public StationPreview preview(IntPoint2D location) {
        OptionalInt stationType = settings.stationType();
        if (stationType.isEmpty()) {
            return null;
        }
        int radius = executor.getWorld().getTrackType(stationType.getAsInt()).getStationRadius();
        return new StationPreview(radius, tryBuildingStation(location).isSuccess());
    }

    /**
     * Builds a station of the selected type, or upgrades the player's station on the tile to it.
     *
     * @param location the tile of the station
     * @return success, or the reason it was not built
     */
    public MoveStatus buildStation(IntPoint2D location) {
        OptionalInt stationType = settings.stationType();
        MoveStatus status = tryBuildingStation(location);
        if (stationType.isPresent() && status.isSuccess()) {
            status = executor.applyMoveGenerator(generator(location, stationType.getAsInt()));
        }
        if (!status.isSuccess()) {
            logger.debug(status.getMessage());
        }
        cursorMessages.accept(status.isSuccess() ? null : status.getMessage());
        return status;
    }

    /**
     * Returns the generator of the move that builds a station.
     *
     * @param location the tile of the station
     * @param stationType the station's track type
     * @return the generator
     */
    private BuildStationMoveGenerator generator(IntPoint2D location, int stationType) {
        return new BuildStationMoveGenerator(location, stationType, executor.getPlayer());
    }
}
