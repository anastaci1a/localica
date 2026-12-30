# Glass flight

How a menu comes out of its button and goes back, as a part of the [glass skin](skin_glass.md). The two are one piece of glass: the button lets go of a drop, the drop becomes the menu, and what is left of the button melts into it. When a menu is open is [the renderer's](opening.md#a-menu).

## The rule

There are two bodies, the menu and the button. Each has a size, a place, a corner and what lies on it. Close together, their outlines run into each other like drops, by one length, the melt. Every number is on a spring, and keeps its value and its speed when the menu is turned round (P5.1).

The skin draws both in one piece of glass, with one shadow and one line of light. So it takes the button as a [`Source`](ui_skin.md#purpose), from the first frame until the menu is gone. The glass is the menu's while that opens, and the button's while it closes. What lies on each is cut by the outline of both.

The button is one piece with the icons beside it if they share their glass. It is where the button is now, also when the page scrolls. If it is gone, the menu closes into an empty box in its own middle.

The menu is laid out once, where it rests, and only its drawing flies. So it has its touches there from the first frame (P6.3). It is at rest when every spring has ended. From then on it is drawn as any other glass, and costs no more.

A menu flies only out of a button of a `Toolbar`. That of a row or a value grows, and so does a submenu. So does every menu where the phone draws no glass.

## The outline

It is where a blur of both bodies, as wide as the melt, is half as strong. iOS blurs a picture of them. Here the program of the glass works it out for each pixel, and gets the way to the edge and the depth below it as for any glass.

It adds up six rows, up to 2.3 melts above and below the pixel. Across, the blur of a row is exact. A body counts in a row by the share of its height that it covers, for whole rows would show as steps along a level edge. What both bodies cover counts once.

Beyond 2.3 melts from the edges, and without a melt, the depth is that of the nearer body. Below a melt of 4 the two go over into each other, because the rows know only round corners and not soft ones.

Against a blur worked out exactly it is .54 off in the middle frame and 1.8 in the worst of twenty. Twelve rows (`ROWS` in `Glass.kt`) are .32 and .79 off, but every tenth frame then took over 16 ms of GPU time on a Galaxy A35. Now one or two of a hundred do.

## The values

"Model" is a row of `model/10-popup.md` in the [model of the glass](https://github.com/anastaci1a/liquid-glass). "Reading" is what was read from iOS 26 (23G90) after it, and wins. A length there is taken as a dp here. A spring is given as damping and response in seconds.

| What                                                                    | Value                                                                                                                                                                                                  | Source                         |
| ----------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------ |
| Opening: size, place, corner, strength, and the menu back from its kick | 0.75 and 0.35                                                                                                                                                                                          | Model: 3.2                     |
| Closing: the same, and the button's kick                                | 0.8 and 0.49                                                                                                                                                                                           | Model: 3.2                     |
| The menu's kick                                                         | 1 and 0.14                                                                                                                                                                                             | Model: 3.2                     |
| The melt comes, goes                                                    | 1 and 0.07, 1 and 0.42                                                                                                                                                                                 | Model: 3.2                     |
| The melt                                                                | 20, and 0 when it is 1/9 from that                                                                                                                                                                     | Model: 3.1, 3.4                |
| It goes from                                                            | 224 ms on opening, 80 on closing                                                                                                                                                                       | Model: 4.4, 4.5                |
| The menu goes back from its kick, and gets its own corner               | From 80 ms                                                                                                                                                                                             | Model: 4.4, 4.5                |
| The button goes back from its kick                                      | From 112 ms                                                                                                                                                                                            | Model: 4.5                     |
| The menu begins as                                                      | A circle in the middle of the button, half as large as that is high. Its corner grows from half of its width toward all of it, until it gets its own                                                   | Model: 5.2                     |
| The button ends as                                                      | A circle of 0.25 of its shorter side, 0.25 of the way to the middle of the menu, but inside it                                                                                                         | Model: 5.2, inside: reading    |
| The kick of a menu                                                      | 80 times its height less 60, over 140, but at least half and at most all of 80. That times how large the menu is by then. Down if the middle of the button is in the upper half of the window, else up | Model: 5.4, the way: reading   |
| The kick of the button, on closing                                      | Half as far, the other way                                                                                                                                                                             | Model: 5.4                     |
| Strength of what lies on the menu                                       | How far it is on its way                                                                                                                                                                               | Model: 3.1, 8.3                |
| Strength of what lies on the button                                     | What is left of that, and over 0.65 without glass                                                                                                                                                      | Model: 3.1, 8.3                |
| A button that is gone                                                   | 10 by 10, empty                                                                                                                                                                                        | Reading                        |
| The end of a spring                                                     | 0.001 from its goal, for a share of the way 0.001 of 250                                                                                                                                               | Reading, the share: own choice |
| The button is the stronger one                                          | Up to half the way, so for the first 83 ms                                                                                                                                                             | Own choice                     |

The outline has these:

| What                                         | Value                                                                                  | Source                                                     |
| -------------------------------------------- | -------------------------------------------------------------------------------------- | ---------------------------------------------------------- |
| Where the blur is cut                        | At 0.5, with nothing added for what a small body loses                                 | Reading                                                    |
| Rows, how far they go                        | 6, 2.3 melts                                                                           | Own trial                                                  |
| Rows of the shadow                           | 6                                                                                      | Own trial                                                  |
| The blur of the shadow                       | 0.7 of its [width to one side](skin_glass.md#where-the-values-come-from), so 17 for 24 | Own trial: the bell curve nearest to the soft edge at rest |
| The area below a bell curve, and its inverse | Two short formulas, off by at most 0.00001 and 0.003                                   | Abramowitz and Stegun, 26.2.16 and 26.2.22                 |

[`FlightTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/FlightTest.kt) holds the flight to numbers of the model's twin, `model/twin/reference-twin.js`, with the reading's two changes: a full kick, and a button that ends anywhere inside the menu.

## What is open

- iOS zooms what lies on both on the way like a lens (model 7, 8.5), and blurs what is weak (8.3). Here it only fades.
- In iOS the value of a row flies too. Here it [grows](opening.md#a-menu) as before.
- In iOS a tap on the button closes an opening menu. Here an item comes to rest there, so a hand must judge how long the button leads.
- iOS puts a menu in a bar 8 from the side of the window. Ours keeps to the edge of its button.
- Two menus of one shared glass that fly at the same time share its one picture, and so its strength.
