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

package freerails.client.settings;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests which locale a {@link Language} gives on systems with different languages.
 */
public class LanguageTest {

    private static final Locale AUSTRIA = Locale.of("de", "AT");

    /** The system's language is used if there is a translation, with the formats of its region. */
    @Test
    public void testSystemLanguage() {
        assertEquals(AUSTRIA, Language.SYSTEM.localeFor(AUSTRIA));
        assertEquals(Locale.UK, Language.SYSTEM.localeFor(Locale.UK));
        assertEquals(Locale.US, Language.SYSTEM.localeFor(Locale.FRANCE));
    }

    /** A chosen language is used on every system and keeps the region of a system that has it. */
    @Test
    public void testChosenLanguage() {
        assertEquals(Locale.US, Language.ENGLISH.localeFor(Locale.GERMANY));
        assertEquals(Locale.UK, Language.ENGLISH.localeFor(Locale.UK));
        assertEquals(Locale.GERMANY, Language.GERMAN.localeFor(Locale.US));
        assertEquals(AUSTRIA, Language.GERMAN.localeFor(AUSTRIA));
    }
}
