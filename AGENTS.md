# Contributor instructions

These instructions apply to every person and every coding agent that changes this repository. Read the [principles](docs/principles.md), the [coding specification](CODING.md) and the [documentation guidelines](DOCUMENTATION.md) first.

## Before you start

1. Know which milestone and which owner your task belongs to. If the task does not say, ask before writing anything.
2. Find the principle or rule your change falls under. If none fits, raise that as a question about the model; do not add a special case.
3. Look for an existing implementation of the role you need, and extend it. A second implementation of the same role is never accepted.

## While you work

1. Follow the order of work: the contract, then the algorithm with its proof or check, then code shown to match it.
2. Stay inside the owners named in your task. Use another owner only through its public names and a dependency the map already has.
3. Change the owner's page in the same commit as its contract.
4. Prefer deleting, merging and reusing over adding. Write no defensive or speculative code.
5. Invent no number for feel, time or size. Leave it open and say how it is to be measured or judged.

## What you never do

| Never                                                                                            | Why                                                                   |
| ------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------- |
| Edit budgets, owners, dependencies or public names in `.hull/map.toml` without a signed approval | They are the architecture, and only the project reviewer loosens them |
| Edit `.hull/hull.mjs` or the structure workflow                                                  | They are copied unchanged from the Hull project                       |
| Add a baseline, a suppression or an ignored finding                                              | A finding is fixed, or the rule changes for everyone                  |
| Let a screen adjust a single element, name a material or bring its own motion                    | P1 and P2                                                             |
| Commit secrets, private data, build outputs or machine-specific files                            | The repository is public                                              |
| Add tool or co-author trailers to a commit or a pull request                                     | History shows the change, not the tooling                             |

## Before you hand in

Run every check, and hand in only when all pass.

```sh
node .hull/hull.mjs check --base origin/main
npx --yes prettier@3.10.1 --check .
./gradlew ktfmtCheck detekt lintDebug testDebugUnitTest assembleRelease assembleDebugAndroidTest
```

CI does not run the device tests marked `Phone`. Run all on a phone or an emulator that `adb` sees, or report that you had none:

```sh
./gradlew :ui_renderer:connectedDebugAndroidTest
```

`./gradlew ktfmtFormat` rewrites Kotlin files into the required format.

Report what you changed, what you removed, which owners grew or shrank in tokens, and anything you left open.
