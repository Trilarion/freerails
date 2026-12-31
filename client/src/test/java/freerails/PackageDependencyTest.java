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

package freerails;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.EvaluationResult;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import freerails.app.ServerMain;
import freerails.desktop.Start;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the package dependency rules of the production code, as documented in
 * {@code docs/design/overview.md} (top-level packages and libraries),
 * {@code docs/design/architecture_core.md}, and {@code docs/design/architecture_client.md}. The
 * rules below mirror those documents; change both together.
 *
 * <p>The test reads the compiled classes of the client project and of the core project with
 * ArchUnit. A class depends on every type it uses, also on one its source does not name, such as
 * the result of a method whose own method is called. Two uses leave no trace in a compiled class
 * and are not checked: compile-time constants, which the compiler copies into the using class, and
 * references in Javadoc.
 */
public class PackageDependencyTest {

    private static final String ROOT_PACKAGE = "freerails";

    /** The production classes of the client project and the core project. */
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .importUrls(List.of(location(Start.class), location(ServerMain.class)));

    /**
     * Allowed dependencies between top-level packages. An entry allows a package and its
     * subpackages; an entry starting with {@code =} allows that package alone. A key may also
     * name a subpackage, such as {@code server.simulation}; its rule then applies to that
     * subpackage and its subpackages instead of the rule of the top-level package, and should
     * allow less.
     */
    private static final Map<String, List<String>> TOP_LEVEL_RULES = new LinkedHashMap<>();

    /**
     * Allowed dependencies between the packages inside a top-level package, by package name
     * relative to the top-level package ({@code ""} is the top-level package itself). Entries
     * name single packages, not their subpackages. Packages inside top-level packages without
     * such rules may depend on each other freely.
     */
    private static final Map<String, Map<String, List<String>>> INNER_RULES = new LinkedHashMap<>();

    /**
     * Allowed dependencies between the packages inside {@code client}, by package name relative
     * to {@code client}: its layers. A key applies to that package and its subpackages unless a
     * longer key does; {@code ""} is the client root package alone. An entry allows a package and
     * its subpackages; an entry starting with {@code =} allows that package alone. A layer may use
     * its own packages freely only where its rule lists itself.
     */
    private static final Map<String, List<String>> CLIENT_RULES = new LinkedHashMap<>();

    /**
     * Where each library may be used: a pattern of its fully qualified names, and the packages,
     * relative to the root package, that may use it with their subpackages.
     */
    private static final List<LibraryRule> LIBRARY_RULES = List.of(
            new LibraryRule("JavaFX scene graph and application",
                    "\\bjavafx\\.(?!beans\\.|collections\\.)\\w+", List.of("client.view")),
            new LibraryRule("JavaFX properties and collections",
                    "\\bjavafx\\.(?:beans|collections)\\.\\w+", List.of("client.view", "client.viewmodel")),
            new LibraryRule("AWT and Image I/O",
                    "\\b(?:java\\.awt|javax\\.imageio)\\.\\w+", List.of("client.render")),
            new LibraryRule("Java Sound", "\\bjavax\\.sound\\.\\w+", List.of("client.audio")),
            new LibraryRule("Ikonli", "\\borg\\.kordamp\\.ikonli\\.\\w+", List.of("client.view")),
            new LibraryRule("Gson", "\\bcom\\.google\\.gson\\.\\w+",
                    List.of("util.json", "io", "client.settings", "client.render.asset")));

