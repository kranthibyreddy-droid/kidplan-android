package com.kidplan.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 canonical width breakpoints:
 *  - COMPACT:  < 600dp  (Phones in portrait)
 *  - MEDIUM:   600–839dp (Foldables unfolded, small tablets, phones in landscape, split-screen)
 *  - EXPANDED: >= 840dp (Large tablets, tablets in landscape, desktop/ChromeOS windows)
 */
enum class WindowSizeTier {
  COMPACT,
  MEDIUM,
  EXPANDED,
}

@Immutable
data class AdaptiveLayoutSpec(
  val widthTier: WindowSizeTier,
  val isCompactHeight: Boolean,
  val useNavigationRail: Boolean,
  val usePermanentDrawer: Boolean,
  val useTwoPaneToday: Boolean,
  val useTwoPaneGmail: Boolean,
  val useTwoPaneSettings: Boolean,
  val taskGridColumns: Int,
  val classGridColumns: Int,
  val horizontalPadding: Dp,
  val contentMaxWidth: Dp,
) {
  val isCompactWidth: Boolean get() = widthTier == WindowSizeTier.COMPACT
  val isLargeScreen: Boolean get() = widthTier != WindowSizeTier.COMPACT
}

fun computeAdaptiveLayoutSpec(widthDp: Int, heightDp: Int): AdaptiveLayoutSpec {
  val tier = when {
    widthDp >= 840 -> WindowSizeTier.EXPANDED
    widthDp >= 600 -> WindowSizeTier.MEDIUM
    else -> WindowSizeTier.COMPACT
  }
  val isCompactHeight = heightDp < 480

  return AdaptiveLayoutSpec(
    widthTier = tier,
    isCompactHeight = isCompactHeight,
    useNavigationRail = tier == WindowSizeTier.MEDIUM,
    usePermanentDrawer = tier == WindowSizeTier.EXPANDED,
    useTwoPaneToday = tier != WindowSizeTier.COMPACT,
    useTwoPaneGmail = tier == WindowSizeTier.EXPANDED,
    useTwoPaneSettings = tier == WindowSizeTier.EXPANDED,
    taskGridColumns = when (tier) {
      WindowSizeTier.COMPACT -> 1
      WindowSizeTier.MEDIUM -> 2
      WindowSizeTier.EXPANDED -> if (widthDp >= 1120) 3 else 2
    },
    classGridColumns = when (tier) {
      WindowSizeTier.COMPACT -> 1
      WindowSizeTier.MEDIUM -> 2
      WindowSizeTier.EXPANDED -> 2
    },
    horizontalPadding = when (tier) {
      WindowSizeTier.COMPACT -> 16.dp
      WindowSizeTier.MEDIUM -> 20.dp
      WindowSizeTier.EXPANDED -> 24.dp
    },
    contentMaxWidth = when (tier) {
      WindowSizeTier.COMPACT -> Dp.Unspecified
      WindowSizeTier.MEDIUM -> 760.dp
      WindowSizeTier.EXPANDED -> 1240.dp
    },
  )
}

@Composable
fun rememberAdaptiveLayoutSpec(maxWidth: Dp, maxHeight: Dp): AdaptiveLayoutSpec {
  val widthInt = maxWidth.value.toInt()
  val heightInt = maxHeight.value.toInt()
  return remember(widthInt, heightInt) {
    computeAdaptiveLayoutSpec(widthInt, heightInt)
  }
}
