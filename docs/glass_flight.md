# Glass flight

How a menu comes out of its button and goes back, as a part of the [glass skin](skin_glass.md). The two are one piece of glass: the button lets go of a drop, the drop becomes the menu, and what is left of the button melts into it. When a menu is open is [the renderer's](opening.md#a-menu).

## The rule

There are two bodies, the menu and the button. Each has a size, a place, a corner and what lies on it. Close together, their outlines run into each other like drops, by one length, the melt. Every number is on a spring, and keeps its value and its speed when the menu is turned round (P5.1).

The skin draws both in one piece of glass, with one shadow and one line of light. So it takes the button as a [`Source`](ui_skin.md#interface), from the first frame until the menu is gone. What lies on each is [blurred and zoomed](#what-lies-on-both) on the way.

The glass depends on [the shorter side](skin_glass.md#where-the-values-come-from), so it is mixed out of that of the menu and that of the button. Each has a weight on a spring, and each number is that of glass without a size, plus each weight times what that piece's has more. So a turn changes no number at once.

The button is one piece with the icons beside it if they share their glass. It is where the button is now, also when the page scrolls. If it goes, the menu goes on to its last place. If it was gone before the menu begins to close, that closes into an empty box in its own middle.

The menu is laid out once, where it rests, and only its drawing flies. So it has its touches there from the first frame (P6.3). It flies home from the size it has then. It is at rest when every spring has ended. From then on it is drawn as any other glass, and costs no more.

A menu flies out of a button of a `Toolbar` or the value of a choice. A value is a button without glass, [larger than its words and arrows](skin_glass.md#a-menu): these go along, the row stays. The menu of a row [grows from behind it](#the-menu-of-a-row). Submenus grow, and so does every menu where a phone draws no glass.

## The outline

iOS draws a picture of how far each pixel is from the nearer body, and blurs that by the melt. The outline is where the blurred distance is 0.

The fill, both bends, the line of light and the shadow all read this one distance. The way out is its slope.

iOS does not blur by a bell curve, but by small passes that make the picture smaller first. Which ones follows from the melt, and the neck shows the choice. So `Melt.kt` takes the same passes, on the graphics chip, anew in each frame:

1. The distance, at points 4 px apart. The law of the edge is that of any glass.
2. iOS's passes that shrink, as one row of weights: across, then down. The blur of the smallest picture is in that row too.
3. That blur on its own, across, then down, where iOS's smallest pixel is 8 or 16.

The last picture has the pixels of iOS's smallest one, and a program reads between four of them. Once one body lies in the other only that one counts. The picture then begins in its middle, and is mirrored.

A layer of Android has 8 bits for a color, too few for a distance. So each distance is split over red, green and blue, and mixed only by hand. It is read as whole numbers, because a Galaxy S26 Ultra else goes on in 16 bits, and the glass is not drawn.

The picture lies in the glass's layer below the words, because a program is given one layer. The shadow has a layer of its own for the same reason.

Without a melt none of this runs, and the distance is that to the nearer body.

## What lies on both

The words and icons of the menu and of the button go through these steps in each frame:

1. What lies on a piece is as faint and soft as the piece is weak.
2. What lies on each is drawn larger than its piece, from the middle of the piece's top edge. Both have one zoom.
3. Each is cut to the box and the corner of its piece, which are zoomed too.
4. The button's lies over the menu's.
5. Both together get one more blur, which goes with the zoom.
6. A lens bends both at the edge, and the page behind them too. It bends most at the outline, and not at all as deep as it is high.
7. The outline cuts them. It has no zoom.

For the first step the menu's words take [the pictures of a forming button](glass_buttons.md#how-the-words-are-blurred). The button has one, which Android blurs.

The lens takes each pixel from farther inside. Its way goes half out of the blurred outline, and half away from the middle of the box of both. The glass bends the page once more from there, as at rest. The line of light and the cut stay where they are.

The zoom, its blur and the lens come at once and go soon after, also when the menu turns round. The layers for all this are there only during a flight. At rest the words are drawn straight onto the glass.

## The menu of a row

A row stays what it is, so its menu is one finished piece of glass, without a melt and without a lens. It begins as a pill in the middle of the row and behind it, small and nearly clear, and travels to its place.

Meanwhile the row is lifted: it grows a little and gets a shadow, and the page below both is dimmed. All of it goes back the same way. The last frame has the same pill and the row as it was. Then the page draws that again.

From back to front lie the page, what dims it, the menu and the row. On [the way home](#the-way-home) menu and row are in the page, so they are dimmed too, but not on top. Where the menu rests over the row, that is not lifted and lies below.

The skin draws the row at the end of the menu's own drawing, as long as that is there. It is the picture of its [`Source`](ui_skin.md#interface), with its piece of the block and its line. Its shadow lies outside its outline only, so a row without a ground stays clear.

The program of the glass mixes the page into a menu that is not opaque yet, before it [scatters](skin_glass.md#where-the-values-come-from) its colors. So the sharp page lies below the words as a third row of the layer until it is opaque. A layer that fades would round them once more after that, and a dark menu would show bands.

These values were read from iOS 26.6.2 ([issue 154](https://github.com/anastaci1a/localica/issues/154)), in its code or while it ran. A length is taken as a dp here, and a spring is given as damping and response in seconds.

| What                    | Value                                                                                                          | Source                      |
| ----------------------- | -------------------------------------------------------------------------------------------------------------- | --------------------------- |
| The pill                | As wide as the row and as high, but each at most the menu's shorter side. Round ends, in the middle of the row | Run                         |
| Its scale and opacity   | 0.4 and 0.02, both 1 at rest                                                                                   | Run                         |
| The menu comes, goes    | 0.8 and 0.3, for its place, size, corner, scale and opacity                                                    | Run, read                   |
| Blur of what lies on it | A Gaussian of 4 times what is left of the way, at the scale of the piece                                       | Read, the scale: own choice |
| The row is lifted by    | 8 on its longer side, and as much in proportion on the other                                                   | Run                         |
| It is lifted, goes back | 0.6 and 0.4, 0.8 and 0.3                                                                                       | Run, read                   |
| Its shadow              | Black, 0.3 times the lift, a Gaussian of 20, in its middle                                                     | Run, read                   |
| Its corners             | Those of its piece of the block                                                                                | Read                        |
| What dims the page      | 0.086, 0.082 and 0.165 of red, green and blue, at 0.21, in light and dark                                      | Read                        |
| That comes, goes        | 0.8 and 0.32, 0.85 and 0.35                                                                                    | Run                         |
| The glass on the way    | That of the piece's shorter side before its scale                                                              | Own choice                  |
| What lies on the menu   | From the middle of the piece's top edge, as in the flight of a button                                          | Own choice                  |

## The way home

A menu that closes is drawn by [what its button lies on](opening.md#a-menu). Else it would lie over all that comes until its last spring rests. So that it does not jump below a bar, the same picture also lies on top of all and fades there.

iOS fades the lower one in meanwhile. Ours is whole from the first frame, or the page would show through both. Then what is opaque has the same color in both, and only what lets the page through could be seen twice:

- The shadow is split: the lower picture has 1 − a. The upper, at a, shows that again and adds a. That makes one.
- What dims the page dims the glass of the menu by a only, as the rest of it lies over that.
- Words without a ground and soft edges are heavier at first. What covers half covers 0.75, after 50 ms 0.63 and after 150 ms 0.51.

The lower one begins at a whole pixel of the window. Else its words would be soft on a sheet, which is [drawn smaller](glass_alert.md#a-sheet).

The glass shows the page without its bars, or it would show itself. When the menu turns round, the upper picture comes back, and then the lower one goes.

A button of a bar that leaves while its menu closes takes that along: both fade as it would alone.

## The values

"Model" is a row of `model/10-popup.md` in the [model of the glass](https://github.com/anastaci1a/liquid-glass). "Reading" is what was read from iOS 26 (23G90) after it, and wins. A length there is taken as a dp here. A spring is given as damping and response in seconds.

| What                                                                    | Value                                                                                                                                                                                         | Source                         |
| ----------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------ |
| Opening: size, place, corner, strength, and the menu back from its kick | 0.75 and 0.35                                                                                                                                                                                 | Model: 3.2                     |
| Closing: the same, and the button's kick                                | 0.8 and 0.49                                                                                                                                                                                  | Model: 3.2                     |
| The menu's kick                                                         | 1 and 0.14                                                                                                                                                                                    | Model: 3.2                     |
| The melt comes, goes                                                    | 1 and 0.07, 1 and 0.42                                                                                                                                                                        | Model: 3.2                     |
| The melt                                                                | 20, and 0 when it is 1/9 from that                                                                                                                                                            | Model: 3.1, 3.4                |
| It goes from                                                            | 224 ms on opening, 80 on closing                                                                                                                                                              | Model: 4.4, 4.5                |
| The menu goes back from its kick, and gets its own corner               | From 80 ms                                                                                                                                                                                    | Model: 4.4, 4.5                |
| The button goes back from its kick                                      | From 112 ms                                                                                                                                                                                   | Model: 4.5                     |
| The menu begins as                                                      | A circle in the middle of the button, half as large as that is high. Its corner grows from half of its width toward all of it, until it gets its own                                          | Model: 5.2                     |
| The button ends as                                                      | A circle of 0.25 of its shorter side, 0.25 of the way to the middle of the menu, but inside it                                                                                                | Model: 5.2, inside: reading    |
| The kick of a menu                                                      | 80 times its height less 60, over 140, but at least half and at most all of 80. That times how large the menu is by then. Down if the middle of the button is above that of the menu, else up | Model: 5.4, the way: 5.4a      |
| The kick of the button, on closing                                      | Half as far, the other way                                                                                                                                                                    | Model: 5.4                     |
| Strength of what lies on the menu                                       | How far it is on its way                                                                                                                                                                      | Model: 3.1, 8.3                |
| Strength of what lies on the button                                     | What is left of that, and over 0.65 without glass                                                                                                                                             | Model: 3.1, 8.3                |
| Blur of what lies on a piece                                            | A Gaussian of 4 times what the piece lacks in strength, at the size of the piece. None on a button without glass                                                                              | Model: 3.1, 8.3                |
| The full zoom                                                           | 1.65 for a menu up to 215 high, 1.2 from 520 on, and straight between the two                                                                                                                 | Model: 3.1, 8.5                |
| The zoom comes, goes                                                    | 1 and 0.21, 0.8 and 0.315                                                                                                                                                                     | Model: 3.2                     |
| It goes from                                                            | 96 ms on opening, 80 on closing                                                                                                                                                               | Model: 4.4, 4.5                |
| Blur of both together                                                   | A Gaussian of 4 times the share of the full zoom                                                                                                                                              | Model: 8.5                     |
| Weights of the glass of the menu and of the button                      | From rest 0 and 0. Opening to 1 and 0, closing to 0 and 1, on the spring of the size                                                                                                          | Reading                        |
| Glass without a size                                                    | The blur of the smallest glass, no bends, a shadow of 0.2 times 0.5, light 90° to each side, the full face                                                                                    | Reading                        |
| A button without glass                                                  | 0 for each number, also for the line of light                                                                                                                                                 | Reading, the light: own choice |
| Weight of a button without glass, and of its fill                       | What is left of the way. So a menu opens out of no glass                                                                                                                                      | Reading, in part               |
| The tint of the button                                                  | Its weight, and so much of the light at a finger                                                                                                                                              | Reading, the light: own choice |
| The lens gets                                                           | 75 high and 75 far, times the shorter side of the piece it goes to over 250, at most 1. On the spring of the size                                                                             | Model: 7                       |
| It begins                                                               | Flat, but 20 high when a menu opens from rest                                                                                                                                                 | Model: 7                       |
| It goes                                                                 | On opening from 96 ms, on 1 and 0.42. On closing from 80 ms, on 1 and 0.28                                                                                                                    | Model: 7                       |
| It bends                                                                | By the curve of the inner bend, and as much less than 75 as that is now. At most half the shorter side of the box of both high                                                                | Model: 7.3, a proposal         |
| Its way                                                                 | Halfway between the way out and the way from the middle, which is taken times the width over the height, down                                                                                 | Model: 2.21.8, 7               |
| The end of the lens                                                     | 0.0025 from its goal                                                                                                                                                                          | Model: 3.4                     |
| A Gaussian up to half a pixel                                           | None, because no blur of Android is narrower                                                                                                                                                  | Model: 11.3                    |
| How far the blur of both is drawn                                       | 3 times its Gaussian beyond both pieces, where less than 1 of 255 is left                                                                                                                     | Own choice, not seen           |
| The picture on top goes, comes back                                     | 1 and 0.2                                                                                                                                                                                     | Reading, back: own choice      |
| How far a menu is drawn on its way home                                 | 64 beyond it, more than any shadow here. As far beyond a row while its shadow shows, else 1                                                                                                   | Own choice                     |
| The least shadow of a row that shows                                    | 0.3 times the lift is 1/510, half a step of 8 bits                                                                                                                                            | Own choice                     |
| A button of a bar that leaves                                           | The spring that it goes on alone                                                                                                                                                              | Own choice                     |
| A button that is gone                                                   | 10 by 10, empty                                                                                                                                                                               | Reading                        |
| The end of a spring                                                     | 0.001 from its goal, for a share of the way 0.001 of 250                                                                                                                                      | Reading, the share: own choice |
| The button is the stronger one                                          | Up to half the way, so for the first 83 ms                                                                                                                                                    | Own choice                     |

The outline has these:

| What                                          | Value                                                                                                   | Source                                       |
| --------------------------------------------- | ------------------------------------------------------------------------------------------------------- | -------------------------------------------- |
| The distance, and what both bodies cover      | That to the nearer one, less than 0 inside                                                              | Model: 6.2                                   |
| The passes, their weights and when each comes | Those of iOS. A row of weights is a bell curve of variance 17.64 for a quarter, and of 10.24 for a half | Model: 6.5a to 6.5g                          |
| Between the pixels of the last picture        | Straight                                                                                                | Model: 6.5j                                  |
| Pixels in a dp                                | 3 on every phone, as the passes are given for that                                                      | Own choice                                   |
| Points of the first picture                   | 4 px apart. iOS has one for each pixel                                                                  | Own choice                                   |
| Where the pixels begin                        | 2.8 melts beyond both bodies                                                                            | Model: 6.2b, without the reach of the effect |
| Where the picture ends                        | 48 beyond both bodies, the end of the shadow                                                            | Model: 2.1.8                                 |
| The edge                                      | Half covered at 0, over one pixel                                                                       | Model: 6.2f                                  |
| How deep a way out is asked for               | 20, the height of the inner bend, or as deep as the lens is high                                        | Model: 2.1.3, 7                              |
| The shadow                                    | That of any glass, at the blurred distance                                                              | Model: 6.2g                                  |
| What the shadow leaves out under the menu     | All that is 1.5 melts inside. A melt moves an edge by at most 1.253                                     | Own choice, not seen                         |
| A distance in three colors                    | −512 to 512, in steps of 1/16384                                                                        | Own choice                                   |

[`FlightTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/FlightTest.kt) holds the flight to numbers of the model's twin, `model/twin/reference-twin.js`, with the reading's two changes: a full kick, and a button that ends anywhere inside the menu. So are the zoom, the blurs and the lens, and the glass to the frames of the reading. In a turn no number jumps, and without animations it ends at once.

The menu of a row it holds to the springs, worked out apart.

[`WordsTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/WordsTest.kt) finds the pixels of rest in the last frame of a flight, within 1 of 255, and in the first one out of a button without glass. So it does where a row is taken and given back.

On the way home that is within 2. The first frame differs from the open menu only where that is half clear.

A dark menu that is hardly there yet has the color between page and menu there, within 0.1 of 255, which no layer that fades can show.

It also draws steps 1 to 5 plainly for a frame in the middle of a flight, and looks up each pixel where the lens and then the glass bend it to. The skin has the same colors, within 4 of 255.

[`MeltTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/MeltTest.kt) sums up the passes of 6.5 once more, plainly. It holds that sum to the outline of the twin in five frames, within 0.02, and our neck to that sum in every frame of three flights, within 0.15.

## What is open

- Where iOS begins the pixels of a melt depends on an unknown reach (model 6.2b). The outline could be 0.34 off at one point, 0.012 on average.
- How iOS rounds in its picture of 16 bits is not known (6.5i).
- Nor is what it does on a screen without 3 pixels in a point.
- How the lens of iOS bends between its edge and its height is not known (G24). Ours does so like the inner bend, as the model proposes.
- When a menu begins to close, the blur of the page falls to a third in one frame. Two readings of iOS say so, but no film shows it.
- By the second one the blur below the edge may be half as wide in the first frames. That is not read to its end, and not drawn.
- The way of the tint, and that a button without glass counts as none, were read in part only.
- iOS was not read for the point that each zoom starts from (Z1). It is as the model proposes.
- Nor for its blurs: that a radius is the width of a Gaussian (G24), and that one below 0 is none (G23).
- In iOS a tap on the button closes an opening menu. Here an item comes to rest there, so a hand must judge how long the button leads.
- In iOS a held row goes on to a preview, in a corner of 32 if that has none. Here it stays at its lift.
- In iOS a row is held. Here a tap lifts it, together with its menu.
- Whether iOS draws the row over its menu was not read, nor what casts the shadow of a row without a ground.
- A view of a closing menu goes to a scale of 0.2, on 0.85 and 0.35. How that adds up was not read, so ours leaves it out.
- The menu of a row that is gone closes into an empty 10 by 10, in iOS where the preview was, here in its own middle.
- What the glass of a menu shows on its way home was not read.
- Whether a row cuts the menu of its value was not read. Here only the page does.
- In iOS a tile keeps its place among the others while its menu closes. Here the menu lies over all rows.
- How long the menu of a button goes that leaves its bar was not read. In iOS such a button also shrinks to half.
- iOS lets both pictures go when a list is loaded anew. Here the menu flies on.
- iOS puts a menu in a bar 8 from the side of the window. Ours keeps to the edge of its button.
