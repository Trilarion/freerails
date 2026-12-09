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

package freerails.model.track;

/**
 * Utility operations on track pieces: the connections a change adds or removes, and station
 * upgrades.
 */
public final class TrackUtils {

    /**
     * Prevents instantiation of this utility class.
     */
    private TrackUtils() {
    }

    /**
     * Tests whether a track-piece change removes any directional connections.
     *
     * @param before track piece before the change, or {@code null}
     * @param after track piece after the change, or {@code null}
     * @return {@code true} if at least one previous connection is absent after
     *         the change
     */
    public static boolean removesTrackConnections(TrackPiece before, TrackPiece after) {
        if (before == null) {
            return false;
        }

        int beforeConfiguration = before.trackConfiguration().get8bitTemplate();
        int afterConfiguration = after == null ? 0 : after.trackConfiguration().get8bitTemplate();
        return (beforeConfiguration & ~afterConfiguration) != 0;
    }

    /**
     * Tests whether a track-piece change adds any directional connections.
     *
     * @param before track piece before the change, or {@code null}
     * @param after track piece after the change, or {@code null}
     * @return {@code true} if a connection is present after but not before
     */
    public static boolean addsTrackConnections(TrackPiece before, TrackPiece after) {
        int beforeConfiguration = before == null ? 0 : before.trackConfiguration().get8bitTemplate();
        int afterConfiguration = after == null ? 0 : after.trackConfiguration().get8bitTemplate();
        return (afterConfiguration & ~beforeConfiguration) != 0;
    }

    /**
     * Tests whether a connected track piece can be replaced by a station.
     *
     * @param existingTrack track currently on the tile, or {@code null}
     * @param proposedStation station track piece to place
     * @return {@code true} if both pieces have at least one track connection
     */
    public static boolean canUpgradeToStation(TrackPiece existingTrack, TrackPiece proposedStation) {
        return proposedStation != null
                && proposedStation.trackType().isStation()
                && proposedStation.trackConfiguration().get8bitTemplate() != 0
                && existingTrack != null
                && existingTrack.trackConfiguration().get8bitTemplate() != 0;
    }

}
