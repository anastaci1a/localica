# Glass controls

How a switch, a slider and the mark of the chosen tab look, as a part of the [glass skin](skin_glass.md). What a finger does to them is [the renderer's](ui_renderer.md#purpose).

## The rule

At rest nothing here is glass. A white pill lies on a flat track, in the switch and in the slider alike. The accent is the color of a switch that is on, and of a slider up to its thumb.

Under a finger the pill grows and turns into a lens of clear glass. The lens bends the track and its color, and stretches as the thumb gets faster. No light follows the finger (2.16.4). A switch that is tapped crosses as the same lens. When the finger is gone, the pill comes back.

In a sheet, a dialog or a menu the thumb stays a white pill, because glass never lies on glass (P2.5, 1.4.14). So it does on a phone that draws no glass, or asks for solid surfaces.

## The values

Where there are two values, the first is for light and the second for dark. The last column is a row in the [model of the glass](https://github.com/anastaci1a/liquid-glass). A length there is taken as a dp here.

| What                    | Value                                                    | Model          |
| ----------------------- | -------------------------------------------------------- | -------------- |
| Switch                  | 68 wide, 30 high, a capsule                              | 2.15.1         |
| Its track, off          | (120, 120, 128) at 0.16 and 0.32                         | 2.15.2         |
| Its thumb               | 38 by 25, 2.5 from the edge, white at 1 and 0.85         | 2.15.1, 2.15.3 |
| Track of a slider       | 6 high, from side to side, black at 0.1 and white at 0.1 | 2.15.4, 2.15.5 |
| Track of a playback bar | 7 high                                                   | 2.15.8         |
| Thumb of a slider       | White in both                                            | 2.15.5         |
| Its shadow              | Black at 0.14, 1 down, a Gaussian of 5                   | 2.15.5         |
| Switched off            | Each color at half its strength, and no shadow           | 2.15.9         |

### Under a finger

A spring is given by its damping and its response in seconds. M is the shorter side of the thumb.

| What              | Value                                                                                                     | Model  |
| ----------------- | --------------------------------------------------------------------------------------------------------- | ------ |
| Growth            | 1.55 times, around its middle                                                                             | 2.16.2 |
| It becomes glass  | On 0.625 and 0.27, and all of it is there after a quarter of the way                                      | 2.16.3 |
| It becomes a pill | On 0.7 and 0.5                                                                                            | 2.16.3 |
| Stretch           | Wider by 0.15 and lower by 0.25 for each 2000 per second and second to the right, the reverse to the left | 2.16.5 |
| Its limit         | A tenth, and beyond it at most a fifteenth more                                                           | 2.16.5 |
| Its spring        | 0.56 and 0.444, toward the mean of the last frames, where a new one counts 0.3                            | 2.16.5 |
| Its shift         | 0.2 of the width it loses                                                                                 | 2.16.5 |
| A switch crosses  | On 1 and 0.47, with the color of its track                                                                | 2.16.6 |

### The mark of the tab bar

The mark lies behind the words of all tabs. Under a finger it becomes the same lens as a thumb and follows, and it lands on the tab that is chosen. A tap takes it the same way. A new finger takes it from where it is, as fast as it is.

| What             | Value                                                            | Model          |
| ---------------- | ---------------------------------------------------------------- | -------------- |
| Growth           | By 8 on every side, on 1 and 0.25, and back on the same          | 2.10.2         |
| It becomes glass | As a thumb does, while the gray goes evenly with the lift        | 2.10.2         |
| The words in it  | 1.16 times as large, in the accent                               | 2.10.2, 2.10.9 |
| It lands         | Once it is nearer than 8 to its tab                              | 2.10.3         |
| It follows       | On 0.85 and 0.2 while the finger moves, and else on 0.85 and 0.4 | 2.10.5         |
| It ends          | At the edge of the bar                                           | 2.10.8         |
| Stretch          | As a thumb, but for each 2500, and between 0.75 and 1.15         | 2.10.6         |
| Its spring       | 0.9 and 0.5                                                      | 2.10.6         |

The row of tabs is recorded once, as commands. The bar shows that record in the quiet color, and the lens shows it in the accent. The bar leaves out what the lens covers, so a word that is partly below it has two colors.

The lens lies above the lights of the bar and has none of its own (2.16.4). It draws the words and not the glass below them, which shows between them. So the program runs over the lens once more, without a blur. At rest there is no lens and no record.

On a phone that draws no glass the flat mark slides, and each word keeps its color until a tab is chosen.

### Clear glass

It is the [one glass](skin_glass.md#how-glass-is-drawn) with these numbers of its own:

| What                     | Value                                                                                                           | Model  |
| ------------------------ | --------------------------------------------------------------------------------------------------------------- | ------ |
| Blur                     | 1.5 times that of other glass of this size, at any size                                                         | 2.3.1  |
| Inner bend, over words   | 0.2 M high, 0.25 M far, outward, growing with the lift                                                          | 2.10.2 |
| Inner bend, over a track | 0.18 M high, 0.5 M far                                                                                          | 2.3.3  |
| Outer bend               | None                                                                                                            | 2.3.5  |
| Face                     | 0.9 of the color and 0.1 of white in both tones over a track, and the color alone over words                    | 2.3.7  |
| Shadow                   | None while it is lifted                                                                                         | 2.16.3 |
| Edge light, top left     | The gray of what is there 0.3 times and 0.2 more, its color 1.2 times                                           | 2.3.10 |
| Edge light, bottom right | Half as strong as on other glass. White in light. In dark the gray 0.5 times and 0.75 more, its color 1.5 times | 2.3.10 |

Over the words of the tabs it has no blur (2.10.2).

The renderer records the track alone in a layer, as commands and not as a picture. The lens sees that layer on the plain color of the page. So the page is recorded once as before, and no glass sees itself. At rest the lens draws nothing.

## What is open

These depart from iOS. The first two hold in every skin, by decision of the owner:

- A playback bar and the volume have no thumb. The round outline of the track cuts what fills it.
- A finger that rests on a slider takes it, and a switch changes while it slides.
- A slider has the thumb of a switch, which is 1 wider and 1 higher than its own (2.15.4). So a skin names one size.
- What fills a slider ends at its share of the track, not in the middle of the thumb (2.15.6). The thumb covers that end.
- The volume is 6 high like any slider, not 7 (2.15.8).
- A control that is switched off fades color by color, not as one picture (2.15.9). So the track shows a little through the thumb.
- A slider has no marks for its steps and no pictures at its ends (2.15.7).
- A held thumb is under the finger at once, where Apple's switch flips after 25 of travel (2.16.6).
- The thumb of a switch grows around its middle, not outward (2.16.2).
- A tap has no timeline of its own (2.16.8). The springs of the lift and of the crossing run together.
- A slider that is tapped shows no lens, because its value is there at once.
- A switch that the app changes crosses as a lens too.
- The pill fades with the lift in both, not in 0.2 s of its own, and glass has no shortest time (2.16.3).
- The glass has no inner shadow (2.16.3).
- A slider does not stretch past its ends, is not thrown, and does not cling to its steps (2.16.11 to 2.16.13).
- Nothing here is felt as a tick (2.16.9, 2.16.14).
- A track without a thumb does not grow while it is held (2.15.8).
- How far clear glass blurs is our own choice (G15). It takes the ratio of the two numbers in the model, 2 to 4/3.
- The edge light at the bottom right is as wide as the other. Apple's is 200° and not 90° (2.3.10).
- Both edge lights fade to 0.3 over their depth as on other glass, not to nothing (2.3.10).
- The accent does not color the edge light (2.3.10).
- The lens of the tab bar has no inner shadow (2.10.2), and none around it (2.3.8).
- It has the edge light of a thumb, not one of its own (2.3.10).
- It has no shortest time of 0.22 s, so after a very quick tap it may land before it is all glass (2.10.3).
- It does not bend the glass of the bar below it, which would need that glass as a layer (2.10.2).
- Its stretch has one spring, not another one at rest, and its size changes with the lift alone (2.10.5, 2.10.6).
- A finger that lifts at the edge of the window chooses a tab, where Apple's may be on its way home (2.10.10).
- Its edge light takes the glass between the words as white in light and black in dark. That is our own choice.
- The lens of a thumb sees neither the words of the row nor the color of a row that is pressed.
