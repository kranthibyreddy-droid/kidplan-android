package com.kidplan.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

  @Test
  fun compactPhoneUsesBottomBarAndSingleColumn() {
    val spec = computeAdaptiveLayoutSpec(widthDp = 412, heightDp = 915)
    assertEquals(WindowSizeTier.COMPACT, spec.widthTier)
    assertTrue(spec.isCompactWidth)
    assertFalse(spec.useNavigationRail)
    assertFalse(spec.usePermanentDrawer)
    assertFalse(spec.useTwoPaneToday)
    assertFalse(spec.useTwoPaneGmail)
    assertFalse(spec.useTwoPaneSettings)
    assertEquals(1, spec.taskGridColumns)
    assertEquals(1, spec.classGridColumns)
  }

  @Test
  fun mediumScreenUsesNavigationRailAndTwoPaneToday() {
    val spec = computeAdaptiveLayoutSpec(widthDp = 700, heightDp = 820)
    assertEquals(WindowSizeTier.MEDIUM, spec.widthTier)
    assertTrue(spec.useNavigationRail)
    assertFalse(spec.usePermanentDrawer)
    assertTrue(spec.useTwoPaneToday)
    assertFalse(spec.useTwoPaneGmail)
    assertFalse(spec.useTwoPaneSettings)
    assertEquals(2, spec.taskGridColumns)
    assertEquals(2, spec.classGridColumns)
  }

  @Test
  fun expandedTabletUsesPermanentDrawerAndTwoPaneScreens() {
    val spec = computeAdaptiveLayoutSpec(widthDp = 1024, heightDp = 768)
    assertEquals(WindowSizeTier.EXPANDED, spec.widthTier)
    assertFalse(spec.useNavigationRail)
    assertTrue(spec.usePermanentDrawer)
    assertTrue(spec.useTwoPaneToday)
    assertTrue(spec.useTwoPaneGmail)
    assertTrue(spec.useTwoPaneSettings)
    assertEquals(2, spec.taskGridColumns)
    assertEquals(2, spec.classGridColumns)
  }

  @Test
  fun largeLandscapeTabletUsesThreeTaskColumns() {
    val spec = computeAdaptiveLayoutSpec(widthDp = 1280, heightDp = 800)
    assertEquals(WindowSizeTier.EXPANDED, spec.widthTier)
    assertEquals(3, spec.taskGridColumns)
  }
}
