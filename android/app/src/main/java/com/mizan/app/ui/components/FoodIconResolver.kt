package com.mizan.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mizan.app.R
import com.mizan.app.ui.theme.LocalMizanColors

sealed interface ResolvedFoodIcon {
    val containerLight: Color
    val containerDark: Color

    data class DrawableAsset(
        @DrawableRes val resId: Int,
        override val containerLight: Color,
        override val containerDark: Color,
    ) : ResolvedFoodIcon

    data class MaterialFallback(
        val icon: ImageVector,
        val tintLight: Color,
        val tintDark: Color,
        override val containerLight: Color,
        override val containerDark: Color,
    ) : ResolvedFoodIcon
}

object FoodIconResolver {

    fun resolve(iconKey: String?): ResolvedFoodIcon = when (iconKey?.trim()?.lowercase()) {
        // 8 Warm Minimalist custom drawable assets
        "ic_food_cheese" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_cheese,
            containerLight = Color(0xFFFBF4E4),
            containerDark = Color(0xFF2F2B21),
        )
        "ic_food_olive" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_olive,
            containerLight = Color(0xFFEAF0E6),
            containerDark = Color(0xFF222B22),
        )
        "ic_food_egg" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_egg,
            containerLight = Color(0xFFFDF2E3),
            containerDark = Color(0xFF30281E),
        )
        "ic_food_bread" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_bread,
            containerLight = Color(0xFFF6EDE2),
            containerDark = Color(0xFF2E2720),
        )
        "ic_food_vegetable" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_vegetable,
            containerLight = Color(0xFFE5F0E7),
            containerDark = Color(0xFF1F2D23),
        )
        "ic_food_fruit" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_fruit,
            containerLight = Color(0xFFFAEAE6),
            containerDark = Color(0xFF312422),
        )
        "ic_food_dairy" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_dairy,
            containerLight = Color(0xFFEEF3F6),
            containerDark = Color(0xFF222A30),
        )
        "ic_food_drink" -> ResolvedFoodIcon.DrawableAsset(
            resId = R.drawable.ic_food_drink,
            containerLight = Color(0xFFEFECE7),
            containerDark = Color(0xFF292623),
        )

        // Category & backend fallback keys (supports both ic_food_* and ic_cat_* variants)
        "ic_food_meat", "ic_cat_meat" -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.LunchDining,
            tintLight = Color(0xFF9E5549),
            tintDark = Color(0xFFE0988C),
            containerLight = Color(0xFFF7E8E5),
            containerDark = Color(0xFF332320),
        )
        "ic_food_oil", "ic_cat_oil" -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.WaterDrop,
            tintLight = Color(0xFFA88435),
            tintDark = Color(0xFFDBC079),
            containerLight = Color(0xFFF6F0DF),
            containerDark = Color(0xFF302B1E),
        )
        "ic_cat_seafood" -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.SetMeal,
            tintLight = Color(0xFF497496),
            tintDark = Color(0xFF85B4D9),
            containerLight = Color(0xFFE6EFF6),
            containerDark = Color(0xFF202D38),
        )
        "ic_cat_legume" -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.Spa,
            tintLight = Color(0xFF8A6A4B),
            tintDark = Color(0xFFC9AB8D),
            containerLight = Color(0xFFF3ECE4),
            containerDark = Color(0xFF2E2720),
        )
        "ic_cat_soup" -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.SoupKitchen,
            tintLight = Color(0xFFB07838),
            tintDark = Color(0xFFE0AE6E),
            containerLight = Color(0xFFF8EFE2),
            containerDark = Color(0xFF32291E),
        )
        "ic_cat_sweet" -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.BakeryDining,
            tintLight = Color(0xFF9C5D6B),
            tintDark = Color(0xFFDC9AA8),
            containerLight = Color(0xFFF6E9EC),
            containerDark = Color(0xFF322327),
        )
        "ic_cat_composite" -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.Restaurant,
            tintLight = Color(0xFF4F6F52),
            tintDark = Color(0xFF8FB596),
            containerLight = Color(0xFFE3EFE8),
            containerDark = Color(0xFF213326),
        )
        else -> ResolvedFoodIcon.MaterialFallback(
            icon = Icons.Rounded.RestaurantMenu,
            tintLight = Color(0xFF5A635D),
            tintDark = Color(0xFFA8B0AA),
            containerLight = Color(0xFFF0ECE4),
            containerDark = Color(0xFF2A302C),
        )
    }
}

@Composable
fun FoodIconBadge(
    iconKey: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp,
) {
    val mizanColors = LocalMizanColors.current
    val resolved = FoodIconResolver.resolve(iconKey)
    val bgColor = if (mizanColors.isDark) resolved.containerDark else resolved.containerLight
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        when (resolved) {
            is ResolvedFoodIcon.DrawableAsset -> {
                Image(
                    painter = painterResource(id = resolved.resId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape),
                )
            }
            is ResolvedFoodIcon.MaterialFallback -> {
                Icon(
                    imageVector = resolved.icon,
                    contentDescription = null,
                    tint = if (mizanColors.isDark) resolved.tintDark else resolved.tintLight,
                    modifier = Modifier.size(size * 0.55f),
                )
            }
        }
    }
}
