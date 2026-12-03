package com.nishan.shubhampowerconnect

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.InspectableModifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.round

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "",
    cartv: () -> Unit = {},
    profilev: () -> Unit = {}
) {
    Scaffold(
        modifier = modifier,
        bottomBar = {
        Row(
            Modifier.background(Color.White),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                Modifier.background(Color(0xFFC62A4E), RoundedCornerShape(35.dp)
                )
            ) {
                Text(
                    "Home",
                    Modifier.padding(start = 48.dp, end = 48.dp, bottom = 10.dp,top=10.dp)
                )
            }
            Box(
                Modifier.clickable(onClick = cartv)
            ) {
                Text(
                    "Cart",
                    Modifier.padding(start = 48.dp, end = 48.dp, bottom = 10.dp,top=10.dp)
                )
            }
            Box(
                Modifier.clickable(onClick = profilev)
            ) {
                Text(
                    "Profile",
                    Modifier.padding(start = 48.dp, end = 45.dp, bottom = 10.dp,top=10.dp)
                )
            }
        }
    }
    ){

    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview(modifier: Modifier = Modifier) {
    HomeScreen(modifier = modifier)
}
