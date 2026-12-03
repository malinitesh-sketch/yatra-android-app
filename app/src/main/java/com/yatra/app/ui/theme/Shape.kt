package com.yatra.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val YatraShapes = Shapes(
    extraSmall = RoundedCornerShape(YatraSpacing.cornerSmall),
    small = RoundedCornerShape(YatraSpacing.cornerSmall),
    medium = RoundedCornerShape(YatraSpacing.cornerMedium),
    large = RoundedCornerShape(YatraSpacing.cornerLarge),
    extraLarge = RoundedCornerShape(YatraSpacing.cornerExtraLarge),
)

object YatraSpacing {
    val xSmall = 4.dp
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val extraLarge = 24.dp
    val page = 20.dp
    val section = 28.dp

    val cornerSmall = 8.dp
    val cornerMedium = 12.dp
    val cornerLarge = 16.dp
    val cornerExtraLarge = 24.dp

    val buttonHeight = 52.dp
    val iconSmall = 18.dp
    val iconMedium = 24.dp
    val iconLarge = 32.dp
}
