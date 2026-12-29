# The parts of the renderer

The [renderer](ui_renderer.md) is one module of twelve parts. A part uses exactly the parts in its row, and all of them stand above it, so there is no circle. [`PartsTest`](../ui_renderer/src/test/kotlin/io/github/anastaci1a/localica/ui/renderer/PartsTest.kt) holds the compiled code to this table. Another use needs the same approval as a dependency in `.hull/map.toml`.

The test does not see what the compiler copies or drops, such as a constant, an inline function or a type alias.

| Part       | Files                       | Its one job                                                                                                       | Uses                                                                     |
| ---------- | --------------------------- | ----------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------ |
| Fingers    | `Sideways.kt`, `Slide.kt`   | Reads what one finger does and tells its caller what it meant                                                     | nothing                                                                  |
| Pictures   | `Arrival.kt`, `Pictures.kt` | Keeps the pictures of the app up to a bound, shows one in a place that never waits for it, and lets a page appear | nothing                                                                  |
| Stage      | `Stage.kt`                  | Is what every part that draws is given, with the ways to draw from it                                             | Fingers, Pictures                                                        |
| Controls   | `Control.kt`                | Shows a switch or a slider and moves its thumb                                                                    | Fingers, Stage                                                           |
| Elements   | `Elements.kt`, `Strip.kt`   | Shows one element, or those of a toolbar or a tab bar side by side                                                | Controls, Pictures, Stage                                                |
| Page       | `Page.kt`                   | Lays the groups of a screen out as rows or tiles that scroll                                                      | Elements, Pictures, Stage                                                |
| Scroll bar | `ScrollBar.kt`, `Trail.kt`  | Shows where a page is and lets a finger move it                                                                   | Stage                                                                    |
| Bars       | `Header.kt`                 | Shows the header and what floats at an edge of the window                                                         | Elements, Stage                                                          |
| Opening    | `Opening.kt`                | Brings one screen in and out again, and is given what lies inside                                                 | Stage                                                                    |
| Things     | `Thing.kt`                  | Lays out what lies in a sheet, a dialog and a notice                                                              | Elements, Opening, Page, Stage                                           |
| Menus      | `MenuOpen.kt`               | Says what the open menu shows and hears, opens it and lays out its rows                                           | Elements, Opening, Stage                                                 |
| Renderer   | `Renderer.kt`               | Lays the parts over each other, keeps what they share, answers Back, times a notice                               | Bars, Fingers, Menus, Opening, Page, Pictures, Scroll bar, Stage, Things |

A part tells one that stands below it through a function it is given, as a tap tells `Renderer` that a menu is wanted.

Renderer makes what parts share, and one part writes each piece: Controls a value under a finger, Elements the places and the icons, Renderer the open menu. The app makes the pictures, each page its own arrival, and Scroll bar says whether the page passes.

In the stage the values, the places and the icons are private, and one function writes each. The compiler does not check which part calls it, or what a part does with a map it made itself.
