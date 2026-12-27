# Coding specification

This page settles how code in this repository is structured, formatted, linted, commented and tested. Tools enforce what a tool can check, and a failed check fails the change. The [principles](docs/principles.md) come first; this page only adds what they do not say.

## Structure

1. A module is an owner in `.hull/map.toml`. Every file has exactly one owner.
2. An owner may use another owner only through a dependency the map names, and only through names that owner declares public.
3. The build and `internal` hold these borders, except where one module hands another on. The structure check only compares what the map declares.
4. Owners are added when a milestone needs them, never ahead of time. Adding an owner, a dependency or a budget needs the project reviewer's signed approval.
5. Size is counted in Hull tokens, never in lines. A budget grows only with a milestone.
6. One implementation serves one role. Extend it by composition: a parameter, a slot, a data field or a sealed case. Never add a second way or a subclass tree.

## Order of work

1. Write the contract first: what the part is given, what it reports, what is always true, what it relies on, and how we know.
2. Then the algorithm, with its proof or its check, still on paper.
3. Then the code, shown to match it.
4. Logic that can be proven is a small pure function from state and event to new state, with no clock, no Android and no hidden state.
5. An assumption about outside code, such as Compose, Android or the media player, is written down, handled in one place, and tested once on a device.
6. A fix starts with the model: why does it allow the bad state, and what is the smallest change that makes it impossible?
7. A fix that adds state says why the model cannot absorb the case.

## Formatting

Formatting is never discussed in review. A formatter decides, and the check fails on any difference.

| Files                | Tool            | Settings                                               |
| -------------------- | --------------- | ------------------------------------------------------ |
| Kotlin               | ktfmt           | Kotlin style, 100 columns                              |
| Markdown, YAML, JSON | Prettier        | Defaults, prose is not rewrapped                       |
| Everything           | `.editorconfig` | UTF-8, line feeds, a final newline, no trailing spaces |

The ktfmt and Prettier checks run in CI. The ktfmt version is pinned in `gradle/libs.versions.toml`.

## Linting

1. Kotlin is linted with detekt, and Android modules also with Android Lint. Both run with warnings as errors.
2. A finding is fixed, or the rule changes for everyone with a reason. There are no baselines, no suppressions and no ignored findings.
3. A rule of this page that a tool can check becomes a lint rule, so the rule cannot drift from its check.
4. Android Lint's four checks for newer releases are off for every module: versions are pinned, and a release elsewhere must not fail an unchanged tree.

## Comments

1. A comment says why, never what. Code that needs a comment to say what it does is rewritten.
2. A comment sits next to the code it explains. It never describes how another file or module works, because that goes stale unnoticed.
3. A public name of an owner carries one or two lines that state its contract and point at the owner's page.
4. An assumption about outside code is marked where it is handled, with the name of the test that covers it.
5. No commented-out code and no change history in comments. A note about unfinished work names its issue.

## Tests

1. Logic is proven by running the real function through every order of events its contract allows, not a model of it.
2. Device tests cover the listed assumptions about outside code and a small set of journeys. They do not repeat what a proof already covers.
3. An owner's tests may not be larger than its production code, in tokens.
4. Speed and memory are measured at real scale: libraries of 13,000 to 50,000 tracks and queues of a million entries, on a build that is not debuggable.
5. What must be felt is judged by hand on a phone. Its contract says how it is judged, and no number is invented for it.

## Changes

1. One change does one thing and names the principle or rule it falls under.
2. A change reports what it removed as well as what it added.
3. A change updates the pages of the owners it touches in the same commit.
4. Every check passes before a change lands: structure, formatting, linting and tests.
