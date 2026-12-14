package com.librosleidos.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.librosleidos.ui.components.materialIcon

/** Material "book" (the app has no icons dependency, like SearchIcons). */
internal val BookIcon: ImageVector = materialIcon(
    name = "Book",
    pathData = "M18,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4" +
        "c0,-1.1 -0.9,-2 -2,-2zM6,4h5v8l-2.5,-1.5L6,12V4z"
)

/** Material "movie" clapperboard. */
internal val MovieIcon: ImageVector = materialIcon(
    name = "Movie",
    pathData = "M18,4l2,4h-3l-2,-4h-2l2,4h-3l-2,-4H8l2,4H7L5,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18" +
        "c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V4h-4z"
)

/** Material "people". */
internal val PeopleIcon: ImageVector = materialIcon(
    name = "People",
    pathData = "M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3z" +
        "M8,11c1.66,0 2.99,-1.34 2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3z" +
        "M8,13c-2.33,0 -7,1.17 -7,3.5V19h14v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z" +
        "M16,13c-0.29,0 -0.62,0.02 -0.97,0.05 1.16,0.84 1.97,1.97 1.97,3.45V19h6v-2.5" +
        "c0,-2.33 -4.67,-3.5 -7,-3.5z"
)
