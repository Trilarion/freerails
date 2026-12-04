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

import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import freerails.model.economy.Money;

import java.io.IOException;

/**
 * Reads and writes a money value as a plain JSON number, its amount. Register it with
 * {@link #nullSafe()} so that JSON null stays null.
 */
final class MoneyAdapter extends TypeAdapter<Money> {

    /**
     * Writes a money value as its amount.
     *
     * @param out JSON writer
     * @param value money value to write
     * @throws IOException if writing to the JSON stream fails
     */
    @Override
    public void write(JsonWriter out, Money value) throws IOException {
        out.value(value.amount());
    }

    /**
     * Reads a JSON number as a money amount.
     *
     * @param in JSON reader
     * @return the money value
     * @throws IOException if reading from the JSON stream fails
     */
    @Override
    public Money read(JsonReader in) throws IOException {
        return new Money(in.nextLong());
    }
}
