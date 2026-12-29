# Glass controls

How a switch and a slider look, as a part of the [glass skin](skin_glass.md). What a finger does to them is [the renderer's](ui_renderer.md#purpose).

## The rule

At rest nothing here is glass. A white pill lies on a flat track, in the switch and in the slider alike. The accent is the color of a switch that is on, and of a slider up to its thumb.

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

## What is open

These depart from iOS. The first two hold in every skin, by decision of the owner:

- A playback bar and the volume have no thumb. The round outline of the track cuts what fills it.
- A finger that rests on a slider takes it, and a switch changes while it slides.
- A slider has the thumb of a switch, which is 1 wider and 1 higher than its own (2.15.4). So a skin names one size.
- What fills a slider ends at its share of the track, not in the middle of the thumb (2.15.6). The thumb covers that end.
- The volume is 6 high like any slider, not 7 (2.15.8).
- A control that is switched off fades color by color, not as one picture (2.15.9). So the track shows a little through the thumb.
- A slider has no marks for its steps and no pictures at its ends (2.15.7).
