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

package freerails.client.render.map;

import freerails.client.service.construction.BuildMode;
import freerails.client.service.construction.StationPreview;
import freerails.model.track.TrackPiece;
import freerails.util.geometry.IntPoint2D;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Everything drawn on top of the map that is not part of the world: the cursor and its
 * message, the planned track, the display options, the messages to the player, and the
 * time at which the trains are drawn. One overlay is taken for each frame.
 *
 * @param cursor the cursor tile
 * @param cursorMessage the message below the cursor, or {@code null}
 * @param buildMode the build mode, which selects the cursor image
 * @param proposedTrack the planned track pieces by tile; a null piece means that the track
 *                      is removed. Empty when no track is planned
 * @param targetPoint the tile the track is planned to, or {@code null}
 * @param stationPreview the radius of the station type and whether the station can be built at
 *     the cursor in the station mode, or {@code null}
 * @param showCargoAtStations whether the cargo waiting at the player's stations is drawn
 * @param showStationBorders whether the station influence borders are drawn
 * @param quickMessage the quick message to the player, or {@code null}
 * @param permanentMessage the permanent message to the player, or {@code null}
 * @param time the game time in ticks, with the fraction of the current tick
 */
public record MapOverlay(
        IntPoint2D cursor,
        String cursorMessage,
        BuildMode buildMode,
        Map<IntPoint2D, TrackPiece> proposedTrack,
        IntPoint2D targetPoint,
        StationPreview stationPreview,
        boolean showCargoAtStations,
        boolean showStationBorders,
        String quickMessage,
        String permanentMessage,
        double time) {

    /**
     * Checks the values and copies the planned track.
     *
     * @throws NullPointerException if the cursor, build mode, or planned track is null
     */
    public MapOverlay {
        Objects.requireNonNull(cursor, "cursor");
        Objects.requireNonNull(buildMode, "buildMode");
        // Map.copyOf does not allow the null pieces of removed track.
        proposedTrack = Collections.unmodifiableMap(
                new LinkedHashMap<>(Objects.requireNonNull(proposedTrack, "proposedTrack")));
    }

    /**
     * Returns the game time at which to draw the trains: the clock's ticks plus the part of
     * the current tick that has passed, by the game speed, since the last tick arrived. The
     * part is at most one tick, so trains never run ahead of the next tick.
     *
     * @param clockTicks the ticks of the game clock
     * @param ticksPerSecond the game speed; zero or less when the game is paused
     * @param lastTickMillis when the last tick arrived, in milliseconds
     * @param nowMillis the current time, in milliseconds
     * @return the time in ticks
     */
    public static double interpolatedTime(double clockTicks, int ticksPerSecond, long lastTickMillis,
                                          long nowMillis) {
        if (ticksPerSecond <= 0) {
            return clockTicks;
        }
        double elapsedTicks = (nowMillis - lastTickMillis) * ticksPerSecond / 1000.0d;
        return clockTicks + Math.clamp(elapsedTicks, 0.0d, 1.0d);
    }
}
