# What loads

How a page and its pictures come into view, as a part of the [renderer](ui_renderer.md). One rule covers a page that opens, a page that lands far away and a picture that is late.

## The rule

A place appears when it is ready and its page lets it in. A picture is ready when it is read, and words are from the start. What is kept in memory is there at once and never covered.

Until then a cover lies over the place, in the shape of what will be there, with the [corners](ui_skin.md#pictures) of a picture. It is in `colors.fill`, or in the [preview](ui_spec.md#interface) color of its picture.

Words have a bar for each line, as long as the line. Its ends are round, and the gap to the next bar is half as high as a bar.

The skin's [`light`](ui_skin.md#what-waits) runs from the start side to the end without a rest, as if behind the page, and the covers are its windows. So one light is in all of them, each at its own place.

It goes on while the page moves, and a cover that moves passes through it. Only Android's stretch at the end of a page takes the light along.

A page holds places back only while it waits, which is when it opens and when its thumb takes it far away. It ends its wait when every place in view is ready, when it moves, or after the skin's `wait`. Then it lets in what is ready, each place at its `turn`.

A group with a new id opens too, for it is another content (P4.2), such as the same songs in another order. So a screen says nothing about loading.

Under the thumb a page passes while no line in view stays at the place it goes to next. A line is then in view for a few frames, and a picture would come when it goes. So a place that has no picture asks only when a line stays or the finger rests, and then at once.

| Contract line    | A picture                                                                                                                                                                                                                             | The page around it                                                                                                                                                                                                                |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show a picture of the app in a place that does not wait for it                                                                                                                                                                        | Let in together what is in view                                                                                                                                                                                                   |
| Given            | A `Picture`, the app's `Pictures`, and the skin's fill and movement                                                                                                                                                                   | Its scroll place, whether it passes, its groups, and the skin's `wait`, `turn`, `light` and `wave`                                                                                                                                |
| Can be           | As large as `spacing` says, or as wide as its tile. Covered, fading in, or whole                                                                                                                                                      | Waiting or not. A group opens until its first wait ends, and only then its words wait too                                                                                                                                         |
| Reports          | Nothing. Once its place has a size, it asks the app                                                                                                                                                                                   | Nothing                                                                                                                                                                                                                           |
| Always true      | It has its size from the start, and no frame waits. A missing one keeps its cover. A place that goes takes its question along. None asks while the page passes. One that grows shows what it has until more comes. Memory has a bound | Words that were shown are never covered again. A missing picture holds nothing back, and a slow one no longer than `wait`. A page that you come back to has opened. With the phone's animations off there is no light and no turn |
| Relies on        | The app: it reads on another thread, does not throw, and gives a picture that changes a new name. Compose: `LaunchedEffect` ends with its place                                                                                       | Compose: a grid says what is in view, and `MotionDurationScale` is 0 where animations are off. A state read while drawing draws only the layer around it again                                                                    |
| How it is proven | [`PicturesTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/PicturesTest.kt)                                                                                                                     | `PicturesTest`: a page that opens, one that moves, one that is shown again, another view, the light on every color, on a page that coasts, stops and is held, and its end, and the landing of the thumb                           |
| How it is judged | By eye: the fade. The frame time of a list with pictures is measured on a phone, in the release build                                                                                                                                 | By eye: the bars, the light and the order. Their frame time is measured in the same way                                                                                                                                           |

## What happens when

| When                                                     | What is seen                                                                        |
| -------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| A page opens with some pictures kept                     | Those and their words are there. The others come in turn                            |
| A page has no picture                                    | It is there at once                                                                 |
| None of the page's lists stays, as with another sort     | The new view is at its top, and opens. One that was shown before is there at once   |
| A list comes or goes beside one that stays               | The scroll place stays, and only the new one opens                                  |
| The page moves while it waits, or before a turn has come | All words are there at once, and so is each picture that is read                    |
| A picture comes after the wait                           | It fades in by itself                                                               |
| The columns or the skin change                           | The page goes on waiting in the new look. If its scroll place changes, it has moved |
| Back or another tab before the wait ends                 | The page opens anew when it is shown again                                          |
| The thumb lands                                          | Only pictures wait. Words are there while the page passes and after                 |

## What it costs

The light is drawn once per frame, in a layer around the grid, so no element is composed, laid out or recorded again for it. Each cover in view is drawn once more there, with the light as its paint. No pixel beside a cover is worked out, and the layer ends where the grid does.

It costs the same in a frame that scrolls. Only pictures are covered on a page that moves, so at most one cover for each element.

All covers share one gradient, and the canvas moves in its place, for a gradient that moves would be made anew in each frame. The clock runs as long as something is covered, whatever the page does. The light follows from the time of the frame alone, so it does not jump when the page stops.

The phone builds a program for each kind of drawing, not for each color, size or place. A gradient takes up to four: for bars and for pictures, each whole and fading. It builds them when they are first seen and keeps them on its disk.

A picture without a file leaves the light at once. The place keeps its quiet cover.
