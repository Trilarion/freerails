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
 */
public class ChangeTileMove implements MapUpdateMove {

    @Serial
    private static final long serialVersionUID = 1L;
    private final IntPoint2D location;
    private final TerrainTile after;

    /**
     * Creates a move to replace a map tile at the specified location.
     *
     * @param after the terrain tile to place at the location
     * @param location the map location of the tile
     */
    public ChangeTileMove(@NotNull TerrainTile after, @NotNull IntPoint2D location) {
        this.location = location;
        this.after = after;
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ChangeTileMove changeTileMove)) return false;

        if (!location.equals(changeTileMove.location)) return false;
        return after.equals(changeTileMove.after);
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        int result;
        result = location.hashCode();
        result = 29 * result + after.hashCode();
        return result;
    }

    /**
     * Checks whether this move can be applied to the supplied world.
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
        MoveStatus status = applicable(world);
        if (!status.isSuccess()) {
            throw new RuntimeException(status.getMessage());
        }
        world.setTile(location, after);
    }

    /**
     * @return the bounds of the tile updated by this move
     */
    @Override
    public IntRectangle getUpdatedTiles() {
        return new IntRectangle(location.x(), location.y(), 1, 1);
    }
}