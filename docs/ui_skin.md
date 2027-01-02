# Skin contract

What a skin gives, and how the look of every kind of thing follows from it. A skin is values in and values out: it remembers nothing and has no composable function.

## Purpose

A skin gives six basics, four places and its icons (P2.1 of the [principles](principles.md)). A recipe says how one kind looks in one context, and is made from the basics. A skin that gives no recipe of its own gets the default one.

| Contract line    | `Skin`                                                                                                                                            |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say how everything looks, answers a finger and moves                                                                                              |
| Given            | A `Kind` and a `Context` for a recipe, an `Appearance` for a surface                                                                              |
| Can be           | Any six basics, four places and icons, with or without recipes of its own                                                                         |
| Reports          | A `Recipe`, a Compose `Modifier` for a surface at rest, an `Indication` for a touch and a spec for movement                                       |
| Always true      | No basic and no place is missing. A color has a light and a dark value (P1.6). A recipe never sees an id, so no single element is adjusted (P1.2) |
| Relies on        | The skin: it holds no mutable field (P2.3), which the types do not prevent. Compose: a `Modifier` gets its size from layout                       |
| How it is proven | By the types: a skin without a basic or a place, a `Shade` without a dark value and a composable function in a skin do not fit the contract       |
| How it is judged | By eye on a phone                                                                                                                                 |

The `icons` of a skin draw what an icon means as a filled `Shape` in a square of `spacing.icon`. A skin knows only what an app without music would name too. An app lays its own over them, for what no skin knows, and its test goes through every icon: one without a drawing stops the app.

