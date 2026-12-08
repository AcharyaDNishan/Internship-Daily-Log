package com.nishan.shubhampowerconnect

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.default_pp
import shubhampowerconnect.shared.generated.resources.logophoto

@Composable
fun AddCategory(
    modifier: Modifier= Modifier,
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF93051B),
                        Color(0xFFC41036),
                        Color(0xFFC62A4E)
                    )
                )
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Cateogry",
            fontSize = 35.sp,
            fontWeight = FontWeight.Bold,
            color=Color.White
        )
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("       Enter"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Category Name:",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Category",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = {  }, //save it to the database
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = view,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(75.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Box(
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "View All Category",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = back,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Back",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

    }
}

@Composable
fun AddBrand(
    modifier: Modifier= Modifier,
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF93051B),
                        Color(0xFFC41036),
                        Color(0xFFC62A4E)
                    )
                )
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Brand",
            fontSize = 35.sp,
            fontWeight = FontWeight.Bold,
            color=Color.White
        )
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("       Enter"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Brand Name:",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Brand",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(Modifier.size(30.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("    Country"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("of Origin:",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = country,
                onValueChange = { country = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (country.isEmpty()) {
                            Text(
                                text = "Country",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = {  }, //save it to the database
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = view,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(75.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Box(
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "View All Brands",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = back,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Back",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

    }
}

@Composable
fun AddGrade(
    modifier: Modifier= Modifier,
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF93051B),
                        Color(0xFFC41036),
                        Color(0xFFC62A4E)
                    )
                )
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Grade",
            fontSize = 35.sp,
            fontWeight = FontWeight.Bold,
            color=Color.White
        )
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Enter"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Grade",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Grade",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = {  }, //save it to the database
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = view,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(75.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Box(
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "View All Grades",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = back,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Back",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProduct(
    modifier: Modifier= Modifier,
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    var price by remember{ mutableStateOf("") }
    var desc by remember{ mutableStateOf("") }
    var grade by remember{ mutableStateOf("") }
    var brand by remember{ mutableStateOf("") }
    var category by remember{ mutableStateOf("") }
    var image by remember{ mutableStateOf("") }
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF93051B),
                        Color(0xFFC41036),
                        Color(0xFFC62A4E)
                    )
                )
            )
            .verticalScroll(rememberScrollState())
        ,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Products",
            fontSize = 35.sp,
            fontWeight = FontWeight.Bold,
            color=Color.White
        )
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Enter"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Name",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Name",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Enter"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Price",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = price,
                onValueChange = { price = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (price.isEmpty()) {
                            Text(
                                text = "Price",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row() {
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text(
                    "Enter",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "Description",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            BasicTextField(
                value = desc,
                onValueChange = { desc = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (desc.isEmpty()) {
                            Text(
                                text = "Descrition",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Choose"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Grade",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }

            Spacer(Modifier.size(10.dp))
            ExposedDropdownMenuBox(
                expanded = expanded2,
                onExpandedChange = { expanded2 = !expanded2 },
                modifier = Modifier.fillMaxWidth()
                    .height(45.dp)
            ) {
                OutlinedTextField(
                    value = selected1,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = TextStyle(textAlign = TextAlign.Center),
                    label = { Text("Grade", fontSize = 10.sp,color=Color.White) },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded2)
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
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Choose"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Brand",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            Spacer(Modifier.size(10.dp))
            ExposedDropdownMenuBox(
                expanded = expanded1,
                onExpandedChange = { expanded1 = !expanded1 },
                modifier = Modifier.fillMaxWidth()
                    .height(45.dp)
            ) {
                OutlinedTextField(
                    value = selected1,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = TextStyle(textAlign = TextAlign.Center),
                    label = { Text("Brand", fontSize = 10.sp,color=Color.White) },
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
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Choose"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Category",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            Spacer(Modifier.size(10.dp))
            ExposedDropdownMenuBox(
                expanded = expanded1,
                onExpandedChange = { expanded1 = !expanded1 },
                modifier = Modifier.fillMaxWidth()
                    .height(45.dp)
            ) {
                OutlinedTextField(
                    value = selected1,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = TextStyle(textAlign = TextAlign.Center),
                    label = { Text("Category", fontSize = 10.sp,color=Color.White) },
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
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = {  }, //save it to the database
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = view,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(75.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Box(
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "View All Products",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = back,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Back",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

    }
}

@Composable
fun ViewAllProducts(
    modifier: Modifier= Modifier,
    backed: () -> Unit
){
    var isempty by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize()
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Products",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    Text(
                        text = "Import",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {  })//should allow import and the import is pushed into the Table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Export",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {}) //should allow export from the table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Back",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        LazyColumn {
            if(isempty){
                item{
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp),
                        Alignment.Center
                    ) {
                        Text("There are no products.")
                    }
                }
            } else {
                item{
                    //print all the products in the Database
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = { }), //onclick should ask for delete or edit
                        Alignment.Center
                    ) {

                    }
                }
            }

        }
    }
}
@Composable
fun ViewAllBrands(
    modifier: Modifier= Modifier,
    backed: () -> Unit
){
    var isempty by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize()
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Brands",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    Text(
                        text = "Import",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {  })//should allow import and the import is pushed into the Table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Export",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {}) //should allow export from the table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Back",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        LazyColumn {
            if(isempty){
                item{
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp),
                        Alignment.Center
                    ) {
                        Text("There are no Brands.")
                    }
                }
            } else {
                item{
                    //print all the brands in the Database
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = { }), //onclick should ask for delete or edit
                        Alignment.Center
                    ) {

                    }
                }
            }

        }
    }
}

@Composable
fun ViewAllGrade(
    modifier: Modifier= Modifier,
    backed: () -> Unit
){
    var isempty by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize()
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Grades",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    Text(
                        text = "Import",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {  })//should allow import and the import is pushed into the Table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Export",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {}) //should allow export from the table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Back",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        LazyColumn {
            if(isempty){
                item{
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp),
                        Alignment.Center
                    ) {
                        Text("There are no Grades.")
                    }
                }
            } else {
                item{
                    //print all the grades in the Database
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = { }), //onclick should ask for delete or edit
                        Alignment.Center
                    ) {

                    }
                }
            }

        }
    }
}

@Composable
fun ViewAllCategory(
    modifier: Modifier= Modifier,
    backed: () -> Unit
){
    var isempty by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize()
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Categories",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    Text(
                        text = "Import",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {  })//should allow import and the import is pushed into the Table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Export",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = {}) //should allow export from the table
                    )

                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Back",
                        fontSize = 15.sp,
                        color = Color.Red,
                        modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        LazyColumn {
            if(isempty){
                item{
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp),
                        Alignment.Center
                    ) {
                        Text("There are no Categories.")
                    }
                }
            } else {
                item{
                    //print all the categories in the Database
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = { }), //onclick should ask for delete or edit
                        Alignment.Center
                    ) {

                    }
                }
            }

        }
    }
}

@Composable
fun addbanner(
    modifier: Modifier= Modifier,
    back: () -> Unit
){
    var title by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize()
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "New Banner",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back",
                    fontSize = 15.sp,
                    color = Color.Red,
                    modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                        .clickable(onClick = back)
                )
            }
            Row(){
                Text("Banner Title:")
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                    cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .drawBehind {
                            val stroke = 1.5.dp.toPx()
                            val y = size.height - stroke / 2f
                            drawLine(
                                color = Color.Black,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = stroke
                            )
                        }
                        .padding(horizontal = 8.dp),
                    decorationBox = { innerTextField ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Title",
                                    fontSize = 14.sp,
                                    color = Color.Gray
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
            Box(
                contentAlignment = Alignment.Center
            ){
                Text(
                    text = "Add Banner",
                    fontSize = 40.sp,
                    color = Color.Red,
                    modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                        .clickable(onClick = {  })// on click adds image as banner
                )
            }

        }
    }
}

@Composable
fun AddAdmin(
    modifier: Modifier= Modifier,
    adminUid: String = "",
    back: ()-> Unit = {}
){
    var number by remember{ mutableStateOf("") }
    var password by remember{ mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF93051B),
                        Color(0xFFC41036),
                        Color(0xFFC62A4E)
                    )
                )
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Admin Create",
            fontSize = 35.sp,
            fontWeight = FontWeight.Bold,
            color=Color.White
        )
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Enter"
                    ,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Number:",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = number,
                onValueChange = {
                    number = it.filter(Char::isDigit).take(10)
                    errorMessage = ""
                    successMessage = ""
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (number.isEmpty()) {
                            Text(
                                text = "Number",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Spacer(Modifier.size(30.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column(){
                Spacer(Modifier.size(30.dp))
                Text(
                    "Password:",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            BasicTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = ""
                    successMessage = ""
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2f
                        drawLine(
                            color = Color.White,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke
                        )
                    }
                    .padding(horizontal = 8.dp),
                decorationBox = { innerTextField ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (password.isEmpty()) {
                            Text(
                                text = "Password",
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        if (errorMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage,
                fontSize = 14.sp,
                color = Color.White
            )
        }
        if (successMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = successMessage,
                fontSize = 14.sp,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                if (number.isBlank()) {
                    errorMessage = "Please enter a phone number"
                    return@Button
                }
                if (password.isBlank()) {
                    errorMessage = "Please set a password"
                    return@Button
                }
                scope.launch {
                    isLoading = true
                    errorMessage = ""
                    successMessage = ""
                    try {
                        createAdminAccount(adminUid, number, password)
                        successMessage = "Admin account created."
                        number = ""
                        password = ""
                    } catch (e: Exception) {
                        errorMessage = e.message ?: "Could not create the admin account."
                    } finally {
                        isLoading = false
                    }
                }
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = "Save",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = back,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Back",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

    }
}

@Composable
fun ViewAllUsers(
    modifier: Modifier= Modifier,
    backed: () -> Unit
){
    var isempty by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize()
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Users",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Spacer(Modifier.size(10.dp))
                Text(
                    text = "Back",
                    fontSize = 15.sp,
                    color = Color.Red,
                    modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                        .clickable(onClick = backed)
                )

                Spacer(Modifier.size(10.dp))
            }
        }
        LazyColumn {
            if(isempty){
                item{
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp),
                        Alignment.Center
                    ) {
                        Text("There are no Users.")
                    }
                }
            } else {
                item{
                    //print all the users in the Database
                    Box(
                        Modifier
                            .background(
                                Color(0xFFFFFFFF)
                            )
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = { }), //onclick should ask for delete or edit
                        Alignment.Center
                    ) {

                    }
                }
            }

        }
    }
}

@Preview(showBackground = true)
@Composable
fun AdminFunctionView(modifier: Modifier= Modifier){
    AddAdmin(modifier = Modifier)
}