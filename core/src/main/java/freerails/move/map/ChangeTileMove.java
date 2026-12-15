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


package freerails.move.map;

import freerails.model.construction.PlacementRules;
import freerails.move.MoveStatus;
import freerails.util.IdentifiableUtils;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.model.world.TerrainTile;
import org.jetbrains.annotations.NotNull;

import freerails.util.geometry.IntRectangle;
import java.io.Serial;
import java.util.Objects;
import java.util.Optional;

/**
 * Move that changes the terrain of a single clear tile and keeps its track.
 *
 * <p>The move never adds, changes or removes track; it is refused when the kept track is not
 * allowed on the new terrain. A terrain change that has to remove track, such as a flood turning
 * land into water, combines the track removal moves with this move.
 *
 * @param location the tile to change
 * @param after    the tile afterwards, with the same track as before
 */
public record ChangeTileMove(@NotNull IntPoint2D location, @NotNull TerrainTile after) implements MapUpdateMove {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that changes a tile.
     *
     * @param location the tile to change
     * @param after    the tile afterwards, with the same track as before
     */
    public ChangeTileMove {
        Objects.requireNonNull(location);
        Objects.requireNonNull(after);
    }

    /**
     * Checks that the tile is clear terrain that may change to the new terrain with its track,
     * that the new terrain has the variant, and that the track stays the same.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        Optional<String> refusal = PlacementRules.checkTerrainChange(world, location, after.terrainTypeId());
        if (refusal.isPresent()) {
            return MoveStatus.fail(refusal.get());
        }
        if (!IdentifiableUtils.containsId(after.terrainTypeId(), world.getTerrains())
                || after.variant() >= world.getTerrain(after.terrainTypeId()).getVariants()) {
            return MoveStatus.fail("There is no such terrain.");
        }
        // Track, including its owner, only changes through track moves and their rules.
        if (!Objects.equals(world.getTile(location).trackPiece(), after.trackPiece())) {
            return MoveStatus.fail("Changing a tile must not change its track.");
        }
        return MoveStatus.OK;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        world.setTile(location, after);
    }

    /**
     * Returns the changed tile.
     *
     * @return the rectangle of the changed tile
     */
    @Override
    public IntRectangle getUpdatedTiles() {
        return new IntRectangle(location.x(), location.y(), 1, 1);
    }
}