A material that does not show [what lies behind it](opening.md#what-lies-behind) leaves that alone.

There are two margins, and no part has one of its own: `spacing.page`, also for the title and the header buttons, and `spacing.bottom`.

What floats above a tab bar has the sides of the bar, and a [notice](opening.md#a-notice) those of what floats below it. Where nothing floats, it has those of a tab bar.

A tab bar that `floats` lies in the middle, with its tabs on one line, a `spacing.gap` below what floats over it. From as wide as its tabs need to its whole room and back it goes as `motion.move` says.

In the header buttons lie on the surface of its bar, if it has one, and end with it.

Else they lie on the page, as those that float do. One whose recipe has a `material` on `floating` lies on that alone. The others next to each other share one surface, that of `Float`. So the skin alone says which share one, and in the default recipe all of a toolbar do.

Half of `spacing.cell` lies to each side of a button's middle. A skin makes it larger than `spacing.touch` for two in one glass to meet.

The button around the value of a choice takes no room in the row, but the menu lies over it.

`spacing.grown` is given the density, so that the marks can follow the size of the text.

What opens has two places, its own and the one it comes from. A `Way` tells them, and the material draws everything between with `appear`.

A menu that closes can have a home: what its button lies on. A material then draws it once into the `flight` of its source, which the home draws, and that once more on top, so far `above`. So whatever covers the home covers the menu. Its glass shows the `floors`, which are without it.

The material also says which pixels of the window that `flight` `fills`. So the page below a surface is there without the menu, as `behind`, and with it, as `flown`. `page` gives a surface the second one only while the part of the window that it shows `meets` a menu that closes. So [nothing else is drawn anew](opening.md#what-lies-behind).

Only the control that it came from, the `holder`, is then its button. One that is built anew with the same id is drawn as ever.

A material that has `taken` a button gives it back in the frame in which it stops to draw the thing, and before `onRest`.

| Contract line    | `Material.appear`                                                                                                                                                                                                                                                                                 |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Draw a thing on its way between its other place and its own, and at rest                                                                                                                                                                                                                          |
| Given            | Its outline, its fill, its tone, the skin's `motion` and a `Way`                                                                                                                                                                                                                                  |
| Can be           | At either place or anywhere between, turned round at any moment by another goal, and pulled aside by a finger all the while                                                                                                                                                                       |
| Reports          | `onRest` with the goal, each time the thing comes to rest                                                                                                                                                                                                                                         |
| Always true      | It is first shown at its first goal. A turn starts from its place and speed (P5.1). A touch gets in only inside the box of the moment, or that of rest with a `source` taken (P6.3). By default it ends as at `rest`. Another size of its content travels too. No frame makes a new shape or clip |
| Relies on        | Compose: `animateTo` keeps the speed of the travel it ends. A layer is drawn anew when a state it read changes, without layout. One that clips takes a touch only inside its outline.                                                                                                             |
| How it is proven | [`WayTest`](../ui_skin/src/test/kotlin/io/github/anastaci1a/localica/ui/skin/WayTest.kt): the box. [`OpensDeviceTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/OpensDeviceTest.kt): the other place, the turn, the touch and another size                 |
| How it is judged | By eye: the cut, the fade and the movement, in light and dark                                                                                                                                                                                                                                     |

By default a thing that is covered does nothing. `rest` gets the thing's outline in the size of the box, but never larger than the thing, so it has to cut the content and the touches to its shape. The content is never scaled (P5.3).

The surface moves as one with all that lies on it and around it, such as a shadow, and all of that shares one opacity.

A skin's own `appear` keeps one shape for each thing, whose outline changes, and clips at rest too.

The skin decides the whole way, the outline, the widest size, the veil and the place. The renderer works the place out, and decides when the goal changes and who gets a touch beside it.

The `look` of `Slides` scrolls with the items of a menu, and a key lights one as a finger does.

A sheet moves by its own [rule](opening.md#a-sheet), so its place is no `Place`.

A notice rests at the bottom, because the renderer keeps the [room for it](opening.md#a-notice) there.

| Contract line    | `Skin.travel`                                                                                                                                                            |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Job              | Carry a part of the header between its large place and its docked one                                                                                                    |
| Given            | A `Way`: `other` is the large place while the page is at its top, `goal` how much of the title's room has passed                                                         |
| Can be           | Anywhere between the two                                                                                                                                                 |
| Reports          | Nothing. Nobody listens to `onRest` here                                                                                                                                 |
| Always true      | The part is laid out once, docked. By default it is where the goal says in that frame, and at goal 1 as it was laid out                                                  |
| Relies on        | Compose: a layer is drawn anew when a state it read changes, without layout                                                                                              |
| How it is proven | [`PageDeviceTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/PageDeviceTest.kt): the title is in step with the page in every frame |
| How it is judged | By eye: the title's way, and its sharpness                                                                                                                               |

A skin replaces `between` where its font needs help with the weights between.

The surface of the bar goes two ways at once: from behind the large title to its docked place, and one without another place. So by default it fades in as it shrinks, and nothing shows while the page is at its top. Round corners of `shapes.bar` are stretched on the way.

If `largeTitle` is higher than `title` by more than `spacing.edge`, the large title lies over the first row, for its [room](ui_renderer.md#purpose) is as high as the bar. The surface of the bar lies over the top of that row on its way.

A skin that replaces `travel` decides the whole way, for the title and for the surface of the bar. The renderer stays as it is. Two ways to drive it:

- By the scrolling, as the default does: read `goal` in the layer, and draw any way between the two boxes.
- By its own time: watch `goal` in a modifier node, as the default of `appear` does, and start a movement when it passes a place of the page.

In the second way the part goes up with `goal` until its movement starts, so that it lies in the page.

### From page to page

| Contract line    | `Skin.passes`                                                                                                                      |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Move a page of a [chain](ui_renderer.md#further-pages), and draw what lies between it and the next                                 |
| Given            | The outline of the screen, and where the page is, read while it is drawn                                                           |
| Can be           | 0 where it comes from, 1 at rest, 2 covered by the next, or anywhere between                                                       |
| Reports          | Nothing                                                                                                                            |
| Always true      | The place alone says how the page looks, so it goes as it comes. All is mirrored where the phone reads from the right              |
| Relies on        | The renderer: it moves the place on `motion.passes`. Compose: what reads a state while it is drawn is drawn anew without composing |
| How it is proven | Not by a test                                                                                                                      |
| How it is judged | By eye: both ways, a turn half way, and from right to left                                                                         |

The default is the way of Android 16. A page comes from 96 dp beside its place and fades in from 15 to 85 % of the way. The covered one goes as far to the other side.

It also fades out there, which Android's does not. Else its words would show through the next page where that has no ground of its own, as in a sheet.

### From tab to tab

The way of a [tab](ui_renderer.md#from-tab-to-tab) in `motion.tabs` is even and can turn round anywhere, so the two functions of a `Fade` hold every curve. The renderer asks for both while it draws.

### Sections

A skin can show a [section](ui_spec.md#purpose) as a block, and the page below it in another color. No screen asks for that.

One section is enough for the ground of settings. A list on that page still lies on the ground itself, from edge to edge.

With a `material` a `Group` is a block: it keeps the margin of the page, and so do the words inside it. A row in it is `on` what the block lies on, and answers with the `touch` of that material.

A `Line` has the color of its `fill`.

### Pictures

A `Picture` is asked for in the context of its element, so a skin can give it another corner in a tile or on what floats.

The line in its edge, in the color of its `fill`, is 1 pixel wide. It lies over the picture and over the place that waits. The icon of an action is no `Picture`.

### Two titles

With `title` a skin has two titles in place of the one that docks. Both are laid out all the while, on one line.

What scrolls the page tells it whether that is a scroll or a jump by code.

One that is not seen has to be fully transparent. So a screen reader finds one title.

### Where a page ends

The `fade` of its `bars` lets the page go out of sight, in place of a surface under the bars. A menu that closes `lands` below that. As `behind` the page is kept without it.

It serves a sheet and a notice too. There it is given no recipe, for a color of its own would lie on the material.

A skin may also blur that content with the material.

What floats is no bar, so the page stays as it is behind it. An edge that all has come clear of has no fade.

No tone in `bars` is read while composing, so a change composes nothing.

### What waits

A skin says how a page looks and appears while its pictures are [read](loading.md).

| Contract line    | `Skin.light`, `Motion.light` and `Motion.wave`                                                                                                                             | `Motion.wait` and `Motion.turn`                                                                                                             |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say which light runs through everything that waits, how long one wave of it takes, and how long it is in widths of the page                                                | Say how long a page waits at most, and when each place comes after that                                                                     |
| Given            | The text's color and that of a gray cover, in the tone of the page                                                                                                         | For `turn` a line and a column in view, and how many there are of each                                                                      |
| Can be           | Any brush that repeats after its width, also a clear one. One with the same alpha all along changes covers of every color by the same amount                               | Any time, and any order                                                                                                                     |
| Reports          | The brush, as wide as one wave                                                                                                                                             | Times, from which the renderer waits                                                                                                        |
| Always true      | One light serves all covers, so they never differ in step. It goes on by one wave and starts again, which cannot be seen                                                   | The place itself then comes in with `move`                                                                                                  |
| Relies on        | The renderer: it gives the brush its width, moves it, turns its way in right to left, and draws it only while something waits                                              | The renderer: it scales a turn with the phone's setting for animations                                                                      |
| How it is proven | [`PicturesDeviceTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/PicturesDeviceTest.kt): the same step on every color, in both skins | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt): the order of the plain skin |
| How it is judged | By eye, in light and dark                                                                                                                                                  | By eye                                                                                                                                      |

A preview color belongs to the picture and is the same in light and dark. The light runs through it too, as strong as through the gray cover. For that the renderer takes the page that shows through `colors.fill` to have the text's color of the other tone.

### The default recipes

| Contract line    | `defaultRecipe`                                                                                                                                                                                                                                                                                         |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say how a kind looks when the skin does not say it itself                                                                                                                                                                                                                                               |
| Given            | A `Skin`, a `Kind` and a `Context`                                                                                                                                                                                                                                                                      |
| Can be           | The look of any kind in any context, as `Recipe.kt` lists them                                                                                                                                                                                                                                          |
| Reports          | A `Recipe`                                                                                                                                                                                                                                                                                              |
| Always true      | It answers for every kind in every context, empty only for a `Line` and the thumb of a `Level` or `Progress`. Every kind and every group is named in it, so a new one does not compile until it has a look. Without `enabled` no color is `accent`. Off the page only `Bar` and `Float` are `floating`. |
| Relies on        | Nothing                                                                                                                                                                                                                                                                                                 |
| How it is proven | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt), over all 92736 combinations, also that the words of a button stand in a pill (P2.10)                                                                                                    |
| How it is judged | By eye, in the plain skin                                                                                                                                                                                                                                                                               |

A slider's track is drawn twice: whole and not selected, and selected inside it up to the thumb.

A scroll thumb is selected while held, the title of a submenu and its mark always, and the mark of a choice at the chosen item.

A thing answers a finger with the `touch` of its material, or of what it lies on if it has none. What the surface does is in its `rest`.

A rectangle with neither material nor fill is not clipped. There the `touch` keeps inside by itself.

A submenu lies over two surfaces: its menu and what that opened on. Two materials in turn would give it the outer one, so it has `nested`.

The track of a slider is `spacing.track` high, and that of `Progress` `spacing.line`.

### Past the end

`motion.back` [brings back](ui_renderer.md#past-the-end) what scrolls from its place and with all of its speed. It may go further first. If it comes through the end, the page flies on with the speed it has there.

### A scroll bar

The thumb of a scroll bar has the size `spacing.scroll`, and `spacing.scrollHeld` while a finger holds it. These are the shortest lengths. Where more of the page is in view the thumb is longer, and grows by the same amount.

### What a skin offers

A skin can have options that only it knows, and an app shows them without knowing what they do. The skin remembers nothing (P2.3), so the app keeps their values.

The app keeps each value by the id of its option: 0 or 1 for a switch, the place for a choice, the value for a slider. An id begins with the name of its skin, so one store serves them all.

A value that is missing or out of range counts as the default of the option. So any store makes a skin, also an empty one or that of an older version.

A skin made from another offers only the options that it lists itself. It hands their values to the function of the other one.

## Usage

A skin that is content with the default recipes gives only the basics, the places and its icons, as [`skin_android`](skin_android.md) does. A skin replaces a recipe where the default is not enough:

```kotlin
class SquareThumbs(plain: Skin) : Skin by plain {
    override fun recipe(kind: Kind, context: Context): Recipe {
        val recipe = defaultRecipe(this, kind, context)
        return if (kind == Kind.SliderThumb) recipe.copy(shape = RectangleShape) else recipe
    }
}
```

`Skin by plain` hands on the recipes that `plain` makes from its own basics. A skin that gives other basics therefore asks `defaultRecipe` with itself, as here.

What draws a thing asks for its recipe and lets the material draw the surface:

```kotlin
val recipe = skin.recipe(Kind.Action, Context(GroupKind.Toolbar, Kind.Page))
val surface =
    recipe.material?.run { Modifier.rest(recipe.shape, recipe.fill, appearance) }
```

## Interface

| Name                                        | What it is                                                                                          |
| ------------------------------------------- | --------------------------------------------------------------------------------------------------- |
| `Skin`                                      | All that a skin gives                                                                               |
| `Offer`                                     | A finished skin and the [options](#what-a-skin-offers) that an app shows for it                     |
| `Materials`                                 | The surfaces                                                                                        |
| `Material`                                  | One surface, with how it comes and goes and answers a touch                                         |
| `Slides`                                    | How a finger slides among what it can choose                                                        |
| `Way`                                       | The way of a thing between two places                                                               |
| `Stacked`                                   | How far a submenu has come                                                                          |
| `Forms`                                     | How a thing comes and goes in its own place                                                         |
| `Source`                                    | The button or the row a menu came from                                                              |
| `Place`                                     | Where a thing that opens rests                                                                      |
| `Window`                                    | What a sheet lies in                                                                                |
| `Low`                                       | How a sheet lies                                                                                    |
| `Shade`                                     | One color in its light and its dark value                                                           |
| `Shapes`, `TextStyles`, `Colors`, `Spacing` | The outlines, text styles, colors, sizes and gaps                                                   |
| `Buttons`, `Menu`, `Tabs`                   | How buttons, a menu and tabs lie                                                                    |
| `Motion`                                    | How things move, and how long                                                                       |
| `Fade`                                      | How a tab gives way to another                                                                      |
| `Appearance`                                | What a surface is drawn for                                                                         |
| `Tone`                                      | How dark a surface is                                                                               |
| `Bars`                                      | What the page and its bars make of each other                                                       |
| `Kind`, `GroupKind`, `Context`              | What a recipe is asked for: a kind of thing, the group it is in, and where and in which state it is |
| `Recipe`, `Layout`, `Flow`, `Lettering`     | How one kind looks: its surface, its parts, how they are set out, and their words                   |
| `defaultRecipe`                             | The recipe that follows from the basics                                                             |
| `faded`                                     | Draws a thing as one, as strongly as asked                                                          |
| `fits`                                      | Lets another size of the content travel                                                             |
| `scale`                                     | How large a thing is drawn in the window                                                            |

## Dependencies

[`ui_spec`](ui_spec.md), for `Role`, `Sort`, `Element` and `Icon`.

## Outputs

An Android library. It hands on `ui_spec` and the versions of Compose, and draws nothing by itself. It does not hand on Compose foundation: what draws with it names it in its own build file.
