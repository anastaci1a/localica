package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.skin.android.mark
import io.github.anastaci1a.localica.ui.spec.Icon

// Drawn for this app, each around its center. A shape is filled, so a line is given by its outline.
private const val VIEW =
    "M-11.25,0l0.45,-0.6a13.5,13.5 0,0 1,21.6 0l0.45,0.6 -0.45,0.6a13.5,13.5 0,0 1,-21.6 0z" +
        "M-8.718,0a11.5,11.5 0,0 0,17.436 0a11.5,11.5 0,0 0,-17.436 0z" +
        "M0,-3a3,3 0,1 1,0 6a3,3 0,1 1,0 -6z"
private const val REPEAT = "M0,-10v3a8,8 0,1 1,-8 8h2a6,6 0,1 0,6 -6v3l-5,-4z"

/** The icons for what no skin knows. */
val ours = mapOf(Icon("view") to mark(VIEW), Icon("repeat") to mark(REPEAT))
