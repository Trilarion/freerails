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

package freerails.client.viewmodel;

import freerails.client.i18n.Messages;
import freerails.client.settings.Language;

/**
 * The texts under which the user chooses a language.
 */
public final class LanguageLabels {

    /** Prevents construction of this utility class. */
    private LanguageLabels() {
    }

    /**
     * Returns the text of a language.
     *
     * @param language the language
     * @return the name of the language in the language itself, or a translated text for the system's
     */
    public static String of(Language language) {
        return language == Language.SYSTEM ? Messages.text("language.system") : language.ownName();
    }
}
