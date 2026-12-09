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

package freerails.io.scenario;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import freerails.model.economy.Money;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackProperty;
import freerails.model.track.TrackType;

import java.lang.reflect.Type;
import java.util.Set;

/**
 * Reads and writes track types through their definition, so that a track type is always
 * created by its constructor, which derives its legal configurations, and validated.
 */
final class TrackTypeAdapter implements JsonSerializer<TrackType>, JsonDeserializer<TrackType> {

    /**
     * Writes the definition of a track type.
     *
     * @param trackType the track type
     * @param type the declared type
     * @param context the serialization context
     * @return the JSON of the definition
     */
    @Override
    public JsonElement serialize(TrackType trackType, Type type, JsonSerializationContext context) {
        return context.serialize(new Definition(trackType.getId(), trackType.getName(), trackType.getCategory(),
                trackType.getProperties(), trackType.getYearlyMaintenance(), trackType.getPurchasingPrice(),
                trackType.getFixedCost(), trackType.getValidTerrainCategories(),
                trackType.getTrackConfigurationTemplates()), Definition.class);
    }

    /**
     * Reads the definition of a track type, creates the track type and validates it.
     *
     * @param json the JSON of the definition
     * @param type the declared type
     * @param context the deserialization context
     * @return the track type
     * @throws JsonParseException if the definition is not a valid track type
     */
    @Override
    public TrackType deserialize(JsonElement json, Type type, JsonDeserializationContext context) {
        Definition definition = context.deserialize(json, Definition.class);
        try {
            TrackType trackType = new TrackType(definition.id(), definition.name(), definition.category(),
                    definition.properties(), definition.yearlyMaintenance(), definition.purchasingPrice(),
                    definition.fixedCost(), definition.validTerrainCategories(),
                    definition.validTrackConfigurations());
            trackType.validate();
            return trackType;
        } catch (NullPointerException | IllegalArgumentException | IllegalStateException e) {
            throw new JsonParseException("Invalid track type " + definition.id() + " (" + definition.name()
                    + "): " + e.getMessage(), e);
        }
    }

    /**
     * The persistent definition of a track type, in the order of its JSON members.
     *
     * @param id unique track type ID
     * @param name display name
     * @param category broad category of track
     * @param properties track properties such as single/double or bridge
     * @param yearlyMaintenance annual maintenance cost
     * @param purchasingPrice purchase/build price per length of a straight track piece
     * @param fixedCost one-off cost of each tile that gets this type
     * @param validTerrainCategories terrain categories on which it may be built
     * @param validTrackConfigurations binary templates valid for this type
     */
    private record Definition(int id, String name, TrackCategory category, Set<TrackProperty> properties,
                              Money yearlyMaintenance, Money purchasingPrice, Money fixedCost,
                              Set<TerrainCategory> validTerrainCategories, Set<String> validTrackConfigurations) {
    }
}
