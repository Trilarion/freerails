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

package freerails.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * The names of the players the computer controls: historical and invented railroad moguls.
 */
final class Moguls {

    /** The names, the historical ones first. */
    static final List<String> NAMES = List.of(
            "Cornelius Vanderbilt", "Jay Gould", "James J. Hill", "Leland Stanford", "Collis P. Huntington",
            "Edward H. Harriman", "George Stephenson", "Isambard Kingdom Brunel", "Henry Meiggs",
            "William Wheelwright", "Viscount of Maua", "Percival Farquhar",
            "Augusta Ironwood", "Barnaby Coalbrook", "Clementine Rails", "Don Esteban Vapor",
            "Eudora Switchwell", "Phineas T. Boiler", "Rosalind Steamford", "Thaddeus Spikes");

    private Moguls() {
    }

    /**
     * Chooses random names that differ from each other and from the names in use, regardless of
     * case. When there are not enough moguls, the rest are called "Computer 1" and so on.
     *
     * @param count the number of names
     * @param used the names in use
     * @param random the source of the random choice
     * @return the names
     */
    static List<String> choose(int count, Collection<String> used, Random random) {
        Set<String> taken = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        taken.addAll(used);
        List<String> free = new ArrayList<>(NAMES);
        free.removeIf(taken::contains);
        Collections.shuffle(free, random);
        List<String> chosen = new ArrayList<>(free.subList(0, Math.min(count, free.size())));
        for (int number = 1; chosen.size() < count; number++) {
            String name = "Computer " + number;
            if (!taken.contains(name)) {
                chosen.add(name);
            }
        }
        return chosen;
    }
}
