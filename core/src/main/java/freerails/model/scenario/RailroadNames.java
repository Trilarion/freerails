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

package freerails.model.scenario;

import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;

import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * The rules for the names of railroads. The scenario lists names, of which each railroad gets one
 * at the start; its player may change it later. The railroads of a game have different names,
 * regardless of case.
 */
public final class RailroadNames {

    /** The longest name a railroad may have. */
    public static final int MAX_LENGTH = 32;

    private RailroadNames() {
    }

    /**
     * Returns why a text cannot be the name of a railroad in any game.
     *
     * @param name the name
     * @return the reason, or empty if the text can be a name
     */
    public static Optional<String> formProblem(String name) {
        if (name.isBlank()) {
            return Optional.of("A railroad needs a name.");
        }
        if (name.length() > MAX_LENGTH) {
            return Optional.of("The name is longer than " + MAX_LENGTH + " characters.");
        }
        if (name.codePoints().anyMatch(Character::isISOControl)) {
            return Optional.of("The name contains control characters.");
        }
        return Optional.empty();
    }

    /**
     * Returns why a player cannot give their railroad a name.
     *
     * @param world the world of the game
     * @param player the player
     * @param name the name
     * @return the reason, or empty if the railroad can have the name
     */
    public static Optional<String> problem(UnmodifiableWorld world, Player player, String name) {
        Optional<String> problem = formProblem(name);
        if (problem.isPresent()) {
            return problem;
        }
        for (Player other : world.getPlayers()) {
            if (!other.equals(player) && world.getRailroadName(other).equalsIgnoreCase(name)) {
                return Optional.of("There is already a railroad with the same name.");
            }
        }
        return Optional.empty();
    }

    /**
     * Returns the first name of the scenario that no railroad has. The result depends only on the
     * world.
     *
     * @param world the world of the game
     * @return the name
     */
    static String firstUnused(UnmodifiableWorld world) {
        List<String> unused = unused(world);
        return unused.isEmpty() ? numbered(world) : unused.getFirst();
    }

    /**
     * Returns a random name of the scenario that no railroad has.
     *
     * @param world the world of the game
     * @param random the source of the random choice
     * @return the name
     */
    static String randomUnused(UnmodifiableWorld world, Random random) {
        List<String> unused = unused(world);
        return unused.isEmpty() ? numbered(world) : unused.get(random.nextInt(unused.size()));
    }

    private static List<String> unused(UnmodifiableWorld world) {
        return world.getRailroadNames().stream().filter(name -> !isUsed(world, name)).toList();
    }

    /** Returns an unused name with a number, for a game with more railroads than names. */
    private static String numbered(UnmodifiableWorld world) {
        int number = 1;
        while (isUsed(world, "Railroad " + number)) {
            number++;
        }
        return "Railroad " + number;
    }

    private static boolean isUsed(UnmodifiableWorld world, String name) {
        return world.getPlayers().stream().anyMatch(player -> world.getRailroadName(player).equalsIgnoreCase(name));
    }
}
