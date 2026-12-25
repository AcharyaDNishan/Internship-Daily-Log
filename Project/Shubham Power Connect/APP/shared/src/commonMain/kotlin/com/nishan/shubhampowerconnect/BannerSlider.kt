package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

/** How long each promotional slide stays on screen before the slider advances. */
private const val BANNER_ROTATION_MILLIS = 4_000L

/**
 * Auto-rotating slides for the active promotional banners. Renders nothing when
 * there is no active banner, so the home screen keeps its old layout.
 */
@Composable
fun PromotionalBannerSlider(
    banners: List<Banner>,
    modifier: Modifier = Modifier,
    onBannerClick: (Banner) -> Unit = {},
) {
    if (banners.isEmpty()) return

    val pagerState = rememberPagerState { banners.size }
    val wide = isWideWindow()

    LaunchedEffect(banners.size) {
        if (banners.size < 2) return@LaunchedEffect
        while (true) {
            delay(BANNER_ROTATION_MILLIS)
            // Do not fight the customer while they are swiping or dragging.
            if (!pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % banners.size)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (wide) 260.dp else 165.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFE0E0E0)),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                BannerSlide(banners[page], onClick = { onBannerClick(banners[page]) })
            }
        }

        if (banners.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                banners.forEachIndexed { index, banner ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (index == pagerState.currentPage) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == pagerState.currentPage) Color(0xFFD71935)
                                else Color(0xFF6B7280)
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun BannerSlide(banner: Banner, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick)
    ) {
        if (banner.imageUrl.isNotBlank()) {
            val signedUrl = rememberSignedStorageUrl(banner.imageUrl)
            AsyncImage(
                model = signedUrl,
                contentDescription = banner.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (banner.headline.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC000000)),
                            startY = 120f,
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (banner.title.isNotBlank()) {
                    Text(
                        text = banner.title,
                        color = Color.White,
                        fontSize = 18.sp, lineHeight = 27.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (banner.subtitle.isNotBlank()) {
                    Text(
                        text = banner.subtitle,
                        color = Color(0xFFFDE68A),
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
