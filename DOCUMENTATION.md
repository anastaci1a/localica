# Documentation guidelines

This page settles where documentation lives and how it is written. The structure check reads every Markdown file in the repository, and Prettier formats them.

## Where things live

| Place                    | Holds                                                                                   |
| ------------------------ | --------------------------------------------------------------------------------------- |
| `README.md`              | What the project is, where it stands, and where to read on                              |
| `docs/principles.md`     | The principles and the rules that follow from them                                      |
| `docs/<owner>.md`        | One page per owner: its contracts and what it offers                                    |
| `docs/opening.md`        | What opens over a page, as a part of the renderer                                       |
| `docs/glass_alert.md`    | How a dialog and a sheet lie, come and go, as a part of the glass skin                  |
| `docs/glass_buttons.md`  | Title, buttons in the header and over a page, and its edge, as a part of the glass skin |
| `docs/glass_controls.md` | How a switch and a slider look, as a part of the glass skin                             |
| `docs/glass_flight.md`   | How a menu comes out of its button, as a part of the glass skin                         |
| `docs/glass_presses.md`  | What a finger does to rows and buttons, as a part of the glass skin                     |
| `docs/loading.md`        | How a page and its pictures appear, as a part of the renderer                           |
| `docs/parts.md`          | The parts of the renderer and of the glass, and what each uses                          |
| `CODING.md`              | How code is structured, formatted, linted, commented and tested                         |
| `DOCUMENTATION.md`       | This page                                                                               |
| `AGENTS.md`              | How a person or a coding agent works here                                               |

Each fact has one home. Another page links to it instead of repeating it.

## An owner's page

Every owner in `.hull/map.toml` names one page. The page has these sections, in this order, and each holds real text.

| Section      | Holds                                                      |
| ------------ | ---------------------------------------------------------- |
| Purpose      | What the owner is for, and the contracts of its parts      |
| Usage        | How to use it, with at least one code example              |
| Interface    | Every command and public name, each written as inline code |
| Dependencies | Every owner it depends on, or "None"                       |
| Outputs      | What it produces or reports                                |

A contract inside Purpose has the same lines everywhere: its job, what it is given, what it can be, what it reports, what is always true, what it relies on, how it is proven and how it is judged. If "relies on" gets long, the part is cut in the wrong place.

A page is stamped after it was read against the owner's production code:

```sh
node .hull/hull.mjs stamp docs/<owner>.md
```

## How to write

1. Lead with the outcome or the decision. Explain the model before the behavior: what the thing is, its rules and why they exist.
2. Use familiar words and one fact per sentence. Keep paragraphs under 60 words and list items under 30.
3. Open every page with an overview a reader can stop at: one short paragraph before the first heading.
4. Use a table for comparisons, parameters and ownership. Do not write paragraph-sized list items.
5. Describe behavior that is exhaustive in a test by linking the test, not by listing its cases.
6. Write for public readers. Describe people by their role in the project, never by name.
7. Keep commands, names from code and literal values in code formatting.
8. State what is, not how it came to be. History lives in Git.
9. Keep a page at or under 200 lines. Split a longer page by subject, not by length.

## Keeping it true

1. A change that alters a contract updates its page in the same commit. A change that leaves a documented contract false is incomplete.
2. Links between pages are relative paths inside the repository, and the structure check fails on a dead one.
3. Headings use sentence case. A page has one top heading.
4. Prettier formats every Markdown file with its defaults and does not rewrap prose. The check fails on any difference.
