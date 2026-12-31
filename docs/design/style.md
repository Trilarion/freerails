# Code, Comment, and Documentation Style

This document describes how code, comments, and documentation of FreeRails are written. The other
guidelines for the development work, such as for tests, errors, and git, are in
[AGENTS.md](../../AGENTS.md).

## Code

- Follow the conventions of the nearby code.
- Prefer `Math.clamp()` over nested `Math.max()`/`Math.min()` when constraining a value to a range.

## Comments

- Add concise Javadoc to every class and every method, including private classes and methods, in
  newly written or generated Java code.
- Add a brief one-line comment before longer logical code sections when their purpose is not
  obvious.

## Tests

- Write tests with JUnit Jupiter. Name new ones after the behavior, such as
  `stoppedTrainLetsOthersPass`, without the prefix `test` that older tests have.
- The message of an assertion is the last argument. Give one where the values alone do not say what is
  wrong.

## Documentation

- Keep Markdown prose wrapped to roughly 80-100 characters so the source stays readable in
  editors, reviews, and git diffs.
- Never use tables in Markdown documentation, with no exceptions. Use lists instead, for example
  one item per row with the first column as the lead-in. Long table rows cannot be wrapped, which
  makes them hard to read and to diff.