    static {
        TOP_LEVEL_RULES.put("util", List.of());
        TOP_LEVEL_RULES.put("model", List.of("util"));
        TOP_LEVEL_RULES.put("move", List.of("model", "util"));
        TOP_LEVEL_RULES.put("network", List.of("model", "move", "util"));
        TOP_LEVEL_RULES.put("server", List.of("model", "move", "network", "util"));
        // The simulation knows nothing about connections.
        TOP_LEVEL_RULES.put("server.simulation", List.of("model", "move", "util"));
        TOP_LEVEL_RULES.put("io", List.of("model", "server.storage", "util"));
        TOP_LEVEL_RULES.put("client", List.of("model", "move", "network", "util"));
        // The headless server application: everything but the client.
        TOP_LEVEL_RULES.put("app", List.of("io", "model", "move", "network", "server", "util"));
        // The desktop application: everything.
        TOP_LEVEL_RULES.put("desktop", List.of("app", "client", "io", "model", "move", "network", "server", "util"));

        Map<String, List<String>> util = new LinkedHashMap<>();
        util.put("", List.of());
        util.put("geometry", List.of());
        util.put("color", List.of());
        util.put("collections", List.of());
        util.put("text", List.of());
        util.put("serialization", List.of());
        util.put("io", List.of());
        util.put("graph", List.of());
        util.put("concurrent", List.of());
        util.put("net", List.of("serialization"));
        util.put("json", List.of("", "color"));
        INNER_RULES.put("util", util);

        Map<String, List<String>> model = new LinkedHashMap<>();
        // Root package: documentation only.
        model.put("", List.of());
        // Game elements; they do not read the world.
        model.put("simulation", List.of());
        model.put("player", List.of());
        model.put("city", List.of());
        model.put("map", List.of());
        model.put("economy", List.of());
        model.put("cargo", List.of("economy", "simulation"));
        model.put("economy.transaction", List.of("cargo", "economy", "simulation"));
        model.put("terrain", List.of("cargo", "economy"));
        model.put("track", List.of("economy", "map", "terrain"));
        model.put("train.motion", List.of("map", "simulation"));
        model.put("train.schedule", List.of());
        model.put("train", List.of("cargo", "economy", "map", "simulation", "track",
                "train.motion", "train.schedule"));
        model.put("station", List.of("cargo", "map", "train"));
        model.put("game", List.of("track"));
        List<String> elements = List.copyOf(model.keySet()).subList(1, model.size());
        // The world holds all game elements.
        model.put("world", elements);
        List<String> worldAndBelow = concat(elements, List.of("world"));
        // Activities that read and change the world.
        model.put("routing", worldAndBelow);
        model.put("construction", concat(worldAndBelow, List.of("routing")));
        model.put("citygrowth", worldAndBelow);
        model.put("operations", concat(worldAndBelow, List.of("routing", "citygrowth")));
        model.put("finance.aggregator", worldAndBelow);
        model.put("finance", concat(worldAndBelow, List.of("finance.aggregator")));
        model.put("finance.reporting", concat(worldAndBelow, List.of("finance", "finance.aggregator")));
        model.put("scenario", concat(worldAndBelow, List.of("routing", "construction", "citygrowth", "operations",
                "finance.aggregator", "finance", "finance.reporting")));
        INNER_RULES.put("model", model);

        Map<String, List<String>> move = new LinkedHashMap<>();
        // Root package: what a move and a move generator are, and how moves are combined.
        move.put("", List.of());
        // Simple moves, grouped by the state they change.
        move.put("finance", List.of(""));
        move.put("game", List.of(""));
        move.put("train", List.of(""));
        move.put("station", List.of(""));
        // Station removal also removes the station and the schedule stops at it.
        move.put("map", List.of("", "station", "train"));
        // Moves of different packages are combined in move generators.
        move.put("generator", List.of("", "finance", "train", "station", "map"));
        // The moves only the server makes; clients may not send them.
        move.put("automation", List.of("", "finance", "train", "station", "map"));
        INNER_RULES.put("move", move);

        Map<String, List<String>> server = new LinkedHashMap<>();
        // What the server needs from storage; the I/O layer implements it.
        server.put("storage", List.of());
        // The simulation that advances a running game.
        server.put("simulation", List.of());
        // The game server, which uses both.
        server.put("", List.of("storage", "simulation"));
        INNER_RULES.put("server", server);

        List<String> clientLayers = List.of("i18n", "concurrent", "settings", "audio", "format", "session", "service",
                "render", "runtime", "viewmodel", "view");
        // The composition root wires all layers.
        CLIENT_RULES.put("", clientLayers);
        CLIENT_RULES.put("i18n", List.of());
        CLIENT_RULES.put("concurrent", List.of());
        CLIENT_RULES.put("audio", List.of());
        CLIENT_RULES.put("format", List.of("i18n"));
        CLIENT_RULES.put("settings", List.of());
        CLIENT_RULES.put("session", List.of("i18n", "concurrent"));
        // Root package: documentation only.
        CLIENT_RULES.put("service", List.of());
        CLIENT_RULES.put("service.host", List.of());
        CLIENT_RULES.put("service.construction", List.of("i18n", "concurrent", "session", "format"));
        CLIENT_RULES.put("service.game", List.of("i18n", "concurrent", "session"));
        CLIENT_RULES.put("service.notification", List.of("i18n", "concurrent", "session", "audio", "format"));
        // The graphics of a game; "=" allows a package without its subpackages.
        CLIENT_RULES.put("render", List.of("render.asset", "render.track"));
        CLIENT_RULES.put("render.asset", List.of());
        CLIENT_RULES.put("render.track", List.of("render.asset"));
        CLIENT_RULES.put("render.terrain", List.of("render.asset"));
        CLIENT_RULES.put("render.map", List.of("=render", "render.asset", "render.terrain", "render.track", "service.construction"));
        CLIENT_RULES.put("render.map.detail", List.of("=render", "render.asset", "render.terrain", "render.track", "=render.map",
                "service.construction"));
        CLIENT_RULES.put("render.map.overview", List.of("=render.map"));
        CLIENT_RULES.put("render.frame", List.of("render.asset", "=render.map", "render.map.detail"));
        CLIENT_RULES.put("runtime", List.of("i18n", "concurrent", "audio", "session", "service", "render"));
        CLIENT_RULES.put("viewmodel", List.of("i18n", "runtime", "concurrent", "settings", "audio", "format",
                "session", "service", "render", "viewmodel"));
        // Views reach the game only through view models; they use service and render types.
        CLIENT_RULES.put("view",
                List.of("i18n", "concurrent", "settings", "audio", "service", "render", "viewmodel", "view"));
    }

