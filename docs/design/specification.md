# Specification

FreeRails is a railway strategy and management game. The player develops a railroad across
a changing landscape, connects places that need transport, and turns a small network into
a thriving business. The game aims for engaging strategic choices rather than a complete
or realistic simulation.

This document describes the intended player experience and game rules. It focuses on what
players can do and how the world responds, not on how the game is implemented.

This document is the authoritative game design for FreeRails. The screens and controls are
described in [user_interface.md](user_interface.md), and how the game is built is described in
the [development overview](overview.md). The descriptions of *Railroad Tycoon*
([inspiration_railroad_tycoon_1.md](inspiration_railroad_tycoon_1.md)) and *Railroad
Tycoon II* ([inspiration_railroad_tycoon_2.md](inspiration_railroad_tycoon_2.md)) are
sources of inspiration only and are not binding; where they differ, this document applies.

## Design goals

- Make building and operating a railroad the heart of play: players choose
where to invest, which places to serve, and how to grow their network.
- Offer a rich set of connected systems. Geography shapes construction;
stations connect local supply and demand to the network; trains turn routes into services;
and company finances reward or constrain expansion.
- Give players room to pursue different strategies, from careful service
planning to rapid expansion and competition with other railroads.
- Keep the rules understandable and the world legible, while leaving
interesting trade-offs for players to discover.

## The world and the passage of time

The world is a map of square tiles representing a broad region. Terrain, settlements,
resources, and industries vary across maps and scenarios, giving each network different
opportunities and construction challenges. Maps may range from compact tutorial settings
to large regional landscapes.

Game time is abstracted so that a relatively short play session can represent the
development of a railroad over many years. The economy and the world change as time
passes, creating new opportunities and changing the value of existing services.

Every new or loaded game starts paused, so that the players can look around before time runs.
The host starts the clock and chooses its speed.

## Building a railroad

Players extend their network by acquiring rights of way and building track. Terrain
affects the expense and difficulty of construction. Track can be improved, removed, and
extended from the existing network; bridges and tunnels allow routes through otherwise
difficult terrain. Building and upgrading require investment, while track and trains carry
ongoing costs.

Track construction is charged at the selected track type's price plus the terrain's
right-of-way cost, both for the length of the track. The right-of-way cost is low on open land,
higher on farms, at industries, and in settlements, and highest on difficult terrain: jungle,
rivers, and hills, with mountains the most expensive. Bridges and tunnels pay it in addition to
their own price. It is paid once, when track is added: changing the type of track or building a
station on it does not pay it again, and removing track does not refund it. It is therefore an
expense and not part of the track value on the balance sheet. While the player plans track, the
game shows the total cost and the part of it that is the right-of-way. Industry construction has
a separate terrain-specific build cost.

Track is shared infrastructure with limited capacity. Trains must contend for available
routes, but a train that has stopped should not permanently prevent other trains from
moving. Route planning therefore balances direct connections, construction cost, terrain,
and the traffic the network can carry.

A section between two tiles carries one moving train on single track, and two if the track on
both tiles is double. It does not matter who owns the trains or the track. A train that finds
the next section full stops and goes on as soon as there is room. Stopped trains take up no
room, so trains that meet head-on pass each other after a short stop.

If several trains want the same section at once, the priority services go first, whoever owns
the trains and the track. Players decide for each of their trains whether it is one. Among the
priority services and among the other trains, moving trains go before stopped ones, and the
players take turns at going first. Priority does not stop a train that is already on the
section, nor does it keep track free for a train that is still on its way. Trains of different players only meet
if the rules of the scenario allow connecting to other players' track.

## Stations, cargo, and train services

Stations gather the goods and passengers produced or needed in the surrounding area. Their
service area and local development determine the traffic available to a railroad. The
three station types cover a square around the station: a depot 3×3 tiles, a station 5×5,
and a terminal 7×7. Stations must be placed so their service areas do not overlap, not
even with the stations of other players. Players can upgrade their own stations in place to a
larger type if the larger service area overlaps no other station. The station keeps its name,
its waiting cargo, and its engine shop, and serves the larger area from then on. An upgrade costs
the same as building the larger type on that track.

The first station near a city has the name of the nearest city. Further ones add Junction, Siding,
North, East, South, or West, in this order, and then Station #8 and so on, so that no two stations have
the same name, not even those of different players. On a map without cities, a station is called
Central Station with its number.

Every tile in the service area adds its production to the station's supply. Demand needs a
minimum of development: a station demands a cargo once its area holds enough tiles that
consume it, for example two city tiles or four village tiles for passengers, mail, and
manufactured goods, or any mix of the two that adds up (one city and two village tiles).
A single industry tile that processes a cargo is enough for the station to demand that
cargo. Each terrain type states how many of its tiles are needed per cargo.

Separate engine shops can be built at
stations to construct trains; other station improvements can improve operations,
maintenance, storage, and the return on selected cargo.

The world produces and consumes a variety of cargo, including passengers, mail, and
freight. Cargo types differ in their delivery needs: some benefit more from speed, while
others are suited to bulk transport. Cargo waits at stations for service and may lose
value or be wasted over time, so reliable routes and suitable station facilities matter.

