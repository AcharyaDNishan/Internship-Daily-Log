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
import androidx.compose.runtime.LaunchedEffect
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
    adminUid: String = "",
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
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
            onClick = {
                val trimmed = name.trim()
                if (trimmed.isEmpty()) {
                    errorMessage = "Enter a category name."
                } else {
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        successMessage = null
                        try {
                            createCategory(adminUid, trimmed, false, null)
                            name = ""
                            successMessage = "Category saved."
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Could not save the category."
                        } finally {
                            isLoading = false
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = errorMessage!!,
                color = Color(0xFFFFD4D4),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = successMessage!!,
                color = Color(0xFFB9F6CA),
                fontSize = 12.sp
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
    adminUid: String = "",
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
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
            onClick = {
                val trimmed = name.trim()
                if (trimmed.isEmpty()) {
                    errorMessage = "Enter a brand name."
                } else {
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        successMessage = null
                        try {
                            createBrand(adminUid, trimmed, country.trim())
                            name = ""
                            country = ""
                            successMessage = "Brand saved."
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Could not save the brand."
                        } finally {
                            isLoading = false
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = errorMessage!!,
                color = Color(0xFFFFD4D4),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = successMessage!!,
                color = Color(0xFFB9F6CA),
                fontSize = 12.sp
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
    adminUid: String = "",
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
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
            onClick = {
                val trimmed = name.trim()
                if (trimmed.isEmpty()) {
                    errorMessage = "Enter a grade name."
                } else {
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        successMessage = null
                        try {
                            createGrade(adminUid, trimmed, false, null)
                            name = ""
                            successMessage = "Grade saved."
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Could not save the grade."
                        } finally {
                            isLoading = false
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = errorMessage!!,
                color = Color(0xFFFFD4D4),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = successMessage!!,
                color = Color(0xFFB9F6CA),
                fontSize = 12.sp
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
    adminUid: String = "",
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    var name by remember{ mutableStateOf("") }
    var price by remember{ mutableStateOf("") }
    var stock by remember{ mutableStateOf("") }
    var desc by remember{ mutableStateOf("") }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var brandId by remember { mutableStateOf<String?>(null) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var gradeId by remember { mutableStateOf<String?>(null) }
    var brands by remember { mutableStateOf<List<Brand>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var grades by remember { mutableStateOf<List<Grade>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val imageUploader = remember { SupabaseProductImageUploader() }
    val imagePickerLauncher = rememberImagePickerLauncher { bytes ->
        if (bytes != null && bytes.isNotEmpty()) {
            photoBytes = bytes
            errorMessage = null
        }
    }

    LaunchedEffect(Unit) {
        try {
            brands = listBrands()
            categories = listCategories()
            grades = listGrades()
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load the brand, category and grade lists."
        }
    }

    val brandOptions = brands.filter { it.isActive }.map { DropdownOption(it.id, it.name) }
    val categoryOptions = categoriesForBrand(categories, brandId).map { DropdownOption(it.id, it.name) }
    val gradeOptions = gradesForBrand(grades, brandId).map { DropdownOption(it.id, it.name) }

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
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Enter",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Stock",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = stock,
                onValueChange = { stock = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        if (stock.isEmpty()) {
                            Text(
                                text = "Stock quantity",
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
        Spacer(modifier = Modifier.height(35.dp))
        Row(verticalAlignment = Alignment.CenterVertically){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Choose",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Image",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            Spacer(Modifier.size(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .background(Color(0x22FFFFFF), RoundedCornerShape(4.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(4.dp))
                    .clickable { imagePickerLauncher.launch() }
            ) {
                Text(
                    text = if (photoBytes != null) {
                        "🖼️ Image selected — tap to change"
                    } else {
                        "📷 Tap to choose an image"
                    },
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Choose",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Grade",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            Spacer(Modifier.size(10.dp))
            SearchableDropdown(
                label = "Grade",
                options = gradeOptions,
                selectedId = gradeId,
                enabled = !isLoading,
                onSelect = { gradeId = it.id },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Choose",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Brand",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            Spacer(Modifier.size(10.dp))
            SearchableDropdown(
                label = "Brand",
                options = brandOptions,
                selectedId = brandId,
                enabled = !isLoading,
                onSelect = { option ->
                    brandId = option.id
                    val category = categories.firstOrNull { it.id == categoryId }
                    if (category != null && category.isBrandExclusive && category.associatedBrandId != option.id) {
                        categoryId = null
                    }
                    val grade = grades.firstOrNull { it.id == gradeId }
                    if (grade != null && grade.isBrandExclusive && grade.associatedBrandId != option.id) {
                        gradeId = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Row(){
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text("Choose",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Category",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            Spacer(Modifier.size(10.dp))
            SearchableDropdown(
                label = "Category",
                options = categoryOptions,
                selectedId = categoryId,
                enabled = !isLoading,
                onSelect = { categoryId = it.id },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = {
                val trimmedName = name.trim()
                val parsedPrice = price.trim().toDoubleOrNull()
                val parsedStock = stock.trim().toIntOrNull()
                when {
                    trimmedName.isEmpty() -> errorMessage = "Enter a product name."
                    parsedPrice == null || parsedPrice < 0 -> errorMessage = "Enter a valid price."
                    parsedStock == null || parsedStock < 0 -> errorMessage = "Enter a valid stock quantity."
                    brandId == null -> errorMessage = "Select a brand."
                    categoryId == null -> errorMessage = "Select a category."
                    gradeId == null -> errorMessage = "Select a grade."
                    else -> scope.launch {
                        isLoading = true
                        errorMessage = null
                        successMessage = null
                        try {
                            val imageUrl = photoBytes?.let { bytes ->
                                imageUploader.uploadProductImage(trimmedName, bytes)
                            } ?: ""
                            createProduct(
                                adminUid = adminUid,
                                name = trimmedName,
                                description = desc.trim(),
                                brandId = brandId!!,
                                categoryId = categoryId!!,
                                gradeId = gradeId!!,
                                price = parsedPrice,
                                imageUrl = imageUrl,
                                stockQuantity = parsedStock!!,
                            )
                            name = ""
                            price = ""
                            stock = ""
                            desc = ""
                            photoBytes = null
                            brandId = null
                            categoryId = null
                            gradeId = null
                            successMessage = "Product saved."
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Could not save the product."
                        } finally {
                            isLoading = false
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = errorMessage!!,
                color = Color(0xFFFFD4D4),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = successMessage!!,
                color = Color(0xFFB9F6CA),
                fontSize = 12.sp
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
    adminUid: String = "",
    backed: () -> Unit
){
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var rows by remember { mutableStateOf<List<CatalogListRow>>(emptyList()) }
    var brands by remember { mutableStateOf<List<Brand>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var grades by remember { mutableStateOf<List<Grade>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Product?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var sheetMessage by remember { mutableStateOf<String?>(null) }
    var isWorkingSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val codec = remember { productSheetCodec() }
    val saver = rememberSpreadsheetSaver()
    val picker = rememberSpreadsheetPicker { bytes ->
        if (bytes != null) {
            scope.launch {
                isWorkingSheet = true
                sheetMessage = null
                try {
                    val imported = codec?.decode(bytes).orEmpty()
                    var updated = 0
                    var skipped = 0
                    imported.forEach { row ->
                        val product = products.firstOrNull { it.id == row.id }
                            ?: products.firstOrNull { it.name.equals(row.name, ignoreCase = true) }
                        if (product == null) {
                            skipped++
                            return@forEach
                        }
                        try {
                            if (row.stock != product.stockQuantity) {
                                setStock(adminUid, product.id, row.stock)
                            }
                            if (row.price != product.price) {
                                updateProduct(
                                    adminUid = adminUid,
                                    id = product.id,
                                    name = product.name,
                                    description = product.description,
                                    brandId = product.brandId,
                                    categoryId = product.categoryId,
                                    gradeId = product.gradeId,
                                    price = row.price,
                                    imageUrl = product.imageUrl,
                                )
                            }
                            updated++
                        } catch (_: Exception) {
                            skipped++
                        }
                    }
                    sheetMessage = buildString {
                        append("Imported $updated product(s) from Excel.")
                        if (skipped > 0) append(" $skipped row(s) skipped.")
                    }
                    reloadKey++
                } catch (e: Exception) {
                    sheetMessage = e.message ?: "Could not read that spreadsheet."
                } finally {
                    isWorkingSheet = false
                }
            }
        }
    }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null
        try {
            products = listProducts()
            rows = products.map { it.toCatalogRow() }
            brands = listBrands()
            categories = listCategories()
            grades = listGrades()
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load products."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        inventoryChanges().collect { change ->
            products = products.map { product ->
                if (product.id == change.productId) product.copy(stockQuantity = change.quantity) else product
            }
            rows = products.map { it.toCatalogRow() }
        }
    }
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
                    if (spreadsheetFilesSupported && codec != null) {
                        Text(
                            text = if (isWorkingSheet) "Importing…" else "Import",
                            fontSize = 15.sp,
                            color = Color.Red,
                            modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                                .clickable(enabled = !isWorkingSheet) { picker.launch() }
                        )

                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = "Export",
                            fontSize = 15.sp,
                            color = Color.Red,
                            modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                                .clickable(enabled = !isWorkingSheet && products.isNotEmpty()) {
                                    val sheet = products.map { product ->
                                        ProductSheetRow(
                                            id = product.id,
                                            name = product.name,
                                            brand = product.brandName,
                                            category = product.categoryName,
                                            grade = product.gradeName,
                                            price = product.price,
                                            stock = product.stockQuantity,
                                            active = product.isActive,
                                        )
                                    }
                                    val bytes = codec?.encode(sheet)
                                    if (bytes != null) {
                                        saver.save(bytes, "products_${getCurrentTimeMillis()}.xlsx")
                                        sheetMessage = "Exported ${products.size} product(s)."
                                    }
                                }
                        )

                        Spacer(Modifier.size(10.dp))
                    }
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
        if (sheetMessage != null) {
            Text(
                text = sheetMessage!!,
                fontSize = 12.sp,
                color = Color(0xFF2D2D2D),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        CatalogListBody(
            rows = rows,
            isLoading = isLoading,
            errorMessage = errorMessage,
            emptyText = "There are no products.",
            onSelect = { row -> editing = products.firstOrNull { it.id == row.id } },
        )
    }

    editing?.let { product ->
        ProductEditDialog(
            adminUid = adminUid,
            product = product,
            brands = brands,
            categories = categories,
            grades = grades,
            onFinished = {
                editing = null
                reloadKey++
            },
            onDismiss = { editing = null },
        )
    }
}
@Composable
fun ViewAllBrands(
    modifier: Modifier= Modifier,
    adminUid: String = "",
    backed: () -> Unit
){
    var rows by remember { mutableStateOf<List<CatalogListRow>>(emptyList()) }
    var brands by remember { mutableStateOf<List<Brand>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<CatalogListRow?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null
        try {
            rows = loadCatalogRows(CatalogKind.BRAND)
            if (CatalogKind.BRAND.hasBrandAssociation) {
                brands = listBrands()
            }
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load brands."
        } finally {
            isLoading = false
        }
    }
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
        CatalogListBody(
            rows = rows,
            isLoading = isLoading,
            errorMessage = errorMessage,
            emptyText = "There are no Brands.",
            onSelect = { editing = it },
        )
    }

    editing?.let { row ->
        CatalogEditDialog(
            kind = CatalogKind.BRAND,
            adminUid = adminUid,
            row = row,
            brands = brands,
            onFinished = {
                editing = null
                reloadKey++
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
fun ViewAllGrade(
    modifier: Modifier= Modifier,
    adminUid: String = "",
    backed: () -> Unit
){
    var rows by remember { mutableStateOf<List<CatalogListRow>>(emptyList()) }
    var brands by remember { mutableStateOf<List<Brand>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<CatalogListRow?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null
        try {
            rows = loadCatalogRows(CatalogKind.GRADE)
            if (CatalogKind.GRADE.hasBrandAssociation) {
                brands = listBrands()
            }
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load grades."
        } finally {
            isLoading = false
        }
    }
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
        CatalogListBody(
            rows = rows,
            isLoading = isLoading,
            errorMessage = errorMessage,
            emptyText = "There are no Grades.",
            onSelect = { editing = it },
        )
    }

    editing?.let { row ->
        CatalogEditDialog(
            kind = CatalogKind.GRADE,
            adminUid = adminUid,
            row = row,
            brands = brands,
            onFinished = {
                editing = null
                reloadKey++
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
fun ViewAllCategory(
    modifier: Modifier= Modifier,
    adminUid: String = "",
    backed: () -> Unit
){
    var rows by remember { mutableStateOf<List<CatalogListRow>>(emptyList()) }
    var brands by remember { mutableStateOf<List<Brand>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<CatalogListRow?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null
        try {
            rows = loadCatalogRows(CatalogKind.CATEGORY)
            if (CatalogKind.CATEGORY.hasBrandAssociation) {
                brands = listBrands()
            }
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load categories."
        } finally {
            isLoading = false
        }
    }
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
        CatalogListBody(
            rows = rows,
            isLoading = isLoading,
            errorMessage = errorMessage,
            emptyText = "There are no Categories.",
            onSelect = { editing = it },
        )
    }

    editing?.let { row ->
        CatalogEditDialog(
            kind = CatalogKind.CATEGORY,
            adminUid = adminUid,
            row = row,
            brands = brands,
            onFinished = {
                editing = null
                reloadKey++
            },
            onDismiss = { editing = null },
        )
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