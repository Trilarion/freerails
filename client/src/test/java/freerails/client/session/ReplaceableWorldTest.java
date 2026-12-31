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

package freerails.client.session;

import freerails.model.MapFixtureFactory2;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import org.junit.jupiter.api.Test;


import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests that the replaceable world reads from its current world.
 */
public class ReplaceableWorldTest {

    /**
     * Tests that the view reads from the new world after a replacement.
     */
    @Test
    public void testReadsFromReplacement() {
        World first = MapFixtureFactory2.getCopy();
        World second = MapFixtureFactory2.getCopy();
        int players = second.getPlayers().size();
        new AddPlayerMove(new Player(players, "other")).apply(second);
        ReplaceableWorld view = new ReplaceableWorld(first);
        assertEquals(players, view.getPlayers().size());

        view.replace(second);

        assertEquals(players + 1, view.getPlayers().size());
    }

    /**
     * Tests that every method of {@link UnmodifiableWorld} is passed on to the current world, so a
     * method added to the interface cannot be forgotten.
     *
     * @throws Exception if a method cannot be called
     */
    @Test
    public void testForwardsEveryMethod() throws Exception {
        List<Method> calls = new ArrayList<>();
        UnmodifiableWorld target = (UnmodifiableWorld) Proxy.newProxyInstance(
                UnmodifiableWorld.class.getClassLoader(), new Class<?>[]{UnmodifiableWorld.class},
                (proxy, method, args) -> {
                    calls.add(method);
                    return defaultValue(method.getReturnType());
                });
        ReplaceableWorld view = new ReplaceableWorld(MapFixtureFactory2.getCopy());
        view.replace(target);

        for (Method method : UnmodifiableWorld.class.getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.isDefault()) {
                continue;
            }
            calls.clear();
            Object[] args = new Object[method.getParameterCount()];
            Class<?>[] types = method.getParameterTypes();
            for (int i = 0; i < args.length; i++) {
                args[i] = defaultValue(types[i]);
            }

            method.invoke(view, args);

            assertEquals(List.of(method), calls, "Not passed on: " + method);
        }
    }

    private static Object defaultValue(Class<?> type) {
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0d;
        if (type == boolean.class) return false;
        return null;
    }
}