Players build trains from engines and cargo-carrying wagons, then schedule services
between stations. A train loads and unloads where it stops, and its consist can be changed
at scheduled stations. Train performance depends on its engine, consist, cargo, and the
terrain along its route. Trains find routes automatically, with priority services
receiving precedence when routes are contested.

## Running a railroad

Delivering cargo earns revenue and connects the quality of a railroad's services to its
financial success. Players must balance expansion and improvements against construction,
operating, and maintenance costs. Changing economic conditions affect the cost of
investment and the terms of borrowing.

Companies can raise and repay bonds, issue and trade shares, and compete for control of
rival railroads. Gaining control can provide influence over a rival; complete acquisition
can combine its assets with the player's railroad. Financing and competition provide
alternatives to growth through construction alone, but they also create financial risk.

A railroad's share price follows its book value and its profit in the last year. Losses lower
the price, but it never falls below a small minimum. Shares change hands in bundles, and
buying a bundle raises the price while selling one lowers it, the more so for a railroad that
buys back or sells its own shares.

## A changing economy and landscape

Cities, industries, and resource-producing places respond over time to their economic
surroundings and to the traffic delivered by railroads. Settlements can grow or decline,
and the location and mix of economic activity can change. These changes affect where cargo
is available and where new connections may become worthwhile.

City growth is an explicit part of scenario design, not a universal rule. Scenarios can
enable yearly city expansion when it creates meaningful gameplay, or use static city
footprints after initial setup when cities serve only as destinations and cargo sources.

## Play against other railroads

Players may develop their railroad alone or compete with other human or
computer-controlled railroads. Every railroad should operate within the same game rules,
and competition should emerge from decisions about service, investment, and control of
companies rather than from separate rule sets.

The host chooses how many computer-controlled railroads a new game has. They belong to
historical or invented railroad moguls and start like every other railroad. No person can take
one over.

A railroad has a name of its own, apart from the name of its player. Each scenario lists names,
historical and invented, of which every railroad gets one at the start. Players can rename their
own railroad at any time during the game. The railroads of a game have different names.

### Difficulty

A difficulty level is a named preset of the conditions a game starts with, chosen when the
game is set up: the starting capital of a railroad, the economic climate at the start, the
interest rate of the bond a railroad is founded with, a factor that scales the revenue of
every delivery, and the number of computer-controlled railroads. A difficulty never gives a
railroad rules of its own: computer-controlled railroads do not earn more or pay less than
other railroads. The settings apply to the whole game and to every railroad alike, so a game
with several players has one difficulty for all of them.

### Joining, seats, and the host

A game belongs to a server, and a server runs one game at a time. Taking part is in two
steps: a person first logs on to the server, which gives them no railroad, and then joins
the game by taking a seat. Each seat is one railroad.

- A seat is open, held by a person who is logged on, or reserved for a person who lost
  the connection. A reserved seat keeps its railroad and stays theirs until the host
  releases it; nobody else may take it.
- Someone who joins a game in progress can only take an open seat. Joining never creates
  a railroad, so the host chooses at the start how many extra open seats the game has for
  latecomers. A seat also opens when its player leaves or the host releases it.
- A person is recognised by a token that the server gives them at their first log-on, not
  by a password or by their name. With the token they get their seat back after losing the
  connection, even after the server has restarted with a saved game. A saved game from
  before tokens loads with all seats open.
- A person may change their name at any time without logging on again; the name of their
  railroad changes with it.
- The host is a player like any other. Besides playing, the host starts, loads, and saves
  games, changes the game speed, releases seats, and kicks players. A kicked player may not
  take that seat again, but may take another open seat. A server has at most one host.
- Every railroad plays under the same rules, whoever the host is.

Multiplayer is described for players in the user manual.

## Visual and interaction style

The map is the main way players understand and shape the world. It should make terrain,
settlements, stations, track, and moving trains easy to distinguish, with enough regional
context to support planning and enough local detail to make construction and operations
clear.

The presentation should be readable and informative rather than ornamental. Important
changes in the railroad and its finances should be easy to recognize, and reports should
help players understand the state of their company and services without obscuring the
world.

Interaction should make planning feel direct. Players should be able to inspect the map,
choose an action, see clear feedback about its likely result, and confirm or cancel it
without losing their place. Invalid or unaffordable actions should be apparent before they
cause confusion. Mouse and keyboard input should both support common map and management
tasks, with consistent controls and locally available, localized help.

The icons of buttons, menus, and the status bar come from the Material Design Icons of
[Ikonli](https://kordamp.org/ikonli/), which the game already uses and prefers to drawing its
own: they look alike, stay sharp at every size, and follow the colors of their control. Their
names are shown as tooltips. Where the pack has no suitable icon, such as for building and
upgrading track and for the kinds of track, bridges, tunnels, and stations, the game draws its
own vector icons in the same style, and prefers that to images also in future cases. Images
remain only for the map. Should more icons of our own accumulate, an icon pack
of our own for Ikonli would be a good next step, so that they are used just like the Material
Design Icons.
