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

package freerails.util.json;

import com.google.gson.FieldAttributes;
import com.google.gson.annotations.Expose;

/**
 * Excludes fields explicitly marked as non-persistent from Gson operations.
 */
public class ExclusionStrategy implements com.google.gson.ExclusionStrategy {
    /**
     * Skips a field unless it is exposed for both serialization and
     * deserialization.
     *
     * @param field field metadata to inspect
     * @return {@code true} if the field is not exposed in both directions
     */
    @Override
    public boolean shouldSkipField(FieldAttributes field) {
        Expose expose = field.getAnnotation(Expose.class);
        return expose != null && (!expose.serialize() || !expose.deserialize());
    }

    /**
     * Allows every class to participate in Gson serialization.
     *
     * @param clazz class metadata to inspect
     * @return always {@code false}
     */
    @Override
    public boolean shouldSkipClass(Class<?> clazz) {
        return false;
    }
}
