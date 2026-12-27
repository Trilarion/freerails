FreeRails documentation
=======================

- `design/specification.md` — the game design document; authoritative for the game's rules
  and player experience.
- `design/user_interface.md` — the intended design of the screens and controls.
- `design/overview.md` — the development guide and entry point to the design documents;
  authoritative for repository layout, package dependencies, code style, the development
  environment, and build.
- `design/architecture_core.md`, `design/architecture_client.md`, and
  `design/client_server.md` — the architecture of the core, the client, and how they work
  together.
- `design/open_questions.md` — planned features, known gaps, and undecided options.
- `design/artwork.md` — the graphics and sounds, their origins, and their licenses.
- `design/inspiration_railroad_tycoon_1.md` and `design/inspiration_railroad_tycoon_2.md` —
  descriptions of *Railroad Tycoon* (1990) and *Railroad Tycoon II* (1998) used as
  inspiration; not binding for FreeRails.
- `manual` — the player manual.

The player manual pages are written in Markdown and built with Sphinx into HTML using
MyST. The development documents are also written in Markdown but not intended to be
converted. Keep Markdown source wrapped to roughly 80-100 characters so it remains
easy to read in editors and diff views.

Install the documentation dependencies from the root of the repository with:

    python -m pip install -r docs/manual/requirements.txt

Build the player manual into `build/client/manual/html` with one of:

    python docs/manual/build.py
    ./gradlew :client:buildManual

The distributions of the desktop application contain the result; see
[Distributions](design/overview.md#distributions).

The project dictionary for spell checkers is spelling.dic in this folder.