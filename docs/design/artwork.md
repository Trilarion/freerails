# Artwork

This document describes the history of the graphics, sounds, and maps of FreeRails and what is known
about their origins. The authors, sources, and licenses of the graphics and sounds are
recorded in the files `licenses.info`, see [Records of the licenses](#records-of-the-licenses). How
the images are laid out is described in `client/src/main/resources/freerails/client/graphics/README`,
and the tools that generate some of them in [overview.md](overview.md).

The origins were researched in December 2026 in the git history, which includes the imported
histories of the earlier projects, in the metadata of the files, and online. The person who
committed a file is not necessarily its author, so "added by" below does not mean "made by".
Names in parentheses are commits.

## Records of the licenses

The license of the code (`LICENSE.txt`) does not apply to the artwork. Each image and sound has an
entry in the `licenses.info` of its folder or of a folder above it:

- `client/src/main/resources/freerails/client/graphics`
- `client/src/main/resources/freerails/client/sounds`
- `client/src/jpackage`
- `docs/images`

The first two are also in the packages of the game. The entries are separated by an empty line and
have one field in each line:

- `Files` — the files, relative to the folder, separated by commas; `*` stands for any part of a
  name
- `Title` and `Author`
- `Source` — the address with the date of the download, `own work`, or commits of the git history
- `License` — an [SPDX identifier](https://spdx.org/licenses/), or a description if there is none
- `Changes`, `Permission` (who, when, and the words), and `Note` — only if needed

`ArtworkLicensesTest` checks the entries. A license is never assumed: artwork
without a known license is not added.

**Artwork that is drawn by our own tools or made for FreeRails is under CC0-1.0.** The GPL is meant
for code and does not suit artwork well. The tools themselves are code under the GPL.

## Graphics

The paths are relative to `client/src/main/resources/freerails/client/graphics`.

### Made for the current version

- `track` — drawn by `TrackTilesGenerator` (Gradle task `generateTrackTiles`), since 9b8f6dc9.
- `trains/overhead` — drawn by `TrainGenerator` (`generateTrains`), since 4dc0d2be. They replace
  the images Jason Owen (shannara256) contributed in 2004 (6e769b68).
- `trains/sideon` — drawn by `TrainSideViewGenerator` (`generateTrainSideViews`, also run by
  `generateTrains`), since December 2026.
- `cursor` — drawn by `CursorGenerator` (`generateCursors`), since 91fb251f.
- `app_icon` and the icons in `client/src/jpackage` — drawn by `AppIconGenerator`
  (`generateAppIcon`), since 96c1ccb8.
- `icons` — SVG files in the style of the Material Design Icons, but drawn for FreeRails
  (9efc3104, 0ff6ebbd).

They are under CC0-1.0. They were committed by Trilarion, with Claude as the co-author named in the
commits.

### Terrain

The terrain, towns, and industries of the main map are drawn by the code of the client
(`freerails.client.render.terrain`), since December 2026. There are no images of them.

They replace the tiles of 30 x 30 pixels that lindsal added in May 2003 (169820e8, ccef0247,
c9683ea8), most of them nearly the same as in the tileset of the C++ client from July 2001
(9f0301b8). Its commit calls it "Luke's new 30x30 tileset". Luke Lindsay announced it on the mailing
list: on 2001-06-27 he [planned](https://sourceforge.net/p/freerails/mailman/message/1508497/) to
adapt the terrain tiles of Freeciv and to draw simple industry and city graphics, on 2001-06-28 he
[wrote](https://sourceforge.net/p/freerails/mailman/message/1508502/) that Freeciv's tiles are under
the GPL, so his adaptations must be too, and on 2001-07-01 they were
[finished](https://sourceforge.net/p/freerails/mailman/message/1508505/). None of them is left.

### Other images

This one is not loaded by the code at present.

- `splash_screen.jpg` — a photograph by William Henry Jackson (1843-1942), made in what is now
  Pakistan in 1895 for the World's Transportation Commission. The source is the Library of Congress,
  [LCCN 2004707360](https://lccn.loc.gov/2004707360). It replaces a smaller copy without a recorded
  source, added by lindsal in October 2004 (4d73235f).

### Interface icons from libraries

The other icons of the interface are the
[Material Design Icons](https://pictogrammers.com/docs/general/license/) of Pictogrammers, which
puts the icons and fonts under the Apache License 2.0. They come with
[Ikonli](https://github.com/kordamp/ikonli), also under the Apache License 2.0, and are not files
of this repository. The Apache License 2.0 is compatible with version 3 of the GPL.

## Sounds

The files are in `client/src/main/resources/freerails/client/sounds`. They replace sounds of unknown
origin: lindsal added the former `buildtrack.wav`, `cash.wav`, `removetrack.wav`, and `whistle.wav`
in July 2004 (b101d6d9). The [credits](../manual/credits.md) in the manual name the authors for the
players.

They are from [Freesound](https://freesound.org/), downloaded as high-quality previews on 2026-12-29
and adapted. `traincrash.wav`, which is not used yet, replaces a sound from March 2005 (befb29dd).

## Maps

The maps and cities are data and not images, so they have no entry in a `licenses.info`. They are in
`core/src/main/resources/freerails/data/scenario`:

- `south_america_map.json` and `small_south_america_map.json` — converted in May 2018 (c673e526) from
  the images `south_america.png` and `small_south_america.png`. lindsal added the large one in
  February 2002 (8836c974) and the small one in August 2002 (4c5f2060). lindsal and rengalan
  changed the large one until April 2004, lindsal the small one until January 2005. What they were
  drawn from is not recorded, nor is a license of their own.
- `south_america_cities.json` and `small_south_america_cities.json` — converted in May 2018
  (b2d1d356) from XML files. The first list came with a patch by Scott Bennett in April 2003
  (66de6e7e), but had only placeholders with Australian names. rengalan replaced them with South
  American cities a few days later (f1c8e9a2) and added the list of the small map (5c946b6c). lindsal
  added more cities in October 2003 (8169ffb7) and corrected the small map in June 2004 (ea7aa9e0).
  No source of the positions is recorded.

The git history has no sign that the maps were copied from another work, but it does not rule it out.

## Removed artwork

These files are only in the git history. Do not bring them back:

- `graphics/explosion` — 15 frames of an explosion, added on 2005-03-03 (5ea92e4a). A note said that
  they came from [Robocode](https://robocode.sourceforge.io/), probably from before its first open
  source release. No permission to distribute them under the GPL is known, and the later licenses of
  Robocode, the Common Public License and the Eclipse Public License 1.0, are
  [not compatible with the GPL](https://www.gnu.org/licenses/license-list.html).
- `graphics/tycoon_.png` — a simple drawing of a man in a suit, added by lindsal in 2004, possibly
  traced from a portrait.
- The former side views of the wagons in `graphics/trains/sideon` — by Robert Tuck (76afb496,
  2003-12-12, and 2621e507). No statement about their license was found.
- The former side views of the engines, Grasshopper and Norris, in the same folder — silhouettes
  that look as if they were traced from a photograph or drawing. Neither author nor license known.
  lindsal added the first ones in May 2003 (8a12d568) and the last Norris in August 2003 (9a15737b);
  the last Grasshopper came with Jason Owen's patch (6e769b68, 2004-08-09).
- `graphics/selected_arrow.png` and `graphics/deselected_arrow.png` — added by lindsal on 2003-08-23
  (9a15737b) and changed two days later (52cbdb53). Neither author nor license known, and not used.
- `graphics/newspaper.png` — the "News Weekly" masthead, added by lindsal in December 2002
  (2834b811). Neither author nor license known, and not used. The code can draw it when there is a
  newspaper.
- `graphics/terrain/slums.png` — two of the [terrain tiles](#terrain) by Luke Lindsay, under the
  GPL, not used. The code will draw [slums](open_questions.md#slums) when they become a terrain
  type.
- The former `buildtrack.wav`, `cash.wav`, `removetrack.wav`, `traincrash.wav`, and `whistle.wav` in
  `sounds` — source unknown, replaced as described in [Sounds](#sounds).

## License history

- **FreeRails (2000-2005):** the first README says "GNU General Public License" without a version,
  and SourceForge lists GPL-2.0. Some source files say version 2 "or (at your option) any later
  version".
- **Railz (2004-2005):** GPL, listed as GPL-2.0 on SourceForge.
- **FreeRails2 (2007-2008) and Railz2 (2012-2014):** listed as GPL-2.0 on SourceForge.
- **Current project:** GPL-3.0 or later since December 2017 (e713f07e).

The artwork of the earlier projects can only be distributed under version 3 if it was available
under "any later version". The evidence above supports this but does not state it for the artwork.

See also the [project history](../manual/history.md).

## Adding artwork

New artwork needs a known license that allows distributing it with a GPL program, such as CC0, CC
BY, or CC BY-SA. The artwork is separate from the code, so its license does not have to be a license
for code. Own artwork is under CC0-1.0. Add the entry in `licenses.info` in the same commit. If the
license requires attribution, also add it to the [credits](../manual/credits.md) in the manual.
