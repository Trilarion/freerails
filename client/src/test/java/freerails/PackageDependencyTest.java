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

import freerails.client.audio.Sound;
import junit.framework.TestCase;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks the package dependency rules of the production code, as documented in
 * {@code docs/design/overview.md} (top-level packages and libraries),
 * {@code docs/design/architecture_core.md}, and {@code docs/design/architecture_client.md}. The
 * rules below mirror those documents; change both together.
 *
 * <p>The test reads the Java sources under {@code src/main/java/freerails} of the client project and of the core project. A source file
 * depends on another FreeRails package when its code names a class of that package fully
 * qualified, which includes imports, or when a Javadoc reference such as {@code @link},
 * {@code @see}, or {@code @throws} does. Plain comment text and string literals are ignored.
 * Unlike a check of the compiled classes, this also finds uses of compile-time constants,
 * which the compiler copies into the using class.
 */
public class PackageDependencyTest extends TestCase {

    /** The source roots of the production code: the client project and the core project. */
    private static final List<Path> SOURCE_ROOTS = List.of(
            Path.of("src", "main", "java"), Path.of("..", "core", "src", "main", "java"));
    private static final String ROOT_PACKAGE = "freerails";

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

        List<String> clientLayers = List.of("concurrent", "settings", "audio", "format", "session", "service", "render", "runtime",
                "viewmodel", "view");
        // The composition root wires all layers.
        CLIENT_RULES.put("", clientLayers);
        CLIENT_RULES.put("concurrent", List.of());
        CLIENT_RULES.put("audio", List.of());
        CLIENT_RULES.put("format", List.of());
        CLIENT_RULES.put("settings", List.of());
        CLIENT_RULES.put("session", List.of("concurrent"));
        // Root package: documentation only.
        CLIENT_RULES.put("service", List.of());
        CLIENT_RULES.put("service.host", List.of());
        CLIENT_RULES.put("service.construction", List.of("concurrent", "session"));
        CLIENT_RULES.put("service.game", List.of("concurrent", "session"));
        CLIENT_RULES.put("service.notification", List.of("concurrent", "session", "audio", "format"));
        // The graphics of a game; "=" allows a package without its subpackages.
        CLIENT_RULES.put("render", List.of("render.asset", "render.tile", "render.track"));
        CLIENT_RULES.put("render.asset", List.of());
        CLIENT_RULES.put("render.tile", List.of("render.asset"));
        CLIENT_RULES.put("render.track", List.of("render.asset"));
        CLIENT_RULES.put("render.map", List.of("=render", "render.asset", "render.tile", "render.track",
                "service.construction"));
        CLIENT_RULES.put("render.map.detail", List.of("=render", "render.asset", "render.track", "=render.map",
                "service.construction"));
        CLIENT_RULES.put("render.map.overview", List.of("=render.map"));
        CLIENT_RULES.put("render.frame", List.of("=render.map", "render.map.detail"));
        CLIENT_RULES.put("runtime", List.of("concurrent", "audio", "session", "service", "render"));
        CLIENT_RULES.put("viewmodel", List.of("runtime", "concurrent", "settings", "audio", "format", "session", "service", "render", "viewmodel"));
        // Views reach the game only through view models; they use service and render types.
        CLIENT_RULES.put("view", List.of("concurrent", "settings", "audio", "service", "render", "viewmodel", "view"));
    }

    /** A fully qualified FreeRails class name or wildcard; group 1 is the package name. */
    private static final Pattern FREERAILS_REFERENCE =
            Pattern.compile("\\b(freerails(?:\\.[a-z_][a-z0-9_]*)*)\\.(?:[A-Z]\\w*|\\*)");
    /** The target of a Javadoc reference tag. */
    private static final Pattern JAVADOC_REFERENCE =
            Pattern.compile("(?:\\{@link(?:plain)?|\\{@value|@see|@throws|@exception)\\s+([\\w.]+)");
    private static final Pattern PACKAGE_DECLARATION = Pattern.compile("^package\\s+([\\w.]+)\\s*;", Pattern.MULTILINE);
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)", Pattern.MULTILINE);

    /**
     * Tests that every reference between FreeRails packages follows the package rules.
     */
    public void testPackageDependenciesFollowTheRules() {
        List<String> violations = new ArrayList<>();
        for (SourceFile source : readSources()) {
            for (String target : source.referencedPackages) {
                String problem = checkDependency(source.packageName, target);
                if (problem != null) {
                    violations.add(source.className + " -> " + target + ": " + problem);
                }
            }
        }
        assertNoViolations("Package dependency rules are broken", violations);
    }

    /**
     * Tests that every package with inner rules is listed in them and that no rule names a
     * package that does not exist, so that the rules and the packages stay in step.
     */
    public void testRulesMatchThePackages() {
        Set<String> packages = new TreeSet<>();
        for (SourceFile source : readSources()) {
            packages.add(source.packageName);
        }
        List<String> violations = new ArrayList<>();
        for (Map.Entry<String, Map<String, List<String>>> entry : INNER_RULES.entrySet()) {
            String top = entry.getKey();
            for (String ruled : entry.getValue().keySet()) {
                if (!packages.contains(qualify(top, ruled))) {
                    violations.add("Rule for missing package " + qualify(top, ruled));
                }
            }
        }
        for (String ruled : CLIENT_RULES.keySet()) {
            if (!packages.contains(qualify("client", ruled))) {
                violations.add("Client rule for missing package " + qualify("client", ruled));
            }
        }
        for (String top : TOP_LEVEL_RULES.keySet()) {
            if (!packages.contains(qualify(top, ""))
                    && packages.stream().noneMatch(name -> name.startsWith(qualify(top, "") + "."))) {
                violations.add("Rule for missing top-level package " + qualify(top, ""));
            }
        }
        assertNoViolations("Package rules and packages differ", violations);
    }

    /**
     * Tests that the rules allow no dependency cycle, so code that follows them has none.
     */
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
        assertTrue("The package rules allow the cycle " + cycle, cycle.isEmpty());
    }

    /**
     * Tests the architectural decision that a local and a remote server are treated equally: a
     * client reaches every server only through the protocol in {@code network}, so no code of the
     * client or the protocol names a type of {@code freerails.server}, in code or in a qualified
     * name. Only the application, which starts a local server, and the I/O layer, which
     * implements its storage, may.
     */
    public void testOnlyTheApplicationAndStorageNameTheServer() {
        Pattern serverName = Pattern.compile("\\bfreerails\\.server\\b");
        List<String> violations = new ArrayList<>();
        for (SourceFile source : readSources()) {
            String top = topLevel(relative(source.packageName));
            if (top.equals("client") || top.equals("network")) {
                Matcher matcher = serverName.matcher(source.code);
                if (matcher.find()) {
                    violations.add(source.className + " names freerails.server; a client uses a server"
                            + " only through the protocol");
                }
            }
        }
        assertNoViolations("The local server is not treated like a remote one", violations);
    }

    /**
     * Tests that each library is used only where {@link #LIBRARY_RULES} allows it, and that
     * {@code util} uses no libraries outside the JDK except the JetBrains annotations, and Gson
     * only in {@code util.json}.
     */
    public void testLibraryUseFollowsTheRules() {
        List<String> violations = new ArrayList<>();
        for (SourceFile source : readSources()) {
            String relativePackage = relative(source.packageName);
            for (LibraryRule rule : LIBRARY_RULES) {
                if (rule.allowedIn().stream().anyMatch(allowed -> relativePackage.equals(allowed)
                        || relativePackage.startsWith(allowed + "."))) {
                    continue;
                }
                Matcher matcher = rule.names().matcher(source.code);
                Set<String> found = new TreeSet<>();
                while (matcher.find()) {
                    found.add(matcher.group());
                }
                for (String name : found) {
                    violations.add(source.className + " uses " + name + " (" + rule.library()
                            + " is only for " + String.join(", ", rule.allowedIn()) + ")");
                }
            }
            if ("util".equals(topLevel(relativePackage))) {
                Matcher matcher = IMPORT.matcher(source.code);
                while (matcher.find()) {
                    String imported = matcher.group(1);
                    boolean allowed = imported.startsWith("java.") || imported.startsWith("javax.")
                            || imported.startsWith(ROOT_PACKAGE + ".")
                            || imported.startsWith("org.jetbrains.annotations.")
                            || imported.startsWith("com.google.gson.")
                            && source.packageName.equals(ROOT_PACKAGE + ".util.json");
                    if (!allowed) {
                        violations.add(source.className + " imports " + imported);
                    }
                }
            }
        }
        assertNoViolations("Library use rules are broken", violations);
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
        path.remove(path.size() - 1);
        done.add(node);
        return List.of();
    }

    /**
     * Reads and analyzes all production source files.
     *
     * @return the analyzed source files
     */
    private static List<SourceFile> readSources() {
        List<SourceFile> sources = new ArrayList<>();
        for (Path sourceRoot : SOURCE_ROOTS) {
            Path root = sourceRoot.resolve(ROOT_PACKAGE);
            assertTrue("Missing source directory " + root, Files.isDirectory(root));
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(path -> path.toString().endsWith(".java"))
                        .filter(path -> !path.getFileName().toString().equals("module-info.java"))
                        .sorted()
                        .map(PackageDependencyTest::readSource)
                        .forEach(sources::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return sources;
    }

    /**
     * Reads one source file and collects the FreeRails packages it references.
     *
     * @param path the source file
     * @return the analyzed source file
     */
    private static SourceFile readSource(Path path) {
        String text;
        try {
            text = Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        StringBuilder code = new StringBuilder();
        StringBuilder comments = new StringBuilder();
        splitCodeAndComments(text, code, comments);

        Matcher packageMatcher = PACKAGE_DECLARATION.matcher(code);
        assertTrue("Missing package declaration in " + path, packageMatcher.find());
        String packageName = packageMatcher.group(1);
        String fileName = path.getFileName().toString();
        String className = packageName + "." + fileName.substring(0, fileName.length() - ".java".length());

        Set<String> referenced = new TreeSet<>();
        Matcher codeMatcher = FREERAILS_REFERENCE.matcher(code);
        while (codeMatcher.find()) {
            referenced.add(codeMatcher.group(1));
        }
        Matcher javadocMatcher = JAVADOC_REFERENCE.matcher(comments);
        while (javadocMatcher.find()) {
            Matcher referenceMatcher = FREERAILS_REFERENCE.matcher(javadocMatcher.group(1));
            if (referenceMatcher.lookingAt()) {
                referenced.add(referenceMatcher.group(1));
            }
        }
        referenced.remove(packageName);
        return new SourceFile(className, packageName, code.toString(), referenced);
    }

    /**
     * Separates Java source text into code, with string and character literals emptied, and
     * the text of its comments.
     *
     * @param text the source text
     * @param code receives the code
     * @param comments receives the comment text
     */
    private static void splitCodeAndComments(String text, StringBuilder code, StringBuilder comments) {
        int i = 0;
        int length = text.length();
        while (i < length) {
            char c = text.charAt(i);
            if (text.startsWith("//", i)) {
                int end = text.indexOf('\n', i);
                end = end < 0 ? length : end;
                comments.append(text, i + 2, end).append('\n');
                code.append('\n');
                i = end + 1;
            } else if (text.startsWith("/*", i)) {
                int end = text.indexOf("*/", i + 2);
                end = end < 0 ? length : end;
                comments.append(text, i + 2, end).append('\n');
                code.append(' ');
                i = end + 2;
            } else if (text.startsWith("\"\"\"", i)) {
                int end = text.indexOf("\"\"\"", i + 3);
                end = end < 0 ? length : end;
                code.append("\"\"");
                i = end + 3;
            } else if (c == '"' || c == '\'') {
                int end = i + 1;
                while (end < length && text.charAt(end) != c) {
                    end += text.charAt(end) == '\\' ? 2 : 1;
                }
                code.append(c).append(c);
                i = end + 1;
            } else {
                code.append(c);
                i++;
            }
        }
    }

    /**
     * Fails with all violations, one per line, if there are any.
     *
     * @param message the failure message
     * @param violations the violations found
     */
    private static void assertNoViolations(String message, List<String> violations) {
        if (!violations.isEmpty()) {
            fail(message + ":\n  " + String.join("\n  ", violations));
        }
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
     * Returns the fully qualified name of a package inside a top-level package.
     *
     * @param top the top-level package
     * @param inner the package relative to the top-level package, or {@code ""}
     * @return the fully qualified package name
     */
    private static String qualify(String top, String inner) {
        return ROOT_PACKAGE + "." + top + (inner.isEmpty() ? "" : "." + inner);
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
     * A production source file and the FreeRails packages it references.
     *
     * @param className fully qualified name of the file's top-level class
     * @param packageName the file's package
     * @param code the code without comments and literal contents
     * @param referencedPackages the other FreeRails packages it references
     */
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

    private record SourceFile(String className, String packageName, String code, Set<String> referencedPackages) {
    }
}
