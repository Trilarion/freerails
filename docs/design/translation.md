# Translation

The desktop client is available in English and German. This document describes where its texts
are, how the language is chosen, and how to translate.

## What is translated

- The texts of the client: windows, menus, dialogs, tool tips, and messages.
- The names of cargo, terrain, engines, track, and station types from the bundled scenarios. A
  name without a translation, such as one from a new scenario, is shown as the scenario has it.

These stay as they are:

- The names of cities, stations, people, railroads, scenarios, and saved games.
- Messages from the `core` project, such as why the server refuses a move, see
  [open_questions.md](open_questions.md#interaction).
- The player manual, the log, exceptions, and the command line of the server, which are English.

## The files

The texts are in `client/src/main/resources/freerails/client/i18n/`, in UTF-8:

- `messages.properties`: the English texts, the source of all translations. Comments above a text
  explain it to the translators.
- `messages_de.properties`: the German texts. A text that is missing there is shown in English.

The keys begin with the part of the user interface, such as `launcher.connect`. The keys of the
names from the scenarios are made from the English names: `Mfg. Goods` is `name.cargo.mfg_goods`.

## Rules for the texts

- A placeholder such as `{0}` stands for a value. A translation has the same placeholders as the
  English text, in any order.
- In a text with placeholders an apostrophe is written twice (`''`), because `MessageFormat` reads
  it. In a text without placeholders it is written once.
- Singular and plural are written as a choice: `{0,choice,1#another user|1<{0} other users}` uses
  the first text for one and the second for more.
- `\n` starts a new line.
- The German texts address the player with "du".

`TranslationFilesTest` checks these rules, that the code uses every text and no unknown one, and
that every name of the bundled scenarios has a text.

## Using texts in the code

- `Messages.text("key", values...)` of `freerails.client.i18n` returns a text. Write the key as a
  whole string, so that the test finds it.
- Never put a sentence together from pieces, as the order of the words differs between languages.
  Make it one text with placeholders.
- Do not keep a text in a constant, as the language is set when the application starts.
- `ScenarioNames` translates the names from the scenarios, only for display in the view models and
  views. The names also select images, colors, and icons, so the services and the renderers keep
  them in English.

## The language setting

The user chooses the language in the launcher or under Game > Options > Language: the language of
the system, English, or German. It is stored in the `ClientSettings` and takes effect at the next
start, when `ClientApplication` sets it before the first window opens, together with the default
locale of Java, so that numbers, dates, and the buttons of JavaFX fit to it. If the language of
the system has no translation, everything is English.

## Weblate

The translations are meant to be edited on [Hosted Weblate](https://hosted.weblate.org/), which
proposes changes as pull requests. The settings of the component are:

- File format: Java Properties (UTF-8)
- File mask: `client/src/main/resources/freerails/client/i18n/messages_*.properties`
- Monolingual base language file:
  `client/src/main/resources/freerails/client/i18n/messages.properties`
- Version control system: GitHub pull requests

## Adding a language

1. Add the file `messages_<language>.properties`, or let Weblate create it.
2. Add a constant to `freerails.client.settings.Language` with the name of the language in the
   language itself.
3. Look at the windows in the new language, as longer texts need more room.
