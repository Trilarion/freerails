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

import java.util.Locale;

/**
 * The languages of the user interface between which the user can choose. A new translation needs a
 * constant here and a file with its texts, see {@code docs/design/translation.md}.
 */
public enum Language {

    /** The language of the operating system if there is a translation, otherwise English. */
    SYSTEM(null, null),
    /** English. */
    ENGLISH("English", Locale.US),
    /** German. */
    GERMAN("Deutsch", Locale.GERMANY);

    private final String ownName;
    private final Locale locale;

    /**
     * Creates a language.
     *
     * @param ownName the name of the language in the language itself, or {@code null} for the system's
     * @param locale the usual locale of the language, or {@code null} for the system's
     */
    Language(String ownName, Locale locale) {
        this.ownName = ownName;
        this.locale = locale;
    }

    /**
     * Returns the name of the language in the language itself, so that everybody finds their own.
     *
     * @return the name, or {@code null} for the language of the system
     */
    public String ownName() {
        return ownName;
    }

    /**
     * Returns the locale of the texts, numbers, and dates. The locale of the operating system is kept
     * if it has the chosen language, so that a user in Austria keeps the Austrian formats.
     *
     * @param system the locale of the operating system
     * @return the locale, always one whose language the game has
     */
    public Locale localeFor(Locale system) {
        for (Language language : values()) {
            boolean ofSystem = language.locale != null
                    && language.locale.getLanguage().equals(system.getLanguage());
            if (ofSystem && (this == SYSTEM || this == language)) {
                return system;
            }
        }
        return this == SYSTEM ? ENGLISH.locale : locale;
    }
}
