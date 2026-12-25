package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val TermsAccent = Color(0xFFD71935)
private val TermsDark = Color(0xFF212121)
private val TermsBody = Color(0xFF6B7280)
private val TermsMuted = Color(0xFF6B7280)
private val TermsBackground = Color(0xFFF5F5F5)

/** One readable block of the legal document. */
private sealed interface TermsBlock {
    data class Section(val text: String) : TermsBlock
    data class Heading(val text: String) : TermsBlock
    data class Paragraph(val text: String) : TermsBlock
}

private val TopLevelHeading = Regex("""^\d{1,2}\.\s+[A-Z][A-Z ,&/()':.-]+$""")
private val SubHeading = Regex("""^[A-Z]\.\s+[A-Z]""")

/**
 * Splits the single legal text into sections, sub-headings and paragraphs.
 * The wording itself is never changed; only whitespace and the old
 * "Back to Top" label are dropped.
 */
private fun buildTermsBlocks(text: String): List<TermsBlock> {
    val blocks = mutableListOf<TermsBlock>()
    var inBuyerPolicy = false

    text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .forEach { line ->
            val cleaned = line.replace("Back to Top", "").trim()
            if (cleaned.isEmpty()) return@forEach

            when {
                cleaned == "Buyer Policy" -> {
                    blocks += TermsBlock.Section(cleaned)
                    inBuyerPolicy = true
                }

                TopLevelHeading.matches(cleaned) && !inBuyerPolicy ->
                    blocks += TermsBlock.Section(cleaned)

                TopLevelHeading.matches(cleaned) ->
                    blocks += TermsBlock.Heading(cleaned)

                SubHeading.containsMatchIn(cleaned) ->
                    blocks += TermsBlock.Heading(cleaned)

                else -> blocks += TermsBlock.Paragraph(cleaned)
            }
        }

    return blocks
}

@Composable
fun TermsandCondition(
    modifier: Modifier = Modifier,
    backtoprofile: () -> Unit = {}
) {
    val blocks = remember { buildTermsBlocks(TERMS_AND_CONDITIONS_TEXT) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showBackToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(TermsBackground)
    ) {
        TermsHeader(onBack = backtoprofile)

        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = responsiveSidePadding(AppLayout.MaxListWidth, 16.dp),
                    end = responsiveSidePadding(AppLayout.MaxListWidth, 16.dp),
                    top = 16.dp,
                    bottom = 96.dp
                )
            ) {
                itemsIndexed(blocks) { index, block ->
                    if (index == 0 && block is TermsBlock.Paragraph) {
                        IntroNote(block.text)
                    } else {
                        when (block) {
                            is TermsBlock.Section -> SectionTitle(block.text)
                            is TermsBlock.Heading -> SubSectionTitle(block.text)
                            is TermsBlock.Paragraph -> Paragraph(block.text)
                        }
                    }
                }

                item { TermsFooter() }
            }

            if (showBackToTop) {
                FloatingActionButton(
                    onClick = {
                        scope.launch { listState.animateScrollToItem(0) }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(24.dp),
                    shape = CircleShape,
                    containerColor = TermsAccent,
                    contentColor = Color.White
                ) {
                    Text(
                        "↑",
                        fontSize = 22.sp, lineHeight = 33.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TermsHeader(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5F5F5))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "←",
                    color = TermsAccent,
                    fontSize = 22.sp, lineHeight = 33.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    "Terms & Conditions",
                    color = TermsDark,
                    fontSize = 20.sp, lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Shubham Power Connect",
                    color = TermsMuted,
                    fontSize = 12.sp, lineHeight = 18.sp
                )
            }

            Text(
                "Legal",
                color = TermsAccent,
                fontSize = 11.sp, lineHeight = 16.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(TermsAccent.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        HorizontalDivider(color = Color(0xFFE0E0E0))
    }
}

@Composable
private fun IntroNote(text: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TermsAccent.copy(alpha = 0.06f))
            .padding(16.dp)
    ) {
        Text(
            "Before you continue",
            color = TermsAccent,
            fontSize = 13.sp, lineHeight = 19.5.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text,
            color = TermsDark,
            fontSize = 14.sp, lineHeight = 21.sp,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(TermsAccent)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            color = TermsDark,
            fontSize = 19.sp, lineHeight = 28.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SubSectionTitle(text: String) {
    Text(
        text,
        color = TermsAccent,
        fontSize = 15.sp, lineHeight = 22.5.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text,
        color = TermsBody,
        fontSize = 14.sp, lineHeight = 21.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    )
}

@Composable
private fun TermsFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        HorizontalDivider(color = Color(0xFFE0E0E0))
        Spacer(Modifier.height(24.dp))
        Text(
            "End of Terms and Conditions",
            color = TermsMuted,
            fontSize = 13.sp, lineHeight = 19.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Shubham Power Multi Traders Pvt. Ltd.",
            color = TermsMuted,
            fontSize = 12.sp, lineHeight = 18.sp
        )
    }
}
