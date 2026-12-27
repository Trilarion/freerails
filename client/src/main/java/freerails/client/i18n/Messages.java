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

package freerails.client.i18n;

import org.tinylog.Logger;

import java.text.Format;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.ResourceBundle;

/**
 * The texts of the user interface, read from {@code messages.properties} (English) and its
 * translations, such as {@code messages_de.properties}. The application chooses the language once,
 * before it shows anything; until then the texts are English. May be used from any thread.
 */
public final class Messages {

    private static final String BUNDLE = "freerails.client.i18n.messages";

    private static volatile Texts texts = load(Locale.ENGLISH);

    /** Prevents construction of this utility class. */
    private Messages() {
    }

    /**
     * Chooses the language. A language without a translation gives the English texts.
     *
     * @param locale the locale whose language is used
     */
    public static void use(Locale locale) {
        texts = load(Objects.requireNonNull(locale, "locale"));
    }

    /**
     * Returns the locale of the texts, for example to format dates that fit to them.
     *
     * @return the chosen locale, or an English one if its language has no translation
     */
    public static Locale locale() {
        return texts.locale();
    }

    /**
     * Returns a text without values.
     *
     * @param key the key of the text
     * @return the text, or the key if there is no such text
     */
    public static String text(String key) {
        return pattern(texts, key);
    }

    /**
     * Returns a text with values. The text is a {@link MessageFormat} pattern. A number is inserted
     * without digit grouping unless the pattern gives it a format, because most numbers here name
     * something, such as a train, a port, or a year.
     *
     * @param key the key of the text
     * @param values the values of the placeholders <code>{0}</code>, <code>{1}</code>, and so on
     * @return the text, or the key if there is no such text
     */
    public static String text(String key, Object... values) {
        Texts current = texts;
        MessageFormat format = new MessageFormat(pattern(current, key), current.locale());
        Format[] formats = format.getFormatsByArgumentIndex();
        Object[] arguments = values.clone();
        for (int i = 0; i < Math.min(formats.length, arguments.length); i++) {
            if (formats[i] == null && arguments[i] instanceof Number) {
                arguments[i] = arguments[i].toString();
            }
        }
        return format.format(arguments);
    }

    /**
     * Returns the text of a key, or another one if there is no such text.
     *
     * @param key the key of the text
     * @param fallback the text to use if the key is unknown
     * @return the text
     */
    static String textOr(String key, String fallback) {
        ResourceBundle bundle = texts.bundle();
        return bundle.containsKey(key) ? bundle.getString(key) : fallback;
    }

    /**
     * Looks up a text and logs a key that does not exist.
     *
     * @param source the texts
     * @param key the key
     * @return the text, or the key
     */
    private static String pattern(Texts source, String key) {
        try {
            return source.bundle().getString(key);
        } catch (MissingResourceException e) {
            Logger.tag("Messages").warn("There is no text for the key {}.", key);
            return key;
        }
    }

    /**
     * Reads the texts of a language.
     *
     * @param locale the locale
     * @return the texts
     */
    private static Texts load(Locale locale) {
        ResourceBundle bundle = ResourceBundle.getBundle(BUNDLE, locale);
        // Without a translation, Java would take the language of the operating system instead.
        if (!bundle.getLocale().getLanguage().equals(locale.getLanguage())) {
            bundle = ResourceBundle.getBundle(BUNDLE, Locale.ROOT);
        }
        boolean translated = bundle.getLocale().getLanguage().equals(locale.getLanguage());
        boolean english = locale.getLanguage().equals(Locale.ENGLISH.getLanguage());
        return new Texts(bundle, translated || english ? locale : Locale.ENGLISH);
    }

    /**
     * The texts of a language.
     *
     * @param bundle the texts
     * @param locale the locale that formats the values in them
     */
    private record Texts(ResourceBundle bundle, Locale locale) {
    }
}
