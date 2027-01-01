# Glass controls

How a switch, a slider and the mark of the chosen tab look, as a part of the [glass skin](skin_glass.md). What a finger does to them is [the renderer's](ui_renderer.md#purpose).

## The rule

At rest nothing here is glass. A white pill lies on a flat track, in the switch and in the slider alike. A switch that is on is green, whatever the accent is. A slider has the accent up to the middle of its thumb.

Under a finger the pill grows and turns into a lens of clear glass. The lens bends the track and its color, and [stretches](#the-stretch) as the thumb gets faster. No light follows the finger (2.16.4). When the finger is gone, the pill comes back.

A tap on a switch does the same: the thumb crosses as glass and lands as a pill. A switch that anything but a finger changes only slides.

All of this is the same on every surface, also on the glass of a sheet or a dialog. It also is on a [solid surface](skin_glass.md#reduce-transparency), but on a phone that draws no glass the pill stays a pill.

## The values

Where there are two values, the first is for light and the second for dark. The last column is a row in the [model of the glass](https://github.com/anastaci1a/liquid-glass). A length there is taken as a dp here.

| What                    | Value                                                                             | Model                  |
| ----------------------- | --------------------------------------------------------------------------------- | ---------------------- |
| Switch                  | 63 wide, 28 high, a capsule                                                       | 2.15.1                 |
| Its track               | [systemGreen](skin_glass.md#the-colors), and off tertiaryLabel                    | iOS, instead of 2.15.2 |
| Its thumb               | 37 by 24, 2 from the edge, white at 1 and 0.85                                    | 2.15.1, 2.15.3         |
| Track of a slider       | 6 high, from side to side, black at 0.1 and white at 0.1                          | 2.15.4, 2.15.5         |
| Track of a playback bar | 7 high                                                                            | 2.15.8                 |
| Thumb of a slider       | As large as that of a switch, white in both                                       | 2.15.4, 2.15.5         |
| Its shadow              | Black at 0.14, 1 down, a Gaussian of 5                                            | 2.15.5                 |
| Switched off            | At once the whole control, with its shadow, as one picture at 0.5. Its words stay | 2.15.9                 |

### Under a finger

A spring is given by its damping and its response in seconds. M is the shorter side of the thumb.

| What               | Value                                                                                                     | Model  |
| ------------------ | --------------------------------------------------------------------------------------------------------- | ------ |
| Growth of a switch | To 58 by 38.33, around the middle of the thumb, with the glass                                            | 2.16.2 |
| Growth of a slider | 1.55 times, in the same way                                                                               | 2.16.2 |
| It becomes glass   | On 0.625 and 0.27, [each number evenly](#the-way-to-glass)                                                | 2.16.3 |
| It becomes a pill  | On 0.7 and 0.5, and 0.22 s after it began to be glass at the soonest                                      | 2.16.3 |
| A turn on its way  | Adds to its speed what the new spring does in 0.032 s up, or in 0.016 s down                              | 2.16.3 |
| Stretch            | Wider by 0.15 and lower by 0.25 for each 2000 per second and second to the right, the reverse to the left | 2.16.5 |
| Its limit          | A tenth, and beyond it at most a fifteenth more                                                           | 2.16.5 |
| Its spring         | 0.56 and 0.444, toward the mean of the last frames, where a new one counts 0.3 at 120 per second          | 2.16.5 |
| Its shift          | 0.2 of the width it loses, times how wide it is as a share                                                | 2.16.5 |
| A switch crosses   | On 1 and 0.3                                                                                              | 2.16.8 |
| Its track          | Gets its color on 1 and 0.68, and loses it on 1 and 0.4                                                   | 2.16.8 |

A tap on a switch runs the same way as a hold, only shorter: it becomes glass when the switch [has the finger](ui_renderer.md#purpose), and a pill again when the finger is gone, but not before the shortest time is over. [`LensTest`](../skin_glass/src/test/kotlin/io/github/anastaci1a/localica/skin/glass/LensTest.kt) holds the code to the times that the model computes for a tap.

### The stretch

The stretch follows from how fast a lens gets faster, so it depends on the time in which that is measured. A finger moves in the time of the clock, whatever the phone's setting for animations is, and following it is no animation.

- While a finger holds a lens, the way of the mark after it, the measure and the spring of the stretch keep the time of the clock.
- Let go, all three run in the time of the animations. So a slower lens draws the same curve, only later.

That way the stretch is that of iOS at every setting. With animations off there is none. The growth and the glass keep the time of the animations in both cases.

The stretch does not jump when the time changes, but the speed that is seen does, unless the setting is 1x. So the mark changes its speed when a finger takes it or lets it go, also in a tap: at 3x it goes on a third as fast. This departs from P5.1.

A frame counts as long as it lasts: a new one counts 1 - 0.7^(120 t) after t seconds of that time. The model leaves the rate open, and 120 is our choice.

### The mark of the tab bar

The mark lies behind the words of all tabs. Under a finger it becomes the same lens as a thumb and follows, and it lands on the tab that is chosen. A tap takes it the same way. A new finger takes it from where it is, and as fast as it is unless [the time changes](#the-stretch).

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

When the bar changes its width, the mark goes along with its tab.

The row of tabs is recorded once, as commands. The bar shows that record in the color of all words, and the lens shows it in the accent. The bar leaves out what the lens covers, so a word that is partly below it has two colors.

The lens lies above the lights of the bar and has none of its own (2.16.4). It shows the bar as it is drawn, with its lights, and what lies behind the bar beyond that. So the bar is drawn once more, only as far as the lens, and then the program runs over the lens.

The words lie in the same layer, below that picture, because they bend in their own way and never split. At rest there is no lens and no record.

The gray is one path with the [soft ends](skin_glass.md#how-glass-is-drawn) of the bar. It is blended, so it may lie nowhere twice. As a rounded rectangle it could: Skia draws the upper and the lower corners apart, and at half the height rounding lets them overlap in one row.

On a bar that is solid the flat mark slides, and each word keeps its color until a tab is chosen. With Reduce Transparency iOS keeps the lens, whose words then do not bend (2.3.27).

### Clear glass

It is the [one glass](skin_glass.md#how-glass-is-drawn) with these numbers of its own:

| What                            | Value                                                                                                                      | Model  |
| ------------------------------- | -------------------------------------------------------------------------------------------------------------------------- | ------ |
| Blur                            | None in the mark. In a thumb a ring inside the outline, and [on the way](#the-way-to-glass) in a switch the page           | 2.3.26 |
| Inner bend, over the bar        | 0.1 M high, 0.25 M far                                                                                                     | 2.3.3  |
| Inner bend, over a track        | 0.18 M high, 0.5 M far                                                                                                     | 2.3.3  |
| Bend of all below, before those | Outward, 36 high, and with the lift 50 to 9 far below a switch, 0 to 9 below the mark                                      | 2.3.29 |
| Bend of the words               | 0.16 M high, 0.25 M far                                                                                                    | 2.3.27 |
| Outer bend                      | None                                                                                                                       | 2.3.5  |
| Face                            | The color and 0.1 · (1 − its luma) in both tones, and 0.97 of that, over a track. The color alone over the bar             | 2.3.7  |
| Shadow                          | 7 down, soft over 8. Around a thumb 0.18 of the color below, around the mark black at 0.1                                  | iOS 26 |
| Shadow inside                   | Black at 0.12, 7 down, a Gaussian of 3                                                                                     | 2.3.28 |
| Edge light, top left            | The gray of what is there 0.3 times and 0.2 more, its color 1.2 times                                                      | 2.3.10 |
| Edge light, bottom right        | Of a strength k on other glass k / (3 - 2k). White in light. In dark the gray 0.5 times and 0.75 more, its color 1.5 times | 2.3.10 |

The shadow is that of iOS 26.6.2, where the model has none (2.16.3). It is the same in light and dark. Around a thumb it has the hue of the tint, a quarter of its HSL saturation, and a lightness of 0.45. So it darkens a light page and lightens a dark one.

The tint is the accent for a slider, and for a switch the color of its track, on or off. How opaque it is does not count. `BarsTest` holds the colors below a held switch.

A switch has the glass of a slider, each number by its own M. That is a reading of iOS 26.6.2, which ran its own builder of the glass. The model still says that the lens of a switch bends only outward and splits no colors (2.3.21, 2.3.22, 2.3.26, G99), and is wrong there.

What differs is the page below that glass, which bends first. The glass then takes it from where its own bend lands. So a held switch looks 18.1 further in at its outline, 2.3 further out at 4 inside, and 1.1 further out near its middle.

Below the mark the bar bends along with the page, before the glass does. So the edge of the bar, which lies 4 inside the held lens, shows at 1.8 and at 7.5 inside. By the glass alone it would show nowhere.

Of the page a lens records only the pixels that lie wholly inside its box, and beyond them the last one goes on. So iOS does it below a switch and in a tab bar (`capture_backdrop`, 26.6.2). In iOS a slider records no page, so that ours goes the same way is our own choice.

Beyond the window a lens shows white, and in dark black. If Android cut the picture at the clip, it would be black from there on. So `RendererTest` holds that the lens is never darker than its edge light, on the page and on a sheet.

The outline of a thumb is sharp, and so is its middle. Between them, most of all 4.5 inside, each pixel is the mean of four places around it. They are 1 - d / 10 away, where d is the depth and the length of the inner bend there together.

The four places are our own choice. A softened copy comes a little closer to Apple's blur, but takes another layer in every frame.

At its edge the colors come apart (2.3.22). The lens as it is by then, with the surface around it, is read seven more times along a shift. Red comes from the one end, green from the middle and blue from the other end.

| What                 | Value                                                                                        | Model  |
| -------------------- | -------------------------------------------------------------------------------------------- | ------ |
| Strength             | All at the outline, evenly down to nothing at 0.2 M inside                                   | 2.3.23 |
| Shift                | M / 19, turned by 15° from along the edge, times width by height across and the reverse down | 2.3.24 |
| Its width and height | Those of the lens and M / 19 more on every side. This is our own choice (G86)                | 2.3.24 |
| Red                  | 1/2, 1/3 and 1/6 at 1, 2/3 and 1/3 of the shift                                              | 2.3.25 |
| Green                | 1/3 at 0, 2/9 at 1/3 and 1/9 at 2/3 of it, to both sides                                     | 2.3.25 |
| Blue                 | As red, on the other side                                                                    | 2.3.25 |

Red and blue so lie 4.5 apart at the top of a thumb and 8.4 at that of the mark. A stretch draws all of this along as a scale, so nothing jumps. That is our own choice too (G86).

#### The way to glass

A lens does not fade in. Its glass covers all below it from the first frame, and each of its numbers goes evenly with the lift p, from nothing to the value above. These do not start at nothing:

| What                                         | At rest | Lifted |
| -------------------------------------------- | ------- | ------ |
| Bend of the page below a switch              | 50      | 9      |
| Blur of that page, a Gaussian of 6 · (1 - p) | 6       | 0      |
| Pill of the thumb                            | 1       | 0      |
| Shift of the split                           | -5      | M / 19 |
| How much the edge light fades inward         | 0.7     | 1      |
| Its amount at the bottom right               | 0.5     | 0.25   |

In a switch the page is bent first, then cut to the outline, and then blurred. So the blur thins out at the outline, and the plain page shows through there. The white pill lies over that, and the glass over both.

Its picture changes in one frame, on the way up and down, once the first whole pixels beyond the track lie in its box. With 3 pixels to a dp it is then 28.67 high, and with 2.48 it is 28.63. This jump is that of iOS, which has it at 28.67 too.

The numbers are those of iOS 26.6.2. An amount a makes k / (1 + (1 - k) · (1 / a - 2)) of a strength k. M is that of the lifted thumb all the way. For the mark it is that of the moment, which is our own choice.

The bend and the blur take a layer of their own, only on the way. Past a lift of 1 there is no blur, and all else goes on. `LensTest` holds the bends and the blur to these numbers, and `BarsTest` that no hard edge is in the lens on its way.

#### Where it is drawn

The surface on which a control lies draws its lens, last of all. So the lens shows the finished surface: its glass, its lights, the row and the track. No glass sees itself, and neither the row nor the surface cuts the lens or its shadow, which falls on what lies around it too.

For that the surface is drawn once more, only as far as the lens and as commands, not as a picture. It leaves the thumb out, which fades below the glass. Nothing is drawn twice at rest.

## What is open

These depart from iOS. The first three hold in every skin, by decision of the owner:

- A playback bar and the volume have no thumb. The round outline of the track cuts what fills it.
- A finger anywhere on a slider has it, and a switch changes while it slides.
- A finger chooses the tab nearest to the goal of the lens, not the one below itself.
- The volume is 6 high like any slider, not 7 (2.15.8).
- A switch that is switched off under a finger does not flip, by our own decision (P6.1). In iOS it flips when the finger lifts.
- The lens of a control that is switched off under a finger is gone at once. In iOS it lands.
- A slider has no marks for its steps and no pictures at its ends (2.15.7).
- A held thumb is under the finger at once, where Apple's switch flips after 25 of travel (2.16.6).
- Where something can scroll, a thumb becomes glass after 0.1 s or a movement sideways, not after 0.15 s (2.16.1).
- The track of a switch changes its color as a whole, not along a strip that moves with the thumb (G98).
- A switch stretches with the numbers of a slider. Its own are 2020 for 2000, and 0.894 and 1.102 for its limits (2.16.5).
- A slider does not stretch past its ends, is not thrown, and does not cling to its steps (2.16.11 to 2.16.13).
- Nothing here is felt as a tick (2.16.9, 2.16.14).
- A track without a thumb does not grow while it is held (2.15.8).
- The glass of a switch was read from the code of iOS, not seen on a phone. How Apple draws the inner end of the ring is open.
- The colors of the edge light of a switch in dark were not read.
- A thumb has the split, the ring and the bend of iOS 26. iOS 27 has neither of the first two, and bends 0.3 M far.
- The shadow of a lens is that of iOS 26. iOS 27 has another one, always black.
- The edge light at the bottom right is as wide as the other. Apple's is 200° and not 90° (2.3.10).
- The accent does not color the edge light (2.3.10).
- The colors come apart also where the phone asks for less motion (2.3.31).
- How iOS mixes the page into a lens in the last pixel of its outline was not read, nor what it does past a lift of 1.
- In dark the pill below the glass is that of the thumb, white at 0.85. In iOS it is white.
- The lens of the tab bar bends the bar along with the page. That follows from the order of Apple's layers, and was not seen on a phone (2.3.29).
- It has the edge light of a thumb, not one of its own (2.3.10).
- It has no shortest time of 0.22 s, so after a very quick tap it may land before it is all glass (2.10.3).
- Its stretch has one spring, not another one at rest, and its size changes with the lift alone (2.10.5, 2.10.6).
- The stretch is not measured anew after a gap above 0.05 s, which only a stutter has (2.10.6).
- The stretch is measured without the lens's own shift, which would change it by less than 0.01 (2.10.6).
- Compose counts a spring in whole milliseconds. So after a tap at three times the time the mark gets 0.94 wide, not 0.92.
- A finger that lifts at the edge of the window chooses a tab, where Apple's may be on its way home (2.10.10).