    /** The names of the classes {@code util} may use. */
    private static final Pattern UTIL_LIBRARIES =
            Pattern.compile("(?:javax?|freerails|org\\.jetbrains\\.annotations|com\\.google\\.gson)\\.");

    /**
     * Tests that every dependency between FreeRails packages follows the package rules.
     */
    @Test
    public void testPackageDependenciesFollowTheRules() {
        classes().should(new ArchCondition<>("follow the package dependency rules") {
            @Override
            public void check(JavaClass source, ConditionEvents events) {
                for (Dependency dependency : source.getDirectDependenciesFromSelf()) {
                    String target = dependency.getTargetClass().getBaseComponentType().getPackageName();
                    String problem = checkDependency(source.getPackageName(), target);
                    if (problem != null) {
                        events.add(SimpleConditionEvent.violated(dependency, source.getPackageName() + " -> "
                                + target + ": " + problem + ": " + dependency.getDescription()));
                    }
                }
            }
        }).check(CLASSES);
    }

    /**
     * Tests that every package has a rule and that no rule names a package that does not exist, so
     * that the rules and the packages stay in step.
     */
    @Test
    public void testRulesMatchThePackages() {
        Set<String> packages = new TreeSet<>();
        for (JavaClass javaClass : CLASSES) {
            packages.add(relative(javaClass.getPackageName()));
        }
        List<String> violations = new ArrayList<>();
        for (String name : packages) {
            String top = topLevel(name);
            if (crossRuleFor(name) == null) {
                violations.add("No rule for top-level package " + top);
            }
            if (INNER_RULES.containsKey(top) && !INNER_RULES.get(top).containsKey(inner(name))) {
                violations.add("No rule for package " + name);
            }
            if (top.equals("client") && clientKey(inner(name)) == null) {
                violations.add("No client rule for package " + name);
            }
        }

        Set<String> ruled = new TreeSet<>(TOP_LEVEL_RULES.keySet());
        INNER_RULES.forEach((top, rules) -> rules.keySet().forEach(inner -> ruled.add(join(top, inner))));
        CLIENT_RULES.keySet().forEach(inner -> ruled.add(join("client", inner)));
        for (String name : ruled) {
            // A package that only holds documentation and subpackages has no classes.
            if (packages.stream().noneMatch(existing -> existing.equals(name) || existing.startsWith(name + "."))) {
                violations.add("Rule for missing package " + name);
            }
        }
        assertTrue(violations.isEmpty(), "Package rules and packages differ:\n" + String.join("\n", violations));
    }

    /**
     * Tests that the rules allow no dependency cycle, so code that follows them has none.
     */
    @Test
    public void testRulesAllowNoCycles() {
        Map<String, Set<String>> graph = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : TOP_LEVEL_RULES.entrySet()) {
            Set<String> targets = graph.computeIfAbsent(entry.getKey(), key -> new HashSet<>());
            for (String allowed : entry.getValue()) {
                targets.add(topLevel(allowed.startsWith("=") ? allowed.substring(1) : allowed));
            }
        }
        for (Map.Entry<String, Map<String, List<String>>> entry : INNER_RULES.entrySet()) {
            for (Map.Entry<String, List<String>> rule : entry.getValue().entrySet()) {
                Set<String> targets = graph.computeIfAbsent(
                        entry.getKey() + ":" + rule.getKey(), key -> new HashSet<>());
                for (String allowed : rule.getValue()) {
                    targets.add(entry.getKey() + ":" + allowed);
                }
            }
        }
        addClientRules(graph);
        List<String> cycle = findCycle(graph);
        assertTrue(cycle.isEmpty(), "The package rules allow the cycle " + cycle);
    }

    /**
     * Tests the architectural decision that a local and a remote server are treated equally: a
     * client reaches every server only through the protocol in {@code network}, so no class of the
     * client or the protocol uses a type of {@code freerails.server}. Only the application, which
     * starts a local server, and the I/O layer, which implements its storage, may.
     */
    @Test
    public void testOnlyTheApplicationAndStorageUseTheServer() {
        noClasses().that().resideInAnyPackage("freerails.client..", "freerails.network..")
                .should().dependOnClassesThat().resideInAPackage("freerails.server..")
                .because("a client uses a server only through the protocol")
                .check(CLASSES);
    }

    /**
     * Tests that each library is used only where {@link #LIBRARY_RULES} allows it.
     */
    @Test
    public void testLibraryUseFollowsTheRules() {
        List<String> violations = new ArrayList<>();
        for (LibraryRule rule : LIBRARY_RULES) {
            String[] allowedIn = rule.allowedIn().stream()
                    .map(name -> ROOT_PACKAGE + '.' + name + "..").toArray(String[]::new);
            EvaluationResult result = noClasses().that().resideOutsideOfPackages(allowedIn)
                    .should().dependOnClassesThat(DescribedPredicate.describe("belong to " + rule.library(),
                            javaClass -> rule.names().matcher(javaClass.getBaseComponentType().getName()).lookingAt()))
                    .evaluate(CLASSES);
            for (String detail : result.getFailureReport().getDetails()) {
                violations.add(rule.library() + " is only for " + String.join(", ", rule.allowedIn()) + ": " + detail);
            }
        }
        assertTrue(violations.isEmpty(), "Library use rules are broken:\n" + String.join("\n", violations));
    }

    /**
     * Tests that {@code util} uses no libraries outside the JDK except the JetBrains annotations,
     * and Gson only in {@code util.json}, which {@link #LIBRARY_RULES} checks.
     */
    @Test
    public void testUtilUsesOnlyTheJdk() {
        classes().that().resideInAPackage("freerails.util..")
                .should().onlyDependOnClassesThat(DescribedPredicate.describe(
                        "belong to the JDK, FreeRails, Gson, or the JetBrains annotations",
                        javaClass -> javaClass.getBaseComponentType().isPrimitive()
                                || UTIL_LIBRARIES.matcher(javaClass.getBaseComponentType().getName()).lookingAt()))
                .check(CLASSES);
    }

    /**
     * Checks one reference from a source package to a target package.
     *
     * @param source fully qualified package of the referencing class
     * @param target fully qualified package of the referenced class
     * @return the problem, or {@code null} if the reference is allowed
     */
    private static String checkDependency(String source, String target) {
        if (source.equals(target) || !target.startsWith(ROOT_PACKAGE + ".")) {
            return null;
        }
        String sourceRelative = relative(source);
        String targetRelative = relative(target);
        String sourceTop = topLevel(sourceRelative);
        String targetTop = topLevel(targetRelative);
        if (!sourceTop.equals(targetTop)) {
            List<String> allowed = crossRuleFor(sourceRelative);
            if (allowed == null) {
                return "no rule for top-level package " + sourceTop;
            }
            for (String entry : allowed) {
                boolean matches = entry.startsWith("=")
                        ? targetRelative.equals(entry.substring(1))
                        : targetRelative.equals(entry) || targetRelative.startsWith(entry + ".");
                if (matches) {
                    return null;
                }
            }
            return "not allowed for " + sourceTop;
        }
        if ("client".equals(sourceTop)) {
            return checkClientDependency(inner(sourceRelative), inner(targetRelative));
        }
        Map<String, List<String>> inner = INNER_RULES.get(sourceTop);
        if (inner == null) {
            return null;
        }
        String sourceInner = inner(sourceRelative);
        List<String> allowed = inner.get(sourceInner);
        if (allowed == null) {
            return "no rule for package " + source;
        }
        return allowed.contains(inner(targetRelative)) ? null : "not allowed for " + source;
    }

    /**
     * Checks one reference between two packages inside {@code client}.
     *
     * @param source the referencing package, relative to {@code client}
     * @param target the referenced package, relative to {@code client}
     * @return the problem, or {@code null} if the reference is allowed
     */
    private static String checkClientDependency(String source, String target) {
        String key = clientKey(source);
        if (key == null) {
            return "no client rule for package client." + source;
        }
        if (allows(CLIENT_RULES.get(key), target)) {
            return null;
        }
        return "not allowed for client." + (key.isEmpty() ? "" : key);
    }

    /**
     * Returns the client rule key that applies to a package: the longest key that is the package
     * or one of its parent packages, and {@code ""} only for the client root package.
     *
     * @param relative a package name relative to {@code client}
     * @return the key, or {@code null} if no rule applies
     */
    private static String clientKey(String relative) {
        String key = relative;
        while (!key.isEmpty()) {
            if (CLIENT_RULES.containsKey(key)) {
                return key;
            }
            int dot = key.lastIndexOf('.');
            if (dot < 0) {
                return null;
            }
            key = key.substring(0, dot);
        }
        return relative.isEmpty() ? "" : null;
    }

    /**
     * Returns whether a list of rule entries allows a package.
     *
     * @param entries the entries, or {@code null} for none
     * @param target the package, in the same form as the entries
     * @return whether an entry allows it
     */
    private static boolean allows(List<String> entries, String target) {
        if (entries == null) {
            return false;
        }
        for (String entry : entries) {
            boolean matches = entry.startsWith("=")
                    ? target.equals(entry.substring(1))
                    : target.equals(entry) || target.startsWith(entry + ".");
            if (matches) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds the client rules to a dependency graph. An entry leads to every key it allows; a
     * layer's use of itself is no edge, since a layer may use its own packages.
     *
     * @param graph the graph to add to
     */
    private static void addClientRules(Map<String, Set<String>> graph) {
        for (Map.Entry<String, List<String>> rule : CLIENT_RULES.entrySet()) {
            Set<String> targets = graph.computeIfAbsent("client:" + rule.getKey(), key -> new HashSet<>());
            for (String key : CLIENT_RULES.keySet()) {
                if (!key.equals(rule.getKey()) && !key.isEmpty() && allows(rule.getValue(), key)) {
                    targets.add("client:" + key);
                }
            }
        }
    }

    /**
     * Returns the rule for dependencies on other top-level packages that applies to a package:
     * the rule of the longest key that is the package or one of its parent packages.
     *
     * @param relative a package name relative to the root package
     * @return the allowed packages, or {@code null} if no rule applies
     */
    private static List<String> crossRuleFor(String relative) {
        String key = relative;
        while (true) {
            List<String> rule = TOP_LEVEL_RULES.get(key);
            if (rule != null) {
                return rule;
            }
            int dot = key.lastIndexOf('.');
            if (dot < 0) {
                return null;
            }
            key = key.substring(0, dot);
        }
    }

    /**
     * Finds a cycle in a directed graph.
     *
     * @param graph the targets of each node
     * @return the nodes of a cycle, or an empty list if there is none
     */
    private static List<String> findCycle(Map<String, Set<String>> graph) {
        Set<String> done = new HashSet<>();
        for (String start : graph.keySet()) {
            List<String> path = new ArrayList<>();
            List<String> cycle = findCycleFrom(start, graph, path, done);
            if (!cycle.isEmpty()) {
                return cycle;
            }
        }
        return List.of();
    }

    /**
     * Searches depth first for a cycle reachable from a node.
     *
     * @param node the node to search from
     * @param graph the targets of each node
     * @param path the nodes on the current search path
     * @param done nodes from which no cycle is reachable
     * @return the nodes of a cycle, or an empty list if there is none
     */
    private static List<String> findCycleFrom(String node, Map<String, Set<String>> graph, List<String> path,
                                              Set<String> done) {
        int index = path.indexOf(node);
        if (index >= 0) {
            List<String> cycle = new ArrayList<>(path.subList(index, path.size()));
            cycle.add(node);
            return cycle;
        }
        if (done.contains(node)) {
            return List.of();
        }
        path.add(node);
        for (String target : graph.getOrDefault(node, Set.of())) {
            List<String> cycle = findCycleFrom(target, graph, path, done);
            if (!cycle.isEmpty()) {
                return cycle;
            }
        }
        path.removeLast();
        done.add(node);
        return List.of();
    }

    /**
     * Returns a package name relative to the root package, such as {@code model.track}.
     *
     * @param packageName a fully qualified package name
     * @return the relative name, or {@code ""} for the root package
     */
    private static String relative(String packageName) {
        return packageName.equals(ROOT_PACKAGE) ? "" : packageName.substring(ROOT_PACKAGE.length() + 1);
    }

    /**
     * Returns the top-level package of a relative package name.
     *
     * @param relative a package name relative to the root package
     * @return its first segment
     */
    private static String topLevel(String relative) {
        int dot = relative.indexOf('.');
        return dot < 0 ? relative : relative.substring(0, dot);
    }

    /**
     * Returns a relative package name without its top-level package.
     *
     * @param relative a package name relative to the root package
     * @return the rest of the name, or {@code ""} for a top-level package
     */
    private static String inner(String relative) {
        int dot = relative.indexOf('.');
        return dot < 0 ? "" : relative.substring(dot + 1);
    }

    /**
     * Joins two lists.
     *
     * @param first the first list
     * @param second the second list
     * @return a new list with the elements of both
     */
    private static List<String> concat(List<String> first, List<String> second) {
        List<String> result = new ArrayList<>(first);
        result.addAll(second);
        return List.copyOf(result);
    }

    /**
     * Joins a top-level package and a package inside it.
     *
     * @param top the top-level package name
     * @param inner the package name relative to it, which may be empty
     * @return the package name relative to the root package
     */
    private static String join(String top, String inner) {
        return inner.isEmpty() ? top : top + '.' + inner;
    }

    /**
     * Returns the folder or jar a class was loaded from.
     *
     * @param type the class
     * @return the location
     */
    private static URL location(Class<?> type) {
        return type.getProtectionDomain().getCodeSource().getLocation();
    }

    /**
     * Where a library may be used.
     *
     * @param library the library's name, for messages
     * @param names matches the library's fully qualified names
     * @param allowedIn the packages, relative to the root package, that may use it, with their
     *                  subpackages
     */
    private record LibraryRule(String library, Pattern names, List<String> allowedIn) {

        /**
         * Creates a rule from a regular expression.
         *
         * @param library the library's name
         * @param names a regular expression for the library's fully qualified names
         * @param allowedIn the packages that may use it
         */
        LibraryRule(String library, String names, List<String> allowedIn) {
            this(library, Pattern.compile(names), List.copyOf(allowedIn));
        }
    }
}
