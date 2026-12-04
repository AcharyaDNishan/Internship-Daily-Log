package com.nishan.shubhampowerconnect

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.admin
import shubhampowerconnect.shared.generated.resources.allDrawableResources
import shubhampowerconnect.shared.generated.resources.default_pp
import shubhampowerconnect.shared.generated.resources.edit
import shubhampowerconnect.shared.generated.resources.invoicelogo
import shubhampowerconnect.shared.generated.resources.message
import shubhampowerconnect.shared.generated.resources.terms
import shubhampowerconnect.shared.generated.resources.track

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "phonenumber",
    cartv: () -> Unit = {},
    homev: () -> Unit = {},
    logout: () -> Unit = {},
    proedit: () -> Unit = {},
    termsandcon: () -> Unit = {},
    invoicehis: () -> Unit = {},
    trackorder: () -> Unit = {},
    chat: () -> Unit = {}
) {
    val pp by remember { mutableStateOf(false) }
    val name by remember { mutableStateOf("") }
    val adminstatus by remember { mutableStateOf(true) }
    Scaffold(
        modifier = modifier,
        bottomBar = {
            HorizontalDivider(thickness = 5.dp, color = Color.Black)
            Row(
                Modifier.background(color = Color.White)
            ) {
                Box(
                    Modifier.clickable(onClick = homev)
                ) {
                    Text(
                        "Home",
                        Modifier.padding(start = 48.dp, end = 48.dp, bottom = 10.dp, top = 10.dp)
                    )
                }
                Box(
                    Modifier.clickable(onClick = cartv)
                ) {
                    Text(
                        "Cart",
                        Modifier.padding(start = 48.dp, end = 48.dp, bottom = 10.dp, top = 10.dp)
                    )
                }
                Box(
                    Modifier.background(Color(0xFFC62A4E), RoundedCornerShape(35.dp))
                ) {
                    Text(
                        "Profile",
                        Modifier.padding(start = 48.dp, end = 45.dp, bottom = 10.dp, top = 10.dp)
                    )
                }
            }
        }
    ) { innerpadding ->
        Column() {
            Spacer(Modifier.size(30.dp))
            Row() {
                Text(
                    text = "Profile",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 30.sp,
                    modifier = Modifier.padding(5.dp)
                )
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Logout",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = logout)
                    )
                }
            }
            Spacer(Modifier.size(20.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (pp) {
                    //Profile Picture fetch
                } else {
                    Image(
                        painter = painterResource(Res.drawable.default_pp),
                        contentDescription = null,
                        modifier = Modifier.size(150.dp)
                            .clip(RoundedCornerShape(150.dp))
                            .border(
                                width = 5.dp,
                                color = Color(0xFF93051B),
                                shape = RoundedCornerShape(150.dp)
                            )
                    )
                }
            }
            Spacer(Modifier.size(20.dp))
            Text(
                "Name",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 25.sp
            ) //name from db here
            Spacer(Modifier.size(5.dp))
            Text(
                text = phoneNumber,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 15.sp
            ) //phonenumber from db
            Spacer(Modifier.size(5.dp))
            Text(
                text = "Company Name",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 15.sp
            ) //company name from db
            Spacer(Modifier.size(5.dp))
            Text(
                text = "VAT No.", textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 15.sp
            ) //vat no from db
            Text(
                text = "Settings",
                fontWeight = FontWeight.SemiBold,
                fontSize = 25.sp
            )
            Spacer(Modifier.size(10.dp))
            LazyColumn(
                Modifier.background(
                    Color(0xFF000000)
                ),
                contentPadding = PaddingValues(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                item {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = proedit),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.edit),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text("Edit Profile", fontSize = 20.sp)
                        }
                    }
                }
                item {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = invoicehis),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.invoicelogo),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text("Invoice History", fontSize = 20.sp)
                        }
                    }
                }
                item {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick=trackorder),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.track),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text("Track Your Order", fontSize = 20.sp)
                        }
                    }
                }
                if (adminstatus) {
                    item {
                        Box(
                            Modifier
                                .background(
                                    Color(0xFFFFFFFF)
                                )
                                .padding(10.dp)
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable(onClick = chat),
                            Alignment.Center
                        )
                        {
                            Row() {
                                Image(
                                    painterResource(Res.drawable.message),
                                    null,
                                    modifier = Modifier.size(25.dp)
                                )
                                Spacer(Modifier.size(20.dp))
                                Text("Message from Customer", fontSize = 20.sp)
                            }
                        }
                    }
                }else{
                    item {
                        Box(
                            Modifier
                                .background(
                                    Color(0xFFFFFFFF)
                                )
                                .padding(10.dp)
                                .fillMaxWidth()
                                .height(50.dp),
                            Alignment.Center
                        )
                        {
                            Row() {
                                Image(
                                    painterResource(Res.drawable.message),
                                    null,
                                    modifier = Modifier.size(25.dp)
                                )
                                Spacer(Modifier.size(20.dp))
                                Text("Message Admin", fontSize = 20.sp)
                            }
                        }
                    }
                }
                item {
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = termsandcon),
                        Alignment.Center
                    )
                    {
                        Row() {
                            Image(
                                painterResource(Res.drawable.terms),
                                null,
                                modifier = Modifier.size(25.dp)
                            )
                            Spacer(Modifier.size(20.dp))
                            Text("Terms and Condition", fontSize = 20.sp)
                        }
                    }
                }
                if (adminstatus) {
                    item {
                        Box(
                            Modifier
                                .background(
                                    Color(0xFFFFFFFF)
                                )
                                .padding(10.dp)
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable(onClick = termsandcon),
                            Alignment.Center
                        )
                        {
                            Row() {
                                Image(
                                    painterResource(Res.drawable.admin),
                                    null,
                                    modifier = Modifier.size(25.dp)
                                )
                                Spacer(Modifier.size(20.dp))
                                Text("Admin Control", fontSize = 20.sp)
                            }
                        }

                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ProfileScreenPreview(modifier: Modifier = Modifier) {
    ProfileScreen(modifier = modifier)
}
