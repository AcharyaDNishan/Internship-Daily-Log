package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** Sizes shared by every screen so layouts fit phones and wide web windows. */
object AppLayout {
    /** Windows at least this wide use the wide layout. */
    val WideBreakpoint: Dp = 700.dp
    val MaxContentWidth: Dp = 1200.dp
    val MaxListWidth: Dp = 900.dp
    val MaxProfileWidth: Dp = 720.dp
    val MaxFormWidth: Dp = 480.dp
    val BottomBarMaxWidth: Dp = 720.dp
}

/** Current window width in dp. Updates when the browser or device rotates or resizes. */
@Composable
fun rememberWindowWidth(): Dp {
    val density = LocalDensity.current
    val widthPx = LocalWindowInfo.current.containerSize.width
    return with(density) { widthPx.toDp() }
}

@Composable
fun isWideWindow(breakpoint: Dp = AppLayout.WideBreakpoint): Boolean =
    rememberWindowWidth() >= breakpoint

/**
 * Side padding that keeps content at most [maxWidth] wide and centers it on
 * wide windows. [base] is the normal phone padding and always applies.
 */
@Composable
fun responsiveSidePadding(maxWidth: Dp, base: Dp = 0.dp): Dp {
    val width = rememberWindowWidth()
    val extra = if (width > maxWidth) (width - maxWidth) / 2 else 0.dp
    return base + extra
}

/** Number of product grid columns for the current window width. */
@Composable
fun responsiveGridColumns(
    minCellWidth: Dp = 180.dp,
    minColumns: Int = 2,
    maxColumns: Int = 6,
): Int {
    val width = rememberWindowWidth()
    val content = min(width.value, AppLayout.MaxContentWidth.value).coerceAtLeast(0f)
    val columns = ((content - 24f) / minCellWidth.value).toInt()
    return columns.coerceIn(minColumns, maxColumns)
}
