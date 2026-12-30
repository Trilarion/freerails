# FreeRails

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE.txt)

FreeRails is an open-source railway strategy and management game inspired by the famous Sid Meier's strategy games
*Railroad Tycoon* and *Railroad Tycoon II* from the 1990s. Turn a growing rail network into a business: choose
where to build, which services to run, and how to invest as the world and the economy change. FreeRails takes that strategic
foundation as inspiration for an independent open-source railway management game in the spirit of its predecessors.

Building and operating a railroad company is at the heart of play, with connected choices around terrain, track and stations
placement, cargo, train services, company finances, and competition. FreeRails aims for engaging strategic decisions rather
than realistic simulation, and for rules and presentation that make the complexity of a railroad easy to understand.

The project is written in Java and includes a desktop client and game server; development is ongoing.

The project continues a long-running series of FreeRails and Railz projects. Read the [project history](docs/manual/history.md)
for background.

![FreeRails with a railroad on the map and the list of its stations](docs/images/screenshot.jpg)

## Build and run

Install a JDK, version 21 or newer, and run this in the folder of the repository:

```shell
./gradlew :client:run
```

On Windows, use `.\gradlew.bat :client:run`. The [development guide](docs/design/overview.md#build-and-run)
describes everything else, such as the tests and the packages.

## Documentation

- [Player manual](docs/manual/manual.md), also in the game under Help > Manual
- [Game Design specification](docs/design/specification.md)
- [Development guide](docs/design/overview.md)
- [Project history](docs/manual/history.md)
- [Release downloads](https://github.com/Trilarion/freerails/releases)

## Contributing

Bug reports and feature requests can be opened in the [issue tracker](https://github.com/Trilarion/freerails/issues).
Contributions are welcome via [pull requests](https://github.com/Trilarion/freerails/pulls).

## License

The code of FreeRails is distributed under the
[GNU General Public License, version 3 or later](LICENSE.txt). The graphics and sounds have their own
licenses, recorded in the files `licenses.info`; see [Artwork](docs/design/artwork.md). The [credits](CREDITS.md) list the libraries by others.
