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

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.util.function.Function;

/**
 * Reads and writes a model type through the record that mirrors its JSON, so that Gson never looks
 * into the model type and it is always created by its constructor.
 *
 * @param modelType the model type
 * @param entryType the record that mirrors the JSON
 * @param toEntry converts a model value for writing
 * @param toModel converts a read record; it throws a runtime exception if a value is not valid
 * @param label names a read record in an error message, such as {@code engine 5}
 * @param <T> the model type
 * @param <R> the type of the record
 */
record DefinitionAdapter<T, R>(Class<T> modelType, Class<R> entryType, Function<T, R> toEntry,
                               Function<R, T> toModel, Function<R, String> label) implements TypeAdapterFactory {

    /**
     * Creates the adapter if the type is the model type.
     *
     * @param gson the Gson instance
     * @param type the type to read and write
     * @param <X> the type to read and write
     * @return the adapter, or null for another type
     */
    @Override
    public <X> TypeAdapter<X> create(Gson gson, TypeToken<X> type) {
        if (type.getRawType() != modelType) {
            return null;
        }
        TypeAdapter<R> entries = gson.getAdapter(entryType);
        TypeAdapter<T> adapter = new TypeAdapter<T>() {
            @Override
            public void write(JsonWriter out, T value) throws IOException {
                entries.write(out, toEntry.apply(value));
            }

            @Override
            public T read(JsonReader in) throws IOException {
                R entry = entries.read(in);
                try {
                    return toModel.apply(entry);
                } catch (NullPointerException | IllegalArgumentException | IllegalStateException e) {
                    throw new JsonParseException(label.apply(entry) + ": " + e.getMessage(), e);
                }
            }
        }.nullSafe();
        // The raw type of X is the model type, which has no type parameters.
        @SuppressWarnings("unchecked")
        TypeAdapter<X> result = (TypeAdapter<X>) adapter;
        return result;
    }
}
