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
/**
 * Provides a general-purpose Java library that supports the application. The root package holds
 * identified values ({@link freerails.util.Identifiable}) and lookups by identifier; the
 * subpackages hold geometry, colors, collections, text, serialization, file, network, JSON, and
 * graph search helpers.
 *
 * <p>Code here must not depend on other FreeRails packages or on application-specific values or
 * logic, so it could be used unchanged in any other application. All such general-purpose code
 * belongs here, also when the application does not use it (yet). The root package depends on no
 * subpackage, and each subpackage depends only on the packages listed for it in the development
 * guide.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.util;