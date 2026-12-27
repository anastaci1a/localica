# Skin contract

What a skin gives, and how the look of every kind of thing follows from it. A skin is values in and values out: it remembers nothing and has no composable function.

## Purpose

A skin gives six basics (P2.1 of the [principles](principles.md)). A recipe says how one kind looks in one context, and is made from the basics. A skin that gives no recipe of its own gets the default one.

| Contract line    | `Skin`                                                                                                                               |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------ |
| Job              | Say how everything looks, answers a finger and moves                                                                                 |
| Given            | A `Kind` and a `Context` for a recipe, an `Appearance` for a surface                                                                 |
| Can be           | Any six basics, with or without recipes of its own                                                                                   |
| Reports          | A `Recipe`, a Compose `Modifier` for a surface at rest, an `Indication` for a touch and a spec for movement                          |
| Always true      | No basic is missing. A color has a light and a dark value (P1.6). A recipe never sees an id, so no single element is adjusted (P1.2) |
| Relies on        | The skin: it holds no mutable field (P2.3), which the types do not prevent. Compose: a `Modifier` gets its size from layout          |
| How it is proven | By the types: a skin without a basic, a `Shade` without a dark value and a composable function in a skin do not fit the contract     |
| How it is judged | By eye on a phone                                                                                                                    |

| Basic       | Holds                                                                                                        |
| ----------- | ------------------------------------------------------------------------------------------------------------ |
| `materials` | `content` for the page, `floating` for bars and for buttons on the page, `onFloating` for what lies on a bar |
| `shapes`    | `control` for a control and its parts, `bar` for the bars at the top and bottom                              |
| `text`      | `largeTitle` and `title` for a screen, `heading` for a group, `body`, `label` and `caption` for elements     |
| `colors`    | Text, quiet text, accent and what lies on it, fill, destructive and disabled                                 |
| `spacing`   | Every size and gap, also those of a switch, a slider and a scroll bar                                        |
| `motion`    | How things travel, how a fill goes to another color, and how long a scroll bar stays                         |

`defaultRecipe` makes a recipe from the basics.

| Contract line    | `defaultRecipe`                                                                                                                                                                                               |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say how a kind looks when the skin does not say it itself                                                                                                                                                     |
| Given            | A `Skin`, a `Kind` and a `Context`                                                                                                                                                                            |
| Can be           | One of the rows below                                                                                                                                                                                         |
| Reports          | A `Recipe`                                                                                                                                                                                                    |
| Always true      | It answers for every kind in every context, and only the thumb of a slider that is no plain value draws nothing. Without `enabled` no color is `accent`. Nothing on a bar gets the `floating` material (P2.5) |
| Relies on        | Nothing                                                                                                                                                                                                       |
| How it is proven | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt), over all 6480 combinations                                                                    |
| How it is judged | By eye, in the plain skin                                                                                                                                                                                     |

| Kind                         | Where    | Material                                      | Shape                           | Fill                                 | Flow                                    | Title                                                            |
| ---------------------------- | -------- | --------------------------------------------- | ------------------------------- | ------------------------------------ | --------------------------------------- | ---------------------------------------------------------------- |
| `Action`                     | Toolbar  | `floating` on the page, `onFloating` on a bar | `control`                       | `accent` if primary                  | `Line` on the page, `Icon` on a bar     | `label`; `onAccent` if primary, `destructive` if so, else `text` |
| `Pick`                       | Tab bar  | None                                          | `control`                       | None                                 | `Line`                                  | `label`; `accent` if selected, else `quiet`                      |
| `SwitchTrack`, `SliderTrack` | Anywhere | None                                          | `control`                       | `accent` if selected, else `fill`    | None                                    | None                                                             |
| `SwitchThumb`                | Anywhere | None                                          | `control`                       | `onAccent` if selected, else `quiet` | None                                    | None                                                             |
| `SliderThumb`                | Anywhere | None                                          | `control`                       | `accent`                             | None                                    | None                                                             |
| `ScrollThumb`                | Anywhere | None                                          | `control`                       | `text` if selected, else `quiet`     | None                                    | None                                                             |
| Anything else                | Anywhere | None                                          | Rectangle, `control` for a tile | None                                 | `Line`, `Stack` for a slider and a tile | `body` in `text`, or in `destructive` if so                      |

1. "On a bar" means that the surface is not `materials.content`. A skin therefore gives page and bar as two materials, even if they look alike.
2. A subtitle and a detail are `caption` in `quiet`.
3. Where `enabled` is false, words and thumbs are `disabled`, and `accent` as a fill becomes `fill`.
4. A slider's track is drawn twice: whole and not selected, and selected over it up to the thumb.
5. A scroll thumb is selected while a finger holds it.
6. A thing answers a finger with the `touch` of its material, or of the context's surface if it has none.

The [sort](ui_spec.md#purpose) of a slider decides how its track and its thumb look and answer:

| Sort       | Track           | Thumb                 | `toFinger` of the track |
| ---------- | --------------- | --------------------- | ----------------------- |
| `Value`    | `spacing.track` | As in the table above | Yes                     |
| `Level`    | `spacing.track` | None                  | No                      |
| `Progress` | `spacing.line`  | None                  | Yes                     |

With `toFinger` a tap sets the value there, and in a drag the thumb comes to the finger. Without it a tap does nothing, and the thumb moves by as much as the finger.

The thumb of a scroll bar has the size `spacing.scroll`, and `spacing.scrollHeld` while a finger holds it. These are the shortest lengths. Where more of the page is in view the thumb is longer, and grows by the same amount. The bar stays for `motion.stay` after the page has moved and the finger is gone.

## Usage

A skin that is content with the default recipes gives only the basics, as [`skin_android`](skin_android.md) does. A skin replaces a recipe where the default is not enough:

```kotlin
class SquareThumbs(plain: Skin) : Skin by plain {
    override fun recipe(kind: Kind, context: Context): Recipe {
        val recipe = defaultRecipe(this, kind, context)
        return if (kind == Kind.SliderThumb) recipe.copy(shape = RectangleShape) else recipe
    }
}
```

What draws a thing asks for its recipe and lets the material draw the surface:

```kotlin
val recipe = skin.recipe(Kind.Action, Context(GroupKind.Toolbar, skin.materials.content))
val surface =
    recipe.material?.run { Modifier.rest(recipe.shape, recipe.fill, Appearance(Tone.Dark)) }
```

## Interface

| Name            | What it is                                                                                                              |
| --------------- | ----------------------------------------------------------------------------------------------------------------------- |
| `Skin`          | The six basics and `recipe`                                                                                             |
| `Materials`     | The three surfaces                                                                                                      |
| `Material`      | One surface: how it lies at `rest` and how it answers a `touch`                                                         |
| `Shade`         | One color in its light and its dark value                                                                               |
| `Shapes`        | The outlines                                                                                                            |
| `TextStyles`    | The text styles, without a color                                                                                        |
| `Colors`        | The colors, named by what they are for                                                                                  |
| `Spacing`       | The sizes and gaps                                                                                                      |
| `Motion`        | How things travel, and how long a scroll bar stays                                                                      |
| `Appearance`    | What the phone is set to: its tone                                                                                      |
| `Tone`          | Light or dark                                                                                                           |
| `Kind`          | What a recipe is for: an element, the track or thumb of one, or the thumb of a scroll bar                               |
| `Context`       | The group and surface a thing is on, its role, `enabled` and `selected`, the sort of a slider, and whether it is a tile |
| `Recipe`        | Material, shape, fill and the layout of the parts. For the track of a slider also its thickness and `toFinger`          |
| `Layout`        | How the parts are set out, and the lettering of the title and of the rest                                               |
| `Flow`          | Side by side, one below the other, or the icon alone                                                                    |
| `Lettering`     | A text style and a color. An icon takes the color of the title                                                          |
| `defaultRecipe` | The recipe that follows from the basics                                                                                 |

## Dependencies

[`ui_spec`](ui_spec.md), for `GroupKind`, `Role` and `Sort`.

## Outputs

An Android library. It hands on `ui_spec` and Compose foundation, and draws nothing by itself.
