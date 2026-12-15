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

package freerails.model.world;

import freerails.model.track.TrackPiece;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.io.Serializable;

/**
 * A map tile containing a terrain type and, optionally, a track piece.
 *
 * @param trackPiece the track piece on the tile, or {@code null} if there is none
 * @param terrainTypeId the identifier of the tile's terrain type
 * @param variant the variant of the terrain type, counted from 0, which only changes how the tile looks
 */
public record TerrainTile(TrackPiece trackPiece, int terrainTypeId, int variant) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Checks the variant.
     *
     * @throws IllegalArgumentException if the variant is negative
     */
    public TerrainTile {
        if (variant < 0) {
            throw new IllegalArgumentException("Negative terrain variant: " + variant);
        }
    }

    /**
     * Creates a tile with the first variant of the specified terrain and no track.
     *
     * @param terrainTypeId identifier of the terrain on the tile
     */
    public TerrainTile(int terrainTypeId) {
        this(null, terrainTypeId, 0);
    }

    /**
     * Creates a tile with the first variant of the specified terrain and a track piece.
     *
     * @param terrainTypeId identifier of the terrain on the tile
     * @param trackPiece    track piece present on the tile
     */
    public TerrainTile(int terrainTypeId, TrackPiece trackPiece) {
        this(trackPiece, terrainTypeId, 0);
    }

    /**
     * Returns this tile with another track piece and the same terrain.
     *
     * @param newTrackPiece the track piece, or {@code null} for none
     * @return the changed tile
     */
    public TerrainTile withTrackPiece(TrackPiece newTrackPiece) {
        return new TerrainTile(newTrackPiece, terrainTypeId, variant);
    }

    /**
     * Returns this tile with another variant of the same terrain type.
     *
     * @param newVariant the variant, counted from 0
     * @return the changed tile
     */
    public TerrainTile withVariant(int newVariant) {
        return new TerrainTile(trackPiece, terrainTypeId, newVariant);
    }

    /**
     * Returns a readable representation of the track, terrain identifier, and variant.
     */
    @Override
    public @NotNull String toString() {
        return "trackPiece=" + trackPiece + " and terrainType is " + terrainTypeId + " variant " + variant;
    }

    /**
     * @return {@code true} if a track piece is present
     */
    public boolean hasTrack() {
        return trackPiece != null;
    }
}