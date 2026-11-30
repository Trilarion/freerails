FreeRails documentation
=======================

- `specification.md` — the game design document; authoritative for the game's rules
  and player experience.
- `development.md` — the development guide; authoritative for architecture, code style,
  repository layout, and build.
- `inspiration_railroad_tycoon_1.md` and `inspiration_railroad_tycoon_2.md` —
  descriptions of *Railroad Tycoon* (1990) and *Railroad Tycoon II* (1998) used as
  inspiration; not binding for FreeRails.
- `user` — the player manual.

The user manual pages are written in Markdown and built with Sphinx into HTML using
MyST. The development documents are also written in Markdown but not intended to be
converted. Keep Markdown source wrapped to roughly 80-100 characters so it remains
easy to read in editors and diff views.

Install the documentation dependencies with:

    python -m pip install -r requirements.txt

Build the HTML documentation from the docs/user directory with:

    python -m sphinx -M html . _build

The project dictionary is in the dictionary folder; see its README there.