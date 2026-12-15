package com.kidplan.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
  primary = PrimaryBlue,
  onPrimary = OnPrimaryWhite,
  primaryContainer = PrimaryContainerSky,
  onPrimaryContainer = OnPrimaryContainerNavy,
  secondary = SecondaryTeal,
  onSecondary = OnSecondaryWhite,
  secondaryContainer = SecondaryContainerMint,
  onSecondaryContainer = OnSecondaryContainerTeal,
  tertiary = TertiaryOrange,
  onTertiary = OnTertiaryWhite,
  tertiaryContainer = TertiaryContainerPeach,
  onTertiaryContainer = OnTertiaryContainerBrown,
  background = BackgroundCream,
  onBackground = TextPrimary,
  surface = SurfaceWhite,
  onSurface = TextPrimary,
  surfaceVariant = SurfaceVariantSoft,
  onSurfaceVariant = TextSecondary,
  outline = OutlineSoft,
)

private val DarkColors = darkColorScheme(
  primary = PrimaryBlueDark,
  primaryContainer = PrimaryContainerDark,
  secondary = SecondaryTealDark,
  tertiary = TertiaryOrangeDark,
  background = BackgroundDark,
  surface = SurfaceDark,
)

@Composable
fun KidPlanTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) DarkColors else LightColors,
    typography = Typography,
    content = content,
  )
}
