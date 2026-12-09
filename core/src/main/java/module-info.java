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
 * The core of FreeRails: the game model, moves, the client/server protocol, the game server, and
 * persistence. It has no user interface and needs no JavaFX, so it also runs as the headless
 * server ({@code freerails.app.ServerMain}). The desktop client in the {@code freerails.client}
 * module builds on it.
 */
module freerails.core {
    requires transitive org.tinylog.api;
    requires com.google.gson;
    // Gson creates the scenario objects, which have no no-argument constructor, through Unsafe.
    requires jdk.unsupported;
    // The tinylog provider is found as a service, so it must be part of the module graph.
    requires org.tinylog.impl;
    requires static org.jetbrains.annotations;

    exports freerails.app;
    exports freerails.io.savegame;
    exports freerails.io.scenario;
    exports freerails.model.cargo;
    exports freerails.model.city;
    exports freerails.model.citygrowth;
    exports freerails.model.construction;
    exports freerails.model.economy;
    exports freerails.model.economy.transaction;
    exports freerails.model.finance;
    exports freerails.model.finance.aggregator;
    exports freerails.model.finance.reporting;
    exports freerails.model.game;
    exports freerails.model.map;
    exports freerails.model.operations;
    exports freerails.model.player;
    exports freerails.model.routing;
    exports freerails.model.scenario;
    exports freerails.model.simulation;
    exports freerails.model.station;
    exports freerails.model.terrain;
    exports freerails.model.track;
    exports freerails.model.train;
    exports freerails.model.train.motion;
    exports freerails.model.train.schedule;
    exports freerails.model.world;
    exports freerails.move;
    exports freerails.move.automation;
    exports freerails.move.finance;
    exports freerails.move.game;
    exports freerails.move.generator;
    exports freerails.move.map;
    exports freerails.move.station;
    exports freerails.move.train;
    exports freerails.network;
    exports freerails.network.message;
    exports freerails.server;
    exports freerails.server.simulation;
    exports freerails.server.storage;
    exports freerails.util;
    exports freerails.util.collections;
    exports freerails.util.color;
    exports freerails.util.concurrent;
    exports freerails.util.geometry;
    exports freerails.util.graph;
    exports freerails.util.io;
    exports freerails.util.json;
    exports freerails.util.net;
    exports freerails.util.serialization;
    exports freerails.util.text;

    // Gson reads the scenario files into the private fields of these model types.
    opens freerails.io.scenario to com.google.gson;
    opens freerails.model.cargo to com.google.gson;
    opens freerails.model.city to com.google.gson;
    opens freerails.model.economy to com.google.gson;
    opens freerails.model.game to com.google.gson;
    opens freerails.model.terrain to com.google.gson;
    opens freerails.model.track to com.google.gson;
    opens freerails.model.train to com.google.gson;
    opens freerails.util to com.google.gson;
    opens freerails.util.geometry to com.google.gson;
}
