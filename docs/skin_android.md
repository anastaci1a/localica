# Plain Android skin

The skin that looks like a plain Android app, in light and dark. It gives the six basics and four places of the [skin contract](ui_skin.md) and no recipe, so everything else follows from the default ones.

## Purpose

`PlainSkin` shows the UI system without a look of its own. Its surfaces are flat, its values are Material's, and what opens and the title of the header take the default way.

Material has no scroll bar for Android, so the thumb has the sizes of its drag handle, and the bar stays as long as a tooltip. A notice stays as long as a snackbar.

The arrow that marks a submenu is `KeyboardArrowRight` of Material Icons, under the Apache License 2.0.

No surface has an outline: the colors alternate. What opens on the page is one step of Material's container colors above the bars. What opens over a sheet has the color of the page again.

Material's steps are small, so an edge can be faint. A menu differs little from a bar in light. In dark, so does what opens over a sheet from what is dimmed: a dialog from the sheet and the page, and the part of a menu beside the sheet from the page.

What waits has the sheen of Material's placeholder for watches: a band of the text's color crosses the page from corner to corner in 0.8 s, and then rests for 1.2 s. A page waits as long as one crossing. It then appears from the top at the start side along the diagonals, within 0.3 s.

A sheet, a dialog and a notice hold their buttons `spacing.edge` from the side, and their corners are rounder by as much (P2.9). A menu has a control's corner, for its rows reach its edge. A bar is square.

| Contract line    | `PlainSkin`                                                                                                                                                                                                                                                                                                                         |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Give the six basics and four places from Material 3                                                                                                                                                                                                                                                                                 |
| Given            | The tone of the phone                                                                                                                                                                                                                                                                                                               |
| Can be           | Light or dark                                                                                                                                                                                                                                                                                                                       |
| Reports          | What the [skin contract](ui_skin.md#purpose) names                                                                                                                                                                                                                                                                                  |
| Always true      | Each color, text style and number is a public default of Material 3 1.4.0 or copied from the Material name beside it, for the sheen that of Wear Compose Material 3 1.5.6. The shapes are Compose's and Material's, and a control's corner is half of `touch`, so a tall button keeps its words whole. No number is invented (P8.3) |
| Relies on        | Material: its ripple can be made outside composition, and is black in both tones unless it is given a color. The skin gives it the text's color. It keeps inside a rectangle by itself                                                                                                                                              |
| How it is proven | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt) runs every recipe it can give, and checks that the words of a button stand in a pill and the order in which a page appears                                                                                           |
| How it is judged | By eye on a phone: both tones, the text styles, the pressed look, the movement, the sheet, the dialog, the menu, the notice, their edges and the veil, the sheen, the order in which a page appears, and how long the scroll bar and a notice stay                                                                                  |

## Usage

The skin is one value, handed to whatever draws a screen:

```kotlin
val skin: Skin = PlainSkin
val page = with(skin.materials.content) { Modifier.rest(RectangleShape, null, appearance) }
```

## Interface

| Name        | What it is                                                             |
| ----------- | ---------------------------------------------------------------------- |
| `PlainSkin` | The plain skin, a `Skin` without a recipe, and the color of its `page` |

## Dependencies

- [`ui_skin`](ui_skin.md), for the contract it fulfils.
- [`ui_spec`](ui_spec.md), for the roles and sorts its test goes through.

## Outputs

An Android library. It hands on `ui_skin` and draws nothing by itself.
