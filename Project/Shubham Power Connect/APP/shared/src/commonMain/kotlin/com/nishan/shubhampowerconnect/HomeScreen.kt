package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    uid: String = "",
    phoneNumber: String = "",
    cartv: () -> Unit = {},
    profilev: () -> Unit = {},
    productdt: () -> Unit = {}
) {
    // Dropdown 1 States
    var expanded1 by remember { mutableStateOf(false) }
    var selected1 by remember { mutableStateOf("") }
    val options1 = listOf<String>() // Add Dropdown 1 items here
    var expanded2 by remember { mutableStateOf(false) }
    var selected2 by remember { mutableStateOf("") }
    val options2 = listOf<String>() // Add Dropdown 2 items here
    var expanded3 by remember { mutableStateOf(false) }
    var selected3 by remember { mutableStateOf("") }
    val options3 = listOf<String>() // Add Dropdown 3 items here
    val bannerpresent by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf("") }
    Scaffold(
        modifier = modifier,
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    Modifier.background(Color(0xFFC62A4E), RoundedCornerShape(35.dp))
                ) {
                    Text(
                        "Home",
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
                Box(
                    Modifier.clickable(onClick = cartv)
                ) {
                    Text(
                        "Cart",
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
                Box(
                    Modifier.clickable(onClick = profilev)
                ) {
                    Text(
                        "Profile",
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 10.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            item{
                Spacer(Modifier.size(10.dp))
                OutlinedTextField(
                    value = searching,
                    onValueChange = { searching = it },
                    placeholder = { Text("Search...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(
                )
                {
                    Spacer(Modifier.size(10.dp))
                    ExposedDropdownMenuBox(
                        expanded = expanded1,
                        onExpandedChange = { expanded1 = !expanded1 },
                        modifier = Modifier.width(125.dp)
                            .height(45.dp)
                    ) {
                        OutlinedTextField(
                            value = selected1,
                            onValueChange = {},
                            readOnly = true,
                            textStyle = TextStyle(textAlign = TextAlign.Center),
                            label = { Text("Brand", fontSize = 10.sp) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded1)
                            },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expanded1,
                            onDismissRequest = { expanded1 = false }
                        ) {
                            options1.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        selected1 = item
                                        expanded1 = false
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    ExposedDropdownMenuBox(
                        expanded = expanded2,
                        onExpandedChange = { expanded2 = !expanded2 },
                        modifier = Modifier.width(125.dp)
                            .height(45.dp)
                    ) {
                        OutlinedTextField(
                            value = selected2,
                            onValueChange = {},
                            textStyle = TextStyle(textAlign = TextAlign.Center),
                            readOnly = true,
                            label = { Text("Category", fontSize = 10.sp) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded2)
                            },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expanded2,
                            onDismissRequest = { expanded2 = false }
                        ) {
                            options2.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        selected2 = item
                                        expanded2 = false
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    ExposedDropdownMenuBox(
                        expanded = expanded3,
                        onExpandedChange = { expanded3 = !expanded3 },
                        modifier = Modifier.width(125.dp)
                            .height(45.dp)
                    ) {
                        OutlinedTextField(
                            value = selected3,
                            onValueChange = {},
                            textStyle = TextStyle(textAlign = TextAlign.Center),
                            readOnly = true,
                            label = { Text("Grade", fontSize = 10.sp) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded3)
                            },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )

                        ExposedDropdownMenu(
                            expanded = expanded3,
                            onDismissRequest = { expanded3 = false }
                        ) {
                            options3.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        selected3 = item
                                        expanded3 = false
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                )
                            }
                        }
                    }
                }
            }
            if(bannerpresent){
                item{
                //put banner image here from DB}
                }
            }
            item {
                Row(
                    Modifier.padding(10.dp)
                )
                {
                    Box(
                        Modifier.clickable(onClick = productdt)//opens the item
                    ) {
                        Column { //Image here
                            Spacer(Modifier.size(50.dp))
                            Text("Name here")
                            Text("Price here")
                        }

                    }
                    Spacer(Modifier.size(15.dp))
                    Box(
                        Modifier.clickable(onClick = {})//opens the item
                    ) {
                        Column { //Image here
                            Spacer(Modifier.size(50.dp))
                            Text("Name here")
                            Text("Price here")
                        }
                    }

                    Spacer(Modifier.size(15.dp))
                    Box(
                        Modifier.clickable(onClick = {})//opens the item
                    ) {
                        Column { //Image here
                            Spacer(Modifier.size(50.dp))
                            Text("Name here")
                            Text("Price here")
                        }

                    }

                    Spacer(Modifier.size(15.dp))
                    Box(
                        Modifier.clickable(onClick = {})//opens the item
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
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    HomeScreen()
}
