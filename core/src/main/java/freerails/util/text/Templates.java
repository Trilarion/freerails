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

package freerails.util.text;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills text templates in which each token is a name between two dollar signs, such as
 * {@code $name$}.
 */
public final class Templates {

    private static final Pattern TOKEN = Pattern.compile("\\$([^$]+)\\$");

    /**
     * Prevents instantiation of this utility class.
     */
    private Templates() {
    }

    /**
     * Replaces every token of a template with its value. Values are inserted literally.
     *
     * @param template template text
     * @param values values by token name
     * @return the filled template
     * @throws IllegalStateException if a token has no value
     */
    public static String fill(String template, Map<String, ?> values) {
        Matcher matcher = TOKEN.matcher(template);
        StringBuilder output = new StringBuilder();
        while (matcher.find()) {
            String token = matcher.group(1);
            if (!values.containsKey(token)) {
                throw new IllegalStateException("No value provided for template token " + token);
            }
            matcher.appendReplacement(output, Matcher.quoteReplacement(String.valueOf(values.get(token))));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    /**
     * Reads a UTF-8 template from a class path resource and fills it.
     *
     * @param anchor class whose {@link Class#getResource(String)} resolves the resource
     * @param resource resource path
     * @param values values by token name
     * @return the filled template
     * @throws IllegalStateException if the resource cannot be found or read, or a token has
     * no value
     */
    public static String fillResource(Class<?> anchor, String resource, Map<String, ?> values) {
        URL url = anchor.getResource(resource);
        if (url == null) {
            throw new IllegalStateException("Could not find template " + resource);
        }
        String template;
        try (InputStream input = url.openStream()) {
            template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read template " + resource, exception);
        }
        return fill(template, values);
    }
}
