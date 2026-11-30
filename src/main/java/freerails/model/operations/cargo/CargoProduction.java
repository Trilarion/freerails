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
 * Describes a cargo type that a terrain type produces and its nonnegative rate.

 * @param cargoId the identifier of the produced cargo
 * @param rate the quantity of cargo produced per time unit
 */
public record CargoProduction(int cargoId, double rate) implements Serializable {

    /**
     * Creates a production rate for a cargo type.
     *
     * @param cargoId identifier of the produced cargo type
     * @param rate    quantity produced per applicable time unit
     * @throws IllegalArgumentException if the rate is negative or non-finite
     */
    public CargoProduction(int cargoId, double rate) {
        if (!Double.isFinite(rate) || rate < 0) {
            throw new IllegalArgumentException("rate must be finite and non-negative.");
        }
        this.cargoId = cargoId;
        this.rate = (rate == 0.0d) ? 0.0d : rate;
    }

}
