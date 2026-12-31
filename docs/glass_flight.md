# Glass flight

How a menu comes out of its button and goes back, as a part of the [glass skin](skin_glass.md). The two are one piece of glass: the button lets go of a drop, the drop becomes the menu, and what is left of the button melts into it. When a menu is open is [the renderer's](opening.md#a-menu).

## The rule

There are two bodies, the menu and the button. Each has a size, a place, a corner and what lies on it. Close together, their outlines run into each other like drops, by one length, the melt. Every number is on a spring, and keeps its value and its speed when the menu is turned round (P5.1).

The skin draws both in one piece of glass, with one shadow and one line of light. So it takes the button as a [`Source`](ui_skin.md#purpose), from the first frame until the menu is gone. The glass is the menu's while that opens, and the button's while it closes. What lies on each is cut by the outline of both.

The button is one piece with the icons beside it if they share their glass. It is where the button is now, also when the page scrolls. If it is gone, the menu closes into an empty box in its own middle.

The menu is laid out once, where it rests, and only its drawing flies. So it has its touches there from the first frame (P6.3). It flies home from the size it has then. It is at rest when every spring has ended. From then on it is drawn as any other glass, and costs no more.

A menu flies only out of a button of a `Toolbar`. That of a row or a value grows, and so does a submenu. So does every menu where the phone draws no glass.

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
| How deep a way out is asked for               | 20, the height of the inner bend                                                                        | Model: 2.1.3                                 |
| The shadow                                    | That of any glass, at the blurred distance                                                              | Model: 6.2g                                  |
| What the shadow leaves out under the menu     | All that is 1.5 melts inside. A melt moves an edge by at most 1.253                                     | Own choice, not seen                         |
| A distance in three colors                    | −512 to 512, in steps of 1/16384                                                                        | Own choice                                   |

[`FlightTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/FlightTest.kt) holds the flight to numbers of the model's twin, `model/twin/reference-twin.js`, with the reading's two changes: a full kick, and a button that ends anywhere inside the menu.

[`MeltTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/MeltTest.kt) sums up the passes of 6.5 once more, plainly. It holds that sum to the outline of the twin in five frames, within 0.02, and our neck to that sum in every frame of three flights, within 0.15.

## What is open

- Where iOS begins the pixels of a melt depends on an unknown reach (model 6.2b). The outline could be 0.34 off at one point, 0.012 on average.
- How iOS rounds in its picture of 16 bits is not known (6.5i).
- Nor is what it does on a screen without 3 pixels in a point.
- iOS zooms what lies on both on the way like a lens (model 7, 8.5), and blurs what is weak (8.3). Here it only fades.
- In iOS the value of a row flies too. Here it [grows](opening.md#a-menu) as before.
- In iOS a tap on the button closes an opening menu. Here an item comes to rest there, so a hand must judge how long the button leads.
- iOS puts a menu in a bar 8 from the side of the window. Ours keeps to the edge of its button.
- Two menus of one shared glass that fly at the same time share its one picture, and so its strength.
