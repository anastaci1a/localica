# What loads

How a page and its pictures come into view, as a part of the [renderer](ui_renderer.md). One rule covers a page that opens, a page that lands far away and a picture that is late.

## The rule

A place appears when it is ready and its page lets it in. A picture is ready when it is read, and words are from the start. What is kept in memory is there at once and never covered.

Until then a cover lies over the place, in the size of what will be there. Over a picture it has the [preview](ui_spec.md#interface) color, or `colors.fill` without one. Over words it is a bar in `colors.fill` with the outline `shapes.control`. The skin's [`filter`](ui_skin.md#what-waits) lies over all covers of a page.

A page holds places back only while it waits, which is when it opens and when its thumb takes it far away. It ends its wait when every place in view is ready, when it moves, or after the skin's `wait`. Then it lets in what is ready, each place at its `turn`.

Under the thumb a page passes while no line in view stays at the place it goes to next. A line is then in view for a few frames, and a picture would come when it goes. So a place that has no picture asks only when a line stays or the finger rests, and then at once.

| Contract line    | A picture                                                                                                                                                                                                                             | The page around it                                                                                                                                                                                                                 |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Job              | Show a picture of the app in a place that does not wait for it                                                                                                                                                                        | Let in together what is in view                                                                                                                                                                                                    |
| Given            | A `Picture`, the app's `Pictures`, and the skin's fill and movement                                                                                                                                                                   | Its scroll place, whether it passes, and the skin's `wait`, `turn` and `filter`                                                                                                                                                    |
| Can be           | As large as `spacing.picture`, or as wide as its tile. Covered, fading in, or whole                                                                                                                                                   | Waiting or not. Until its first wait ends it opens, and only then words wait too                                                                                                                                                   |
| Reports          | Nothing. Once its place has a size, it asks the app                                                                                                                                                                                   | Nothing                                                                                                                                                                                                                            |
| Always true      | It has its size from the start, and no frame waits. A missing one keeps its cover. A place that goes takes its question along. None asks while the page passes. One that grows shows what it has until more comes. Memory has a bound | Words that were shown are never covered again. A missing picture holds nothing back, and a slow one no longer than `wait`. A page that you come back to has opened. With the phone's animations off there is no filter and no turn |
| Relies on        | The app: it reads on another thread, does not throw, and gives a picture that changes a new name. Compose: `LaunchedEffect` ends with its place                                                                                       | Compose: a grid says what is in view, and `MotionDurationScale` is 0 where animations are off. A state read while drawing draws only the layer around it again                                                                     |
| How it is proven | [`PicturesTest`](../ui_renderer/src/androidTest/kotlin/io/github/anastaci1a/localica/ui/renderer/PicturesTest.kt)                                                                                                                     | `PicturesTest`: a page that opens, one that moves, one that is shown again, the end of the filter, and the landing of the thumb                                                                                                    |
| How it is judged | By eye: the fade. The frame time of a list with pictures is measured on a phone, in the release build                                                                                                                                 | By eye: the bars, the filter and the order. Their frame time is measured in the same way                                                                                                                                           |

## What happens when

| When                                                     | What is seen                                                                        |
| -------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| A page opens with some pictures kept                     | Those and their words are there. The others come in turn                            |
| A page has no picture                                    | It is there at once                                                                 |
| The page moves while it waits, or before a turn has come | All words are there at once, and so is each picture that is read                    |
| A picture comes after the wait                           | It fades in by itself                                                               |
| The columns or the skin change                           | The page goes on waiting in the new look. If its scroll place changes, it has moved |
| Back or another tab before the wait ends                 | The page opens anew when it is shown again                                          |
| The thumb lands                                          | Only pictures wait. Words are there while the page passes and after                 |

## What it costs

The filter is drawn once per frame, in a layer around the grid, so no element is composed, laid out or recorded again for it. The layer ends where the grid does. Each cover in view gets its outline in one color. The clock runs only while the page rests and something is covered.

A filter has no gradient, for the phone would build programs for it in the middle of an opening. A clear one is drawn too, for a display without frames slows down, and is late when it speeds up again.

A picture without a file leaves the filter at once. The place keeps its quiet cover.

These limits are known and left:

- A page that waits shows the fill of its covers alone while a finger moves it.
- Words that were cut by the round ends of their bar show there as soon as they fade in.
