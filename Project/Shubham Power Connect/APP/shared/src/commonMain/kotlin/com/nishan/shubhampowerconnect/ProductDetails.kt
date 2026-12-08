package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ProductDetailScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    onAddToCartClick: () -> Unit = {},
    onReviewsClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFFFFFF))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Spacer(Modifier.size(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Back",
                color = Color(0xFFC01C28),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clickable { onBackClick() }
                    .padding(4.dp)
            )
        }

        // 2. Scrollable Product Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Product Image Placeholder (Replace Box with Coil AsyncImage when loading from Firebase/DB)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFE5E7EB)),
                contentAlignment = Alignment.Center
            ) {
                // AsyncImage(model = imageUrl, contentDescription = itemName, ...)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Item Name according to what is clicked
            Text(
                text = "Item Name",
                color = Color(0xFF111827),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 5.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Category:",
                        color = Color(0xFF111827),
                        fontSize = 16.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Brand:",
                        color = Color(0xFF111827),
                        fontSize = 16.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Grade:",
                        color = Color(0xFF111827),
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Price
            Text(
                text = "Price",
                color = Color(0xFF111827),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Description clickable
            Text(
                text = "Description",
                color = Color(0xFF111827),
                fontSize = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            )
            Spacer(modifier = Modifier.height(5.dp))
            // Clickable Reviews Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onReviewsClick() }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reviews",
                    color = Color(0xFF111827),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(Modifier.size(10.dp))
            Text("Same Brand Products:", fontWeight = FontWeight.Bold)
            LazyRow(){
                item{
                    Box(
                        Modifier.clickable(onClick = { })//opens the item this same pade
                    ) {
                        Column { //Image here
                            Spacer(Modifier.size(50.dp))
                            Text("Name here")
                            Text("Price here")
                        }

                    }
                }
            }
            Spacer(Modifier.size(10.dp))
            Text("Same Category Products:", fontWeight = FontWeight.Bold)
            LazyRow(){
                item{
                    Box(
                        Modifier.clickable(onClick = { })//opens the item this same pade
                    ) {
                        Column { //Image here
                            Spacer(Modifier.size(50.dp))
                            Text("Name here")
                            Text("Price here")
                        }

                    }
                }
            }
            Spacer(Modifier.size(10.dp))
            Text("Same Grade Products:", fontWeight = FontWeight.Bold)
            LazyRow(){
                item{
                    Box(
                        Modifier.clickable(onClick = { })//opens the item this same pade
                    ) {
                        Column { //Image here
                            Spacer(Modifier.size(50.dp))
                            Text("Name here")
                            Text("Price here")
                        }

                    }
                }
            }
        }

        // 3. Bottom Action Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Button(
                onClick = onAddToCartClick,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                modifier = Modifier
                    .width(180.dp)
                    .height(48.dp)
            ) {
                Text(
                    text = "Add to Cart",
                    color = Color(0xFFFFFFFF),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(showSystemUi = true)
@Composable
fun ProductDetailScreenPreview() {
    ProductDetailScreen()
}
