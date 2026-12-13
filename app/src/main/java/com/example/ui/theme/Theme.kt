package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class CalorieFlowStatusColors(
    val green: Color,
    val greenContainer: Color,
    val onGreenContainer: Color,
    val red: Color,
    val redContainer: Color,
    val onRedContainer: Color,
    val water: Color,
    val waterContainer: Color,
    val onWaterContainer: Color,
    val protein: Color,
    val fat: Color,
    val fiber: Color,
    val carbs: Color,
    val popYellow: Color,
    val heroGradStart: Color,
    val heroGradEnd: Color,
)

private val LightStatusColors = CalorieFlowStatusColors(
    green = StatusGreenLight,
    greenContainer = StatusGreenContainerLight,
    onGreenContainer = StatusOnGreenContainerLight,
    red = StatusRedLight,
    redContainer = StatusRedContainerLight,
    onRedContainer = StatusOnRedContainerLight,
    water = StatusWaterLight,
    waterContainer = StatusWaterContainerLight,
    onWaterContainer = StatusOnWaterContainerLight,
    protein = NutrientProteinLight,
    fat = NutrientFatLight,
    fiber = NutrientFiberLight,
    carbs = NutrientCarbsLight,
    popYellow = PopYellowLight,
    heroGradStart = HeroGradStartLight,
    heroGradEnd = HeroGradEndLight,
)

private val DarkStatusColors = CalorieFlowStatusColors(
    green = StatusGreenDark,
    greenContainer = StatusGreenContainerDark,
    onGreenContainer = StatusOnGreenContainerDark,
    red = StatusRedDark,
    redContainer = StatusRedContainerDark,
    onRedContainer = StatusOnRedContainerDark,
    water = StatusWaterDark,
    waterContainer = StatusWaterContainerDark,
    onWaterContainer = StatusOnWaterContainerDark,
    protein = NutrientProteinDark,
    fat = NutrientFatDark,
    fiber = NutrientFiberDark,
    carbs = NutrientCarbsDark,
    popYellow = PopYellowDark,
    heroGradStart = HeroGradStartDark,
    heroGradEnd = HeroGradEndDark,
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = ElectricVioletPrimary,
    onPrimary = OnElectricViolet,
    primaryContainer = LilacPopContainer,
    onPrimaryContainer = OnLilacPopContainer,
    secondary = BerryCoralSecondary,
    onSecondary = OnBerryCoral,
    secondaryContainer = BubblegumContainer,
    onSecondaryContainer = OnBubblegumContainer,
    tertiary = TangerineTertiary,
    onTertiary = OnTangerine,
    tertiaryContainer = MangoPopContainer,
    onTertiaryContainer = OnMangoPopContainer,
    background = PearlLilacBackground,
    onBackground = DeepPlumInk,
    surface = PearlLilacBackground,
    onSurface = DeepPlumInk,
    surfaceVariant = SoftLavenderVariant,
    onSurfaceVariant = MutedVioletInk,
    surfaceContainerLowest = SurfacePopWhite,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = NeonVioletDark,
    onPrimary = OnNeonVioletDark,
    primaryContainer = DeepVioletContainerDark,
    onPrimaryContainer = OnDeepVioletContainerDark,
    secondary = HotCoralDark,
    onSecondary = OnHotCoralDark,
    secondaryContainer = BerryContainerDark,
    onSecondaryContainer = OnBerryContainerDark,
    tertiary = SolarTangerineDark,
    onTertiary = OnSolarTangerineDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = MidnightInkDark,
    onBackground = CloudInkDark,
    surface = MidnightInkDark,
    onSurface = CloudInkDark,
    surfaceVariant = IndigoVariantDark,
    onSurfaceVariant = LavenderMutedDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

val CalorieFlowShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun CalorieFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CalorieFlowTypography,
            shapes = CalorieFlowShapes,
            content = content,
        )
    }
}
