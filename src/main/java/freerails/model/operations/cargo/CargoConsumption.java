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

package freerails.model.operations.cargo;

import java.io.Serializable;

/**
 * Describes a cargo that a terrain type demands. A station demands the cargo when
 * enough tiles that consume it lie within its radius: each tile contributes
 * {@code 1 / prerequisite} of the demand, so, for example, two tiles with a
 * prerequisite of 2 or one tile with a prerequisite of 2 and two with a
 * prerequisite of 4 are enough.
 *
 * @param cargoId the identifier of the consumed cargo
 * @param prerequisite the number of tiles of this terrain type that a station must
 *                     cover to demand the cargo
 */
public record CargoConsumption(int cargoId, int prerequisite) implements Serializable {

    /**
     * Creates a consumption of a cargo type.
     *
     * @param cargoId identifier of the consumed cargo type
     * @param prerequisite number of tiles needed to create demand
     * @throws IllegalArgumentException if the prerequisite is less than one
     */
    public CargoConsumption {
        if (prerequisite < 1) {
            throw new IllegalArgumentException("prerequisite must be at least 1.");
        }
    }
}
