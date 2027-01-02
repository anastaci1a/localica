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

| Basic       | Holds                                                                                                                                                                                                                                                                                                                                                                                                                                |
| ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `materials` | `content` for the page, `floating` for bars, for what floats over a page and for buttons on it, `opened` for sheets, dialogs, menus and notices on the page, `nested` for a submenu, `veil` for what dims what lies behind a sheet or a dialog, `held` for what dims the page behind the menu of a row, if anything does                                                                                                             |
| `shapes`    | `control` for a control and its parts, `bar` for the bars at the top and bottom, `sheet`, `dialog` and `menu` for what opens, `submenu`, `back`, `arrows` and `check` for the [marks of a menu](opening.md#a-menu), `leaves` for that of the [Back button](ui_renderer.md#further-pages), `cancels` and `check` for the [signs](opening.md#title-content-and-final-actions) of a sheet, and `picture`. A notice has that of a dialog |
| `text`      | `largeTitle` and `title` for a screen, `heading` for a group, `body`, `label` and `caption` for elements                                                                                                                                                                                                                                                                                                                             |
| `colors`    | Text, quiet text, accent and what lies on it, fill, destructive and disabled                                                                                                                                                                                                                                                                                                                                                         |
| `spacing`   | Every size and gap, the two margins, how far tiles are apart, how tabs and buttons lie, the room in and around a [section](#sections), the sizes of a switch, a slider and a scroll bar, how wide a sheet, a dialog and a notice are, and how a menu lies                                                                                                                                                                            |
| `motion`    | How things travel, fade and change size, how a sheet slides, how a menu goes behind its submenu, how a page passes and [comes back](#past-the-end), how [tabs](#from-tab-to-tab) change, how a switch and its track change, how a fill changes color, how a [scroll bar](#a-scroll-bar) comes, goes and is held, how long it and a notice stay, how pages appear                                                                     |

The `icons` of a skin draw what an icon means as a filled `Shape` in a square of `spacing.icon`. A skin knows only what an app without music would name too. An app lays its own over them, for what no skin knows, and its test goes through every icon: one without a drawing stops the app.

A surface is drawn for an `Appearance`. It says what the phone is set to, and has what lies behind the surface as a layer to draw from. The renderer records [what lies there](opening.md#what-lies-behind). A material that shows nothing of it leaves it alone.

There are two margins, and no part has one of its own. `spacing.page` is for the page, its title and its header buttons, by the width of the window. `spacing.bottom` is for what rests at the bottom, by its height, to the sides and from below.

What floats above a tab bar has the sides of the bar, and a [notice](opening.md#a-notice) those of what floats below it. Where nothing floats, it has those of a tab bar.

The surface of a tab bar reaches the edges of the window, and its tabs keep the margin. The page runs under it.

If `spacing.tabs` says that it `floats`, the bar keeps the margin itself, in the middle. It has its tabs on one line, and lies a `spacing.gap` below what floats over it.

Such a bar is as wide as its tabs need, or fills its room, as `fills` says from their number and whether rows float on every tab. It goes from one to the other as `motion.move` says.

What marks the chosen tab is up to the skin, which gets its place in `mark`. The renderer gives the box of that tab there, or where a finger takes the mark. A skin that does not use it marks the tab by its recipe, as the plain one does.

Buttons in the header lie as `spacing.header` says, and those that float over a page as `spacing.floats` does. In the header they lie on the surface of its bar, if it has one, and end with it.

Else they lie on the page, as those that float do. One whose recipe has a `material` on `floating` lies on that alone. The others next to each other share one surface, that of `Float`. So the skin alone says which share one, and in the default recipe all of a toolbar do.

A button takes a finger on what it lies on, as far as half of `spacing.cell` from its middle. That is `spacing.touch`, unless a skin needs more for two in one glass to meet.

The items of a menu lie as `spacing.menu` says: how high they are at least, how far an icon is from the words, and how wide the arrows and the column of the check mark are. It also says how the arrows of a choice lie beside its value.

The value of a choice and its arrows are one button. `spacing.menu` says its shape and how far it goes around them. That takes no room in the row, but the menu lies over it.

The check mark can lie past the middle of its column, by a length that follows the size of the text.

A row that leads to a further page ends with the mark of a submenu, in a column that is `spacing.further` wide. By default there is none, and the row keeps no room for it.

Each mark in a row or a menu is `spacing.grown` times as large, and so is its column. The skin is given the density for that, so they can follow the size of the text. By default they do not.

It gives the narrowest and the widest a menu can be, the most it can be high, and how far it is [from a row and from the safe area](opening.md#a-menu). The room around the words is that of their `Lettering`.

What opens has two places: its own, where it is laid out, and the one it comes from. A `Way` says where the other place is, which of the two it should be at, how far a finger has pulled it, and how far a submenu has `covered` it. The material draws everything between them with `appear`.

The way of a menu can have a `source`, its button, which a material may draw as a part of it. While that is `taken`, the renderer draws the button only into its `picture`, as large as it is seen. Each menu has one, without the surface, whose look the `recipe` tells.

While it `leads`, a tap on it goes to the button.

The way of a submenu is `stacked` if its material `hidesSource`, for its title stands for the item. Then `grow` does not fade it. The renderer fades its other rows as `rows` says, and the material its shadow. Its surface comes as `formed` says, on the spring of the box.

What comes and goes in its own place can have `forms`: the spring for both, how long it waits before it comes, and how much larger it comes. A material may then change its whole surface on that. The default only fades. Buttons get theirs from `spacing.header` and `spacing.floats`. Without one, those that float come and go at once.

The material gives the button back in the frame in which it stops to draw the thing, and before `onRest`.

A part of the header has two places too, large and docked, and no material. The skin carries it with `travel`. Or it has [two titles](#two-titles), which change places.

| Contract line    | `Material.appear`                                                                                                                                                                                                                                                                                 |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Draw a thing on its way between its other place and its own, and at rest                                                                                                                                                                                                                          |
| Given            | Its outline, its fill, its tone, the skin's `motion` and a `Way`                                                                                                                                                                                                                                  |
| Can be           | At either place or anywhere between, turned round at any moment by another goal, and pulled aside by a finger all the while                                                                                                                                                                       |
| Reports          | `onRest` with the goal, each time the thing comes to rest                                                                                                                                                                                                                                         |
| Always true      | It is first shown at its first goal. A turn starts from its place and speed (P5.1). A touch gets in only inside the box of the moment, or that of rest with a `source` taken (P6.3). By default it ends as at `rest`. Another size of its content travels too. No frame makes a new shape or clip |
| Relies on        | Compose: `animateTo` keeps the speed of the travel it ends. A layer is drawn anew when a state it read changes, without layout. One that clips takes a touch only inside its outline.                                                                                                             |
| How it is proven | [`WayTest`](../ui_skin/src/test/kotlin/io/github/anastaci1a/localica/ui/skin/WayTest.kt): the box. [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt): the other place, the turn, the touch and another size                       |
| How it is judged | By eye: the cut, the fade and the movement, in light and dark                                                                                                                                                                                                                                     |

The default moves the corner of the box on `motion.move` and fades on `motion.fade`. It does nothing when it is covered. It gives `rest` the thing's outline in the size of the box, but never larger than the thing itself. So `rest` has to cut the content and the touches to its shape. It never scales the content (P5.3).

Another size of the content travels on `motion.change`, by default `motion.move`. What its room gives or takes is there at once. `fits` does both, also for a skin's own `appear`.

Without another place the thing is whole all the way. It goes by the way's `edge`: `spacing.edge` long, toward the edge of the window it rests near, which in the middle is the one below.

The surface moves as one with all that lies on it and around it, such as a shadow, and all of that shares one opacity. While it fades, nothing shows farther around it than its longer side is long.

A skin's own `appear` never makes a new shape or clip per frame. It keeps one shape for each thing, whose outline changes, and clips at rest too.

The reason is in Compose: for a new shape or clip it reads the semantics while it sets the layer. Another layer can then run in between, and the thing takes that one's place and size for a frame.

The skin decides the whole way, the outline, the widest size, the veil and the place. The renderer works the place out, and decides when the goal changes and who gets a touch beside it.

With `roams` a skin says in which kinds a finger can slide among the [final actions](opening.md#touches) or the items of a menu, and gives the `Slides` for it. By default it can in none, and only the action it starts on answers.

The `look` of `Slides` lies below all items of a menu and scrolls with them. It is told the box of the one that is pressed, by a finger or a key, or none. An item with a material of its own answers as that says, and the `look` is told none.

A sheet lies at the bottom in every skin, and moves there by its own [rule](opening.md#a-sheet). So its place is no `Place`. The skin is told the window and answers how the sheet lies in it, by default at the edges with the outline `shapes.sheet`. The sheet may grow, and its surface then hears how far.

A skin that gives `signs` shows an X and a check mark in a [bar at the top of a sheet](opening.md#title-content-and-final-actions), in place of words at its bottom. `signs` is the room around that bar. By default there is none, so the words stay.

A notice rests at the bottom, because the renderer keeps the [room for it](opening.md#a-notice) there. It stays for `motion.noticeStays`, or longer if the phone is set to give more time. A finger that slides it `spacing.touch` far [sends it away](opening.md#a-notice).

| Contract line    | `Skin.travel`                                                                                                                                                        |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Carry a part of the header between its large place and its docked one                                                                                                |
| Given            | A `Way`: `other` is the large place while the page is at its top, `goal` how much of the title's room has passed                                                     |
| Can be           | Anywhere between the two                                                                                                                                             |
| Reports          | Nothing. Nobody listens to `onRest` here                                                                                                                             |
| Always true      | The part is laid out once, docked. By default it is where the goal says in that frame, and at goal 1 as it was laid out                                              |
| Relies on        | Compose: a layer is drawn anew when a state it read changes, without layout                                                                                          |
| How it is proven | [`RendererTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/RendererTest.kt): the title is in step with the page in every frame |
| How it is judged | By eye: the title's way, and its sharpness                                                                                                                           |

How the letters look on the way, the skin says with `between`: any style between two, by default the mix of Compose. A skin replaces it where its font needs help with the weights between.

The default moves the part and scales it to the box of the moment. A part without another place goes by `edge`, which is zero in the header, and fades by the same share.

The surface of the bar goes two ways at once: from behind the large title to its docked place, and one without another place. So by default it fades in as it shrinks, and nothing shows while the page is at its top. Round corners of `shapes.bar` are stretched on the way.

The room of the large title is as high as the bar. If `largeTitle` is higher than `title` by more than `spacing.edge`, the title lies over the first row. The surface reaches `spacing.edge` further, so on its way it lies over the top of that row.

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

`motion.tabs` says how a [tab](ui_renderer.md#from-tab-to-tab) gives way to another. Without it the other is there at once, as in the plain skin.

It is a `Fade`: how long the change lasts, and the opacity and the scale of a tab at its place. That is 0 before it comes, 1 at rest and 2 when it is gone below another. It moves evenly and can turn round anywhere, so the two functions hold every curve.

The renderer draws each tab as one finished picture, and asks for both while it draws. `bars` is given the bars of the last tab, so that a tab bar can go on from their tone.

### Sections

A skin can show a [section](ui_spec.md#purpose) as a block, and the page below it in another color. No screen asks for that. A page is asked for as `Page` with `Section` as its group if it holds one, and with `List` if not. What opens is asked in the same way.

So one section is enough for the ground of settings. A list on that page still lies on the ground itself, from edge to edge.

`Group` is what the rows of a group lie on. Its parts are the lettering of the title and of the description. With a `material` it is a block: it keeps the margin of the page, and so do the words inside it. The rows answer with the `touch` of that material.

`Line` is the line between two rows of a section, in the color of its `fill`. The words of a row keep `spacing.row` above and below. A section keeps `spacing.blocks` above it if it has no title and is not the first, and below it if it has no description.

### Pictures

A `Picture` is asked for in the context of its element, so a skin can give it another corner in a tile or on what floats. The place that [waits](loading.md) for it has the same `shape`, and so has the light in it.

It is `spacing.picture` large in a row, `spacing.floatPicture` in a row that floats, and as wide as its tile in a tile.

Its `fill` is the color of a line in its edge, 1 pixel wide. The line lies over the picture and over the place that waits. A skin that wants no line gives no `fill`, as in the default recipe. The icon of an action is no `Picture`.

### Two titles

With `title` a skin has two titles in place of the one that docks. The large one lies in its room at the top of the page and scrolls with it. The small one has the room beside the buttons of the bar. Both are laid out all the while, on one line.

The skin gives each its place in that room, and decides when it comes and goes and how. It is told the margin of the page, and how much of the large title's room has passed, which is below 0 while the page is pulled past its top.

What scrolls the page tells it whether that is a scroll or a jump by code.

One that is not seen has to be fully transparent. So a screen reader finds one title.

### Where a page ends

With `bars` a skin says what the page and its bars make of each other. Its `fade` lets the page go out of sight at the bars, in place of a surface under them. It is given the recipe of the page. By default the page stays as it is.

The same `fade` serves what scrolls in a sheet and a notice, at the title, the final actions and the bar. There it is given no recipe, for a color of its own would lie on the material.

So the content itself gets weaker: by default to a tenth, evenly over the last quarter of the title or the final actions. A skin may also blur it with the material.

A dialog cuts its content instead, and with `cut` a skin can mark where. By default it does not.

The skin is told how far the header and the tab bar reach at that moment, or zero without a tab bar, and what scrolls the page. What floats is no bar, so the page stays as it is behind it. An edge that all has come clear of has no fade.

When the fade comes, how fast and how it looks is its own. It draws on the page, below all bars, so what [lies behind](opening.md#what-lies-behind) a bar has the fade too.

The title, the header's buttons and the tab bar each have a tone there, by default the phone's. A skin can let one change with the page below it, also to any value between light and dark. The words of the status bar follow the title's. No tone is read while composing, so a change composes nothing.

### What waits

A skin says how a page looks and appears while its pictures are [read](loading.md). The covers are made from `colors.fill`.

| Contract line    | `Skin.light`, `Motion.light` and `Motion.wave`                                                                                                                 | `Motion.wait` and `Motion.turn`                                                                                                             |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say which light runs through everything that waits, how long one wave of it takes, and how long it is in widths of the page                                    | Say how long a page waits at most, and when each place comes after that                                                                     |
| Given            | The text's color and that of a gray cover, in the tone of the page                                                                                             | For `turn` a line and a column in view, and how many there are of each                                                                      |
| Can be           | Any brush that repeats after its width, also a clear one. One with the same alpha all along changes covers of every color by the same amount                   | Any time, and any order                                                                                                                     |
| Reports          | The brush, as wide as one wave                                                                                                                                 | Times, from which the renderer waits                                                                                                        |
| Always true      | One light serves all covers, so they never differ in step. It goes on by one wave and starts again, which cannot be seen                                       | The place itself then comes in with `move`                                                                                                  |
| Relies on        | The renderer: it gives the brush its width, moves it, turns its way in right to left, and draws it only while something waits                                  | The renderer: it scales a turn with the phone's setting for animations                                                                      |
| How it is proven | [`PicturesTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/PicturesTest.kt): the same step on every color, in both skins | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt): the order of the plain skin |
| How it is judged | By eye, in light and dark                                                                                                                                      | By eye                                                                                                                                      |

A preview color belongs to the picture and is the same in light and dark. The light runs through it too, as strong as through the gray cover. For that the renderer takes the page that shows through `colors.fill` to have the text's color of the other tone.

### The default recipes

`defaultRecipe` makes a recipe from the basics.

| Contract line    | `defaultRecipe`                                                                                                                                                                                                                                                                                         |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Say how a kind looks when the skin does not say it itself                                                                                                                                                                                                                                               |
| Given            | A `Skin`, a `Kind` and a `Context`                                                                                                                                                                                                                                                                      |
| Can be           | One of the rows below                                                                                                                                                                                                                                                                                   |
| Reports          | A `Recipe`                                                                                                                                                                                                                                                                                              |
| Always true      | It answers for every kind in every context, empty only for a `Line` and the thumb of a `Level` or `Progress`. Every kind and every group is named in it, so a new one does not compile until it has a look. Without `enabled` no color is `accent`. Off the page only `Bar` and `Float` are `floating`. |
| Relies on        | Nothing                                                                                                                                                                                                                                                                                                 |
| How it is proven | [`PlainSkinTest`](../skin_android/src/test/kotlin/io/github/anastaci1a/localica/skin/android/PlainSkinTest.kt), over all 92736 combinations, also that the words of a button stand in a pill (P2.10)                                                                                                    |
| How it is judged | By eye, in the plain skin                                                                                                                                                                                                                                                                               |

| Kind                         | Where    | Material                             | Shape                              | Fill                                                                                    | Flow                                    | Title                                                            |
| ---------------------------- | -------- | ------------------------------------ | ---------------------------------- | --------------------------------------------------------------------------------------- | --------------------------------------- | ---------------------------------------------------------------- |
| `Action`                     | Toolbar  | `floating` on the page               | `control`                          | `accent` if primary, else `fill`, but none for an icon in a bar or for words that float | `Line`, `Icon` for an icon in a bar     | `label`; `onAccent` if primary, `destructive` if so, else `text` |
| `Pick`                       | Tab bar  | None                                 | `control`                          | None                                                                                    | `Line`                                  | `label`; `accent` if selected, else `quiet`                      |
| `SwitchTrack`, `SliderTrack` | Anywhere | None                                 | `control`                          | `accent` if selected, else `fill`                                                       | None                                    | None                                                             |
| `SwitchThumb`                | Anywhere | None                                 | `control`                          | `onAccent` if selected, else `quiet`                                                    | None                                    | None                                                             |
| `SliderThumb`                | Anywhere | None                                 | `control`                          | `accent`                                                                                | None                                    | None                                                             |
| `ScrollThumb`                | Anywhere | None                                 | `control`                          | `text` if selected, else `quiet`                                                        | None                                    | None                                                             |
| `SubmenuMark`                | Anywhere | None                                 | `back` if selected, else `submenu` | `quiet`                                                                                 | None                                    | None                                                             |
| `ChoiceMark`                 | Anywhere | None                                 | `check` if selected, else `arrows` | `text` if selected, else `quiet`                                                        | None                                    | None                                                             |
| `Picture`                    | Anywhere | None                                 | `picture`                          | None                                                                                    | None                                    | None                                                             |
| `Line`                       | Anywhere | None                                 | Rectangle                          | None                                                                                    | None                                    | None                                                             |
| `Page`                       | Anywhere | `content`                            | Rectangle                          | None                                                                                    | None                                    | None                                                             |
| `Group`                      | Anywhere | None                                 | Rectangle                          | None                                                                                    | `Stack`                                 | `heading` in `quiet`                                             |
| `Bar`, `Float`               | Anywhere | `floating`                           | `bar`, `control`                   | None                                                                                    | None                                    | None                                                             |
| `Menu`                       | Anywhere | `nested` on a menu, else as below    | `menu`                             | None                                                                                    | None                                    | None                                                             |
| `Sheet`                      | Anywhere | `opened` on the page, else `content` | `sheet`                            | None                                                                                    | `Stack`                                 | `title` in `text`                                                |
| `Dialog`, `Notice`           | Anywhere | `opened` on the page, else `content` | `dialog`                           | None                                                                                    | `Stack`                                 | `body` in `text`, centered                                       |
| Anything else                | Anywhere | None                                 | Rectangle                          | None                                                                                    | `Line`, `Stack` for a slider and a tile | `body` in `text`, or in `destructive` if so                      |

1. The context says with `on` what a thing lies on. "In a bar" means on a `Bar` or a `Float`.
2. A subtitle, a detail and a description are `caption` in `quiet`, and the value of a choice is `body` in `quiet`.
3. Where `enabled` is false, words, thumbs and marks are `disabled`, and `accent` as a fill becomes `fill`.
4. A slider's track is drawn twice: whole and not selected, and selected inside it up to the thumb. The whole one crops the other.
5. A scroll thumb is selected while held, the title of a submenu and its mark always, and the mark of a choice at the chosen item.
6. A thing answers a finger with the `touch` of its material, or of what it lies on if it has none. What the surface does is in its `rest`.
7. What the types forbid, such as a switch in a toolbar, is drawn as its group is.
8. No recipe here has an `opacity`. A skin that gives a track one has the whole control drawn so, as one picture.
9. A rectangle with neither material nor fill is not clipped. There the `touch` keeps inside by itself.
10. What opens over a sheet is `content` again, so the two differ.
11. The texts in a sheet, a dialog and a notice are `body` in `text`. Those of a dialog and a notice are centered, and those of a dialog `quiet`.

A submenu lies over two surfaces: its menu and what that opened on. Two materials in turn would give it the outer one, so it has `nested`.

A row in a block is on what the block lies on, and answers a finger as the block does.

The [sort](ui_spec.md#purpose) of a slider decides how its track and its thumb look:

| Sort       | Track           | Thumb                 |
| ---------- | --------------- | --------------------- |
| `Value`    | `spacing.track` | As in the table above |
| `Level`    | `spacing.track` | None                  |
| `Progress` | `spacing.line`  | None                  |

The track leaves `spacing.ends` free on both sides, half a thumb unless a skin says less.

The material of such a thumb is told of a drag while a finger has the thumb.

### Past the end

With `motion.back` what scrolls goes [past its end](ui_renderer.md#past-the-end). The spec says how it comes back, in dp, from its place and with all of its speed. It may go further first. If it comes through the end, the page flies on with the speed it has there. Without one the phone's own effect is there.

### A scroll bar

The thumb of a scroll bar has the size `spacing.scroll`, and `spacing.scrollHeld` while a finger holds it. These are the shortest lengths. Where more of the page is in view the thumb is longer, and grows by the same amount.

A finger can take it in an area `spacing.touch` wide. The bar stays for `motion.stay` after the page has moved and the finger is gone.

Each of these has a value of its own only if the skin gives one:

| Word             | Says                                                                                                                                                 | Without one                                                          |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------- |
| `spacing.bar`    | How far the thumb is from the side, and from both ends of its way                                                                                    | It lies in the middle of `spacing.edge`, `spacing.gap` from the ends |
| `spacing.reach`  | How far above and below the thumb a finger can take it                                                                                               | Only at its own height                                               |
| `spacing.pulled` | How short the thumb gets while its page is [past an end](ui_renderer.md#past-the-end)                                                                | The length of `spacing.scrollHeld`                                   |
| `motion.bar`     | How the bar comes and goes. Null is at once                                                                                                          | `motion.move`                                                        |
| `motion.grip`    | How the thumb grows under a finger, and back                                                                                                         | `motion.move`                                                        |
| `motion.hold`    | How long a finger rests on the thumb to have it                                                                                                      | It goes along the bar                                                |
| `motion.lift`    | How fast the page flies on when the finger lifts, by the finger's speed. Both are in dp a second, and that of the page is for each window it is long | The page stops                                                       |
| `motion.flight`  | How that flight gets slower, in dp                                                                                                                   | Compose's exponential decay                                          |

### What a skin offers

A skin can have options that only it knows, and an app shows them without knowing what they do. The skin remembers nothing (P2.3), so the app keeps their values. A function makes the skin from them, and gives it as an `Offer`, with the options as elements that show the values of now.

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

| Name            | What it is                                                                                                                                                                                                                                                                                          |
| --------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `Skin`          | The six basics, the `icons`, the places `menu`, `dialog` and `notice`, how a `sheet` lies and the room of its `signs`, where a finger `roams`, whether it asks for `solid` surfaces, `recipe`, `between`, `light`, `travel`, `passes`, `title` and `bars`                                           |
| `Offer`         | A finished skin and the [options](#what-a-skin-offers) that an app shows for it                                                                                                                                                                                                                     |
| `Materials`     | The four surfaces, the veil, and what dims behind the menu of a row                                                                                                                                                                                                                                 |
| `Material`      | One surface: how it lies at `rest`, how it comes and goes with `appear`, and how it answers a `touch`. With `hidesSource`, what it grows out of is not drawn meanwhile, and the title of a submenu stands for its item                                                                              |
| `Slides`        | How a finger slides: the `rest` before anything is pressed, how far it `holds` the finger from a scroll, how long the chosen one `stays` pressed, whether the `first` one ticks, and the `look`                                                                                                     |
| `Way`           | The way between two places: the `other` one or else the `edge`, the `goal`, a finger's `pull`, how far it is `covered` and has `grown`, `onRest`, the `source` it may take along, how it `forms`, and whether it is `stacked`                                                                       |
| `Stacked`       | How far a submenu has come: its box and its surface have `formed`, and its shadow and its other `rows` are so strong                                                                                                                                                                                |
| `Forms`         | How a thing comes and goes in its own place: its spring, its wait before it comes, and how much larger it comes                                                                                                                                                                                     |
| `Source`        | The button a menu came from, which the skin may draw on the way: its `picture`, its `recipe`, whether it is `taken`, and whether it `leads`. Or a row, which `stays`, and is drawn in its place where it is `covered`                                                                               |
| `Place`         | Where a thing that opens rests: `Beside` its source, `Over` the whole box of it, or `Fixed` at a spot of the window                                                                                                                                                                                 |
| `Window`        | What a sheet lies in: the size of the window, what the phone needs at its top and bottom, and the radius of its corner                                                                                                                                                                              |
| `Low`           | How a sheet lies: its shape, the gap to the edges, for which all of it is drawn smaller, how high it is at most before that, how `tall` when it has grown, and how far it gives to a finger above its place                                                                                         |
| `Shade`         | One color in its light and its dark value                                                                                                                                                                                                                                                           |
| `Shapes`        | The outlines                                                                                                                                                                                                                                                                                        |
| `TextStyles`    | The text styles, without a color                                                                                                                                                                                                                                                                    |
| `Colors`        | The colors, named by what they are for                                                                                                                                                                                                                                                              |
| `Spacing`       | The sizes and gaps                                                                                                                                                                                                                                                                                  |
| `Buttons`       | How buttons in a header or over a page lie, and how they come and go                                                                                                                                                                                                                                |
| `Menu`          | How the items of a menu and the value of a choice lie, and how large a menu is                                                                                                                                                                                                                      |
| `Tabs`          | How tabs lie in their bar, and whether it floats                                                                                                                                                                                                                                                    |
| `Motion`        | How things travel, fade and change size, how a sheet (`slide`) and page go, how tabs change, how a menu goes behind its submenu, a switch and its track change, a scroll bar moves, how long it and notices stay, how a page waits and appears, and how long a wave of the light in it is and takes |
| `Fade`          | How a tab gives way to another: how long that lasts, its opacity and its scale                                                                                                                                                                                                                      |
| `Appearance`    | The tone of a surface, whether the phone or the skin asks for solid ones, and what lies behind it                                                                                                                                                                                                   |
| `Tone`          | Light or dark as the phone is set, or in a bar anything between                                                                                                                                                                                                                                     |
| `Bars`          | The tones of the title, the header and the tabs, how the page and what scrolls in a sheet fade, and how a dialog marks its cut                                                                                                                                                                      |
| `Kind`          | What a recipe is for: an element, the track or thumb of one, the thumb of a scroll bar, the mark of a submenu, a further page or a choice, the line between two rows, the page, what a group lies on, a bar at the top or bottom, a group that floats, or a thing that opens                        |
| `GroupKind`     | List, section, toolbar or tab bar                                                                                                                                                                                                                                                                   |
| `Context`       | The group a thing is in, or that a bar, a page or what opens holds, what kind of thing it lies `on`, its role, `enabled` and `selected`, the sort of a slider, and whether it is a tile or shows an icon alone                                                                                      |
| `Recipe`        | Material, shape, fill and the layout of the parts, and in that of a track the opacity of the whole control                                                                                                                                                                                          |
| `Layout`        | How the parts are set out, and the lettering of the title and of the rest                                                                                                                                                                                                                           |
| `Flow`          | Side by side, one below the other, or the icon alone                                                                                                                                                                                                                                                |
| `Lettering`     | A text style and a color, and the room around the words if it is not the renderer's. An icon takes the color of the title                                                                                                                                                                           |
| `defaultRecipe` | The recipe that follows from the basics                                                                                                                                                                                                                                                             |
| `faded`         | Draws a thing as one, as strongly as asked, with what it draws around itself up to a reach. A screen reader finds it all the same                                                                                                                                                                   |
| `fits`          | Lets another size of the content travel, while what the room gives or takes is there at once                                                                                                                                                                                                        |

## Dependencies

[`ui_spec`](ui_spec.md), for `Role`, `Sort` and `Element`.

## Outputs

An Android library. It hands on `ui_spec` and the versions of Compose, and draws nothing by itself. It does not hand on Compose foundation: what draws with it names it in its own build file.
