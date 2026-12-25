package com.nishan.shubhampowerconnect

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import org.jetbrains.compose.resources.Font
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.roboto_bold
import shubhampowerconnect.shared.generated.resources.roboto_medium
import shubhampowerconnect.shared.generated.resources.roboto_regular

/** Flat palette for the app. Red is the only accent. */
object AppColors {
    val Accent = Color(0xFFD71935)
    val OnAccent = Color(0xFFFFFFFF)
    val Background = Color(0xFFFFFFFF)
    val Surface = Color(0xFFF5F5F5)
    val Text = Color(0xFF212121)
    val Muted = Color(0xFF6B7280)
    val Border = Color(0xFFE0E0E0)
    val Skeleton = Color(0xFFE0E0E0)
    val Success = Color(0xFF2E7D32)
    val Warning = Color(0xFFB45309)
    val Error = Color(0xFFB91C1C)
}

/** Vertical and horizontal spacing scale. Use these values for padding and gaps. */
object AppSpacing {
    val XS: Dp = 4.dp
    val S: Dp = 8.dp
    val M: Dp = 12.dp
    val L: Dp = 16.dp
    val XL: Dp = 24.dp
    val XXL: Dp = 32.dp
    val XXXL: Dp = 48.dp

    val ScreenHorizontal: Dp = 16.dp
}

/** Single app font. Roboto is bundled so every target uses the same family. */
@Composable
fun appFontFamily(): FontFamily = FontFamily(
    Font(Res.font.roboto_regular, FontWeight.Normal),
    Font(Res.font.roboto_medium, FontWeight.Medium),
    Font(Res.font.roboto_medium, FontWeight.SemiBold),
    Font(Res.font.roboto_bold, FontWeight.Bold),
)

/** Body and label line height is 1.5 times the font size. */
fun lineHeightFor(fontSize: TextUnit): TextUnit = (fontSize.value * 1.5f).sp

private fun style(
    family: FontFamily,
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeightFor(size),
)

@Composable
fun appTypography(): Typography {
    val family = appFontFamily()
    return Typography(
        displayLarge = style(family, 57.sp),
        displayMedium = style(family, 45.sp),
        displaySmall = style(family, 36.sp),
        headlineLarge = style(family, 32.sp),
        headlineMedium = style(family, 28.sp),
        headlineSmall = style(family, 24.sp),
        titleLarge = style(family, 22.sp),
        titleMedium = style(family, 16.sp, FontWeight.SemiBold),
        titleSmall = style(family, 14.sp, FontWeight.SemiBold),
        bodyLarge = style(family, 16.sp),
        bodyMedium = style(family, 14.sp),
        bodySmall = style(family, 12.sp),
        labelLarge = style(family, 14.sp, FontWeight.SemiBold),
        labelMedium = style(family, 12.sp, FontWeight.SemiBold),
        labelSmall = style(family, 11.sp, FontWeight.Medium),
    )
}

private val AppColorScheme = lightColorScheme(
    primary = AppColors.Accent,
    onPrimary = AppColors.OnAccent,
    primaryContainer = AppColors.Surface,
    onPrimaryContainer = AppColors.Text,
    secondary = AppColors.Accent,
    onSecondary = AppColors.OnAccent,
    secondaryContainer = AppColors.Surface,
    onSecondaryContainer = AppColors.Text,
    background = AppColors.Background,
    onBackground = AppColors.Text,
    surface = AppColors.Background,
    onSurface = AppColors.Text,
    surfaceVariant = AppColors.Surface,
    onSurfaceVariant = AppColors.Muted,
    outline = AppColors.Border,
    error = AppColors.Error,
    onError = AppColors.OnAccent,
)

/** Wraps the app with the single font, red accent and flat surfaces. */
@Composable
fun ShubhamPowerConnectTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = appTypography(),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
        ),
        content = content,
    )
}

/** Inline message shown under a form field. */
@Composable
fun AppFieldError(message: String?, modifier: Modifier = Modifier) {
    if (message.isNullOrBlank()) return
    Text(
        text = message,
        color = AppColors.Error,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        modifier = modifier.padding(start = AppSpacing.XS, top = AppSpacing.XS),
    )
}

/** Flat placeholder block with a light pulse. Reserves space to stop layout jumps. */
@Composable
fun SkeletonBox(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(8.dp)) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(AppColors.Skeleton.copy(alpha = alpha))
    )
}

@Composable
fun ProductCardSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
    ) {
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        )
        Column(
            modifier = Modifier.padding(AppSpacing.S),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.S),
        ) {
            SkeletonBox(Modifier.fillMaxWidth().height(14.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.7f).height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(Modifier.width(64.dp).height(24.dp))
                SkeletonBox(Modifier.width(56.dp).height(30.dp))
            }
        }
    }
}

@Composable
fun ListRowSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(AppColors.Surface)
            .padding(AppSpacing.L),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.S),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonBox(Modifier.width(120.dp).height(16.dp))
            SkeletonBox(Modifier.width(72.dp).height(14.dp))
        }
        SkeletonBox(Modifier.fillMaxWidth(0.8f).height(12.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.45f).height(12.dp))
    }
}

@Composable
fun ListSkeleton(
    rows: Int = 5,
    modifier: Modifier = Modifier,
    contentPadding: Dp = AppSpacing.L,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.M),
    ) {
        repeat(rows) { ListRowSkeleton() }
    }
}

@Composable
fun ProductDetailSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.L),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.L),
    ) {
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            shape = RoundedCornerShape(12.dp),
        )
        SkeletonBox(Modifier.fillMaxWidth(0.75f).height(24.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.5f).height(16.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(16.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(16.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.4f).height(24.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(48.dp))
    }
}

/** Small "i" button that opens a rich text tip. */
@Composable
fun InfoTooltip(
    tip: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, CircleShape)
                .clickable { expanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "i",
                color = AppColors.Accent,
                fontSize = 11.sp,
                lineHeight = 16.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            Text(
                text = tip,
                color = AppColors.Text,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .padding(AppSpacing.M),
            )
        }
    }
}

/** Wraps any content with a tap-to-open rich tooltip. */
@Composable
fun AppTooltip(
    tip: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(
        modifier = modifier.clickable { expanded = true },
    ) {
        content()
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            Text(
                text = tip,
                color = AppColors.Text,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .padding(AppSpacing.M),
            )
        }
    }
}

/** Shared confirmation dialog for destructive deletes. */
@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    isWorking: Boolean = false,
    errorMessage: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = { Text(title) },
        text = {
            Column {
                Text(message)
                AppFieldError(errorMessage, Modifier.padding(top = AppSpacing.S))
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isWorking,
                onClick = onConfirm,
            ) {
                Text(
                    text = if (isWorking) "Deleting…" else confirmLabel,
                    color = AppColors.Error,
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isWorking,
                onClick = onDismiss,
            ) {
                Text("Cancel", color = AppColors.Text)
            }
        },
    )
}

/** Full-screen flat image preview with a close action. */
@Composable
fun ImagePreviewDialog(
    imageUrl: String,
    contentDescription: String?,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColors.Text)
                .clickable(onClick = onDismiss),
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSpacing.L),
            )
            Text(
                text = "Close",
                color = AppColors.OnAccent,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(AppSpacing.L)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppColors.Accent)
                    .padding(horizontal = AppSpacing.M, vertical = AppSpacing.S),
            )
        }
    }
}
