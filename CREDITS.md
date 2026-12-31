# Credits

The software by others that FreeRails uses, with its authors and licenses. The versions are those of
December 2026; `gradle/libs.versions.toml` has the current ones. The licenses are given as
[SPDX identifiers](https://spdx.org/licenses/).

The authors of the graphics and sounds and their licenses are in the files `licenses.info`, see
[docs/design/artwork.md](docs/design/artwork.md), and those of the earlier FreeRails projects in the
[project history](docs/manual/history.md).

## In the packages

The packages contain the texts of these licenses in the folder `licenses`: `Apache-2.0.txt`, and in
`javafx` those of JavaFX, also for the libraries for JPEG images and OpenGL that it includes.

- **[JavaFX](https://openjfx.io/) 21.0.6** — by the OpenJFX project. License:
  `GPL-2.0-only WITH Classpath-exception-2.0`. Only in the desktop application.
- **[Gson](https://github.com/google/gson) 2.15.0** — by Google. License: `Apache-2.0`. It brings the
  annotations of [Error Prone](https://errorprone.info/) 2.50.0, also by Google and under `Apache-2.0`.
- **[tinylog](https://tinylog.org/) 2.8.1** — by Martin Winandy. License: `Apache-2.0`.
- **[Ikonli](https://github.com/kordamp/ikonli) 12.4.0** — by Andres Almiray. License: `Apache-2.0`. Only
  in the desktop application.
- **[Material Design Icons](https://pictogrammers.com/library/mdi/)**, as part of Ikonli — by
  Pictogrammers. License: `Apache-2.0`. Only in the desktop application.

The native packages also contain a Java runtime. It comes from the JDK that builds them; for OpenJDK
the license is `GPL-2.0-only WITH Classpath-exception-2.0`.

## Only for building and testing

- **[Gradle](https://gradle.org/) 9.9.4** — by Gradle Inc. License: `Apache-2.0`. Its wrapper is part of the
  repository.
- **[JavaFX Gradle plugin](https://github.com/openjfx/javafx-gradle-plugin) 0.1.0** — by Gluon. License:
  `BSD-3-Clause`.
- **[JetBrains annotations](https://github.com/JetBrains/java-annotations) 26.1.0** — by JetBrains. License:
  `Apache-2.0`.
- **[JUnit](https://junit.org/) 6.1.3** — by the JUnit team. License: `EPL-2.0`.
- **[JaCoCo](https://www.jacoco.org/jacoco/) 0.8.15** — by the JaCoCo team. License: `EPL-2.0`. It comes
  with Gradle and reports the test coverage.
- **[ArchUnit](https://github.com/TNG/ArchUnit) 1.5.1** — by TNG Technology Consulting. License:
  `Apache-2.0`, with parts under `BSD-3-Clause`.
- **[Sphinx](https://www.sphinx-doc.org/)** — by the Sphinx team. License: `BSD-2-Clause`. It builds the
  player manual.
- **[MyST-Parser](https://github.com/executablebooks/MyST-Parser)** — by the Executable Book Project.
  License: `MIT`. It lets Sphinx read Markdown.
