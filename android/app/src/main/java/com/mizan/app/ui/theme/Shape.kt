package com.mizan.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object MizanShapeTokens {
    val HeroCard = RoundedCornerShape(24.dp)
    val Card = RoundedCornerShape(18.dp)
    val MicroCard = RoundedCornerShape(16.dp)
    val BottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Input = RoundedCornerShape(14.dp)
    val Button = RoundedCornerShape(14.dp)
    val Fab = RoundedCornerShape(16.dp)
    val Thumbnail = RoundedCornerShape(12.dp)
    val Chip = CircleShape
    val ProgressBar = CircleShape
}

object MizanSpacing {
    val XXS = 4.dp
    val XS = 8.dp
    val SM = 12.dp
    val MD = 16.dp
    val LG = 20.dp
    val XL = 24.dp
    val XXL = 32.dp
}

val MizanShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
