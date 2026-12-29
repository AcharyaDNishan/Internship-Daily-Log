package com.nishan.shubhampowerconnect


import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
private data class BrandDraft(
    val name: String = "",
    val country: String = "",
)

@Serializable
private data class AddProductDraft(
    val name: String = "",
    val price: String = "",
    val stock: String = "",
    val desc: String = "",
    val brandId: String? = null,
    val categoryId: String? = null,
    val gradeId: String? = null,
)

@Serializable
private data class BannerDraft(
    val title: String = "",
    val subtitle: String = "",
    val sortOrder: String = "0",
    val dealId: String = "",
    val isActive: Boolean = true,
)

@Composable
fun AddCategory(
    modifier: Modifier= Modifier,
    adminUid: String = "",
    view: ()-> Unit={},
    back: ()-> Unit = {}
){
    val draftStorage = rememberDraftStorage()
    val draftKey = "add_category"
    var name by remember { mutableStateOf(DraftStore.loadText(draftStorage, draftKey).orEmpty()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(name) { DraftStore.saveText(draftStorage, draftKey, name) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF93051B), Color(0xFFC41036), Color(0xFFC62A4E))))
            .safeDrawingPadding()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Cateogry",
            fontSize = 35.sp, lineHeight = 52.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Category Name:",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                        when (val result = CatalogAdminRepository.createCategory(adminUid, trimmed, false, null)) {
                            is AppResult.Success -> {
                                name = ""
                                DraftStore.clear(draftStorage, draftKey)
                                successMessage = "Category saved."
                            }
                            is AppResult.Failure -> errorMessage = result.error.message
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFFD4D4)
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = successMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp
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
                    fontSize = 16.sp, lineHeight = 24.sp,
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
                fontSize = 16.sp, lineHeight = 24.sp,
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
    val draftStorage = rememberDraftStorage()
    val draftKey = "add_brand"
    val draft = remember { DraftStore.load<BrandDraft>(draftStorage, draftKey) }
    var name by remember { mutableStateOf(draft?.name.orEmpty()) }
    var country by remember { mutableStateOf(draft?.country.orEmpty()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(name, country) {
        DraftStore.save(draftStorage, draftKey, BrandDraft(name = name, country = country))
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF93051B), Color(0xFFC41036), Color(0xFFC62A4E))))
            .safeDrawingPadding()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Brand",
            fontSize = 35.sp, lineHeight = 52.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Brand Name:",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("of Origin:",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = country,
                onValueChange = { country = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                        when (val result = CatalogAdminRepository.createBrand(adminUid, trimmed, country.trim())) {
                            is AppResult.Success -> {
                                name = ""
                                country = ""
                                DraftStore.clear(draftStorage, draftKey)
                                successMessage = "Brand saved."
                            }
                            is AppResult.Failure -> errorMessage = result.error.message
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFFD4D4)
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = successMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp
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
                    fontSize = 16.sp, lineHeight = 24.sp,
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
                fontSize = 16.sp, lineHeight = 24.sp,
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
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF93051B), Color(0xFFC41036), Color(0xFFC62A4E))))
            .safeDrawingPadding()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Grade",
            fontSize = 35.sp, lineHeight = 52.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Grade",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                        when (val result = CatalogAdminRepository.createGrade(adminUid, trimmed, false, null)) {
                            is AppResult.Success -> {
                                name = ""
                                successMessage = "Grade saved."
                            }
                            is AppResult.Failure -> errorMessage = result.error.message
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFFD4D4)
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = successMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp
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
                    fontSize = 16.sp, lineHeight = 24.sp,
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
                fontSize = 16.sp, lineHeight = 24.sp,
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
        val draftStorage = rememberDraftStorage()
    val draftKey = "add_product"
    val draft = remember { DraftStore.load<AddProductDraft>(draftStorage, draftKey) }
    var name by remember { mutableStateOf(draft?.name.orEmpty()) }
    var price by remember { mutableStateOf(draft?.price.orEmpty()) }
    var stock by remember { mutableStateOf(draft?.stock.orEmpty()) }
    var desc by remember { mutableStateOf(draft?.desc.orEmpty()) }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var brandId by remember { mutableStateOf(draft?.brandId) }
    var categoryId by remember { mutableStateOf(draft?.categoryId) }
    var gradeId by remember { mutableStateOf(draft?.gradeId) }
    LaunchedEffect(name, price, stock, desc, brandId, categoryId, gradeId) {
        DraftStore.save(
            draftStorage,
            draftKey,
            AddProductDraft(name, price, stock, desc, brandId, categoryId, gradeId),
        )
    }
    var brands by remember { mutableStateOf<List<Brand>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var grades by remember { mutableStateOf<List<Grade>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val imagePickerLauncher = rememberImagePickerLauncher { bytes ->
        if (bytes != null && bytes.isNotEmpty()) {
            photoBytes = bytes
            errorMessage = null
        }
    }

    LaunchedEffect(Unit) {
        val brandsResult = CatalogAdminRepository.listBrands()
        val categoriesResult = CatalogAdminRepository.listCategories()
        val gradesResult = CatalogAdminRepository.listGrades()
        val failure = listOf(brandsResult, categoriesResult, gradesResult)
            .filterIsInstance<AppResult.Failure>()
            .firstOrNull()
        if (failure != null) {
            errorMessage = failure.error.message
        } else {
            brands = (brandsResult as AppResult.Success).value
            categories = (categoriesResult as AppResult.Success).value
            grades = (gradesResult as AppResult.Success).value
        }
    }

    val brandOptions = brands.filter { it.isActive }.map { DropdownOption(it.id, it.name) }
    val categoryOptions = categoriesForBrand(categories, brandId).map { DropdownOption(it.id, it.name) }
    val gradeOptions = gradesForBrand(grades, brandId).map { DropdownOption(it.id, it.name) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF93051B), Color(0xFFC41036), Color(0xFFC62A4E))))
            .safeDrawingPadding()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
            .verticalScroll(rememberScrollState())
        ,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Add Products",
            fontSize = 35.sp, lineHeight = 52.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Name",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Price",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = price,
                onValueChange = { price = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Stock",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
            }
            BasicTextField(
                value = stock,
                onValueChange = { stock = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "Description",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            BasicTextField(
                value = desc,
                onValueChange = { desc = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Image",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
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
                    fontSize = 13.sp, lineHeight = 19.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Grade",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Brand",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Category",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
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
                    else -> scope.launch {
                        isLoading = true
                        errorMessage = null
                        successMessage = null
                        val imageResult = photoBytes?.let { bytes ->
                            CatalogAdminRepository.uploadProductImage(trimmedName, bytes)
                        } ?: AppResult.Success("")
                        val saveResult = when (imageResult) {
                            is AppResult.Failure -> imageResult
                            is AppResult.Success -> CatalogAdminRepository.createProduct(
                                adminUid = adminUid,
                                name = trimmedName,
                                description = desc.trim(),
                                brandId = brandId,
                                categoryId = categoryId,
                                gradeId = gradeId,
                                price = parsedPrice,
                                imageUrl = imageResult.value,
                                stockQuantity = parsedStock!!,
                            )
                        }
                        when (saveResult) {
                            is AppResult.Success -> {
                                name = ""
                                price = ""
                                stock = ""
                                desc = ""
                                photoBytes = null
                                brandId = null
                                categoryId = null
                                gradeId = null
                                DraftStore.clear(draftStorage, draftKey)
                                successMessage = "Product saved."
                            }
                            is AppResult.Failure -> errorMessage = saveResult.error.message
                        }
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
            Text(
                text = "Save",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFFD4D4)
            )
        }
        if (errorMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (successMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = successMessage!!,
                color = Color.White,
                fontSize = 12.sp, lineHeight = 18.sp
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
                    fontSize = 16.sp, lineHeight = 24.sp,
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
                fontSize = 16.sp, lineHeight = 24.sp,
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
                val decodeResult = appResultOf("Could not read that spreadsheet.") {
                    codec?.decode(bytes).orEmpty()
                }
                when (decodeResult) {
                    is AppResult.Failure -> sheetMessage = decodeResult.error.message
                    is AppResult.Success -> {
                        var updated = 0
                        var created = 0
                        var skipped = 0
                        // New rows that the sheet marks inactive, fixed up after
                        // the loop when their ids are known.
                        val hideAfterCreate = mutableListOf<String>()
                        decodeResult.value.forEach { row ->
                            val name = row.name.trim()
                            if (name.isEmpty()) {
                                skipped++
                                return@forEach
                            }
                            val product = products.firstOrNull { it.id == row.id }
                                ?: products.firstOrNull { it.name.equals(name, ignoreCase = true) }
                            // A blank cell in the sheet becomes null, so the row
                            // saves without a brand, category or grade. A sheet
                            // with all three cells blank keeps what a matched
                            // product already has.
                            val sheetHasRelations = row.brand.isNotBlank() ||
                                row.category.isNotBlank() || row.grade.isNotBlank()
                            val brandId = brands
                                .firstOrNull { it.name.equals(row.brand.trim(), ignoreCase = true) }?.id
                            val categoryId = categories
                                .firstOrNull { it.name.equals(row.category.trim(), ignoreCase = true) }?.id
                            val gradeId = grades
                                .firstOrNull { it.name.equals(row.grade.trim(), ignoreCase = true) }?.id
                            if (product == null) {
                                // A row with no match is a new product.
                                val createResult = CatalogAdminRepository.createProduct(
                                    adminUid = adminUid,
                                    name = name,
                                    description = "",
                                    brandId = brandId,
                                    categoryId = categoryId,
                                    gradeId = gradeId,
                                    price = row.price,
                                    imageUrl = "",
                                    stockQuantity = row.stock,
                                )
                                if (createResult is AppResult.Failure) {
                                    skipped++
                                } else {
                                    created++
                                    if (!row.active) hideAfterCreate += name
                                }
                                return@forEach
                            }
                            val stockResult = if (row.stock != product.stockQuantity) {
                                CatalogAdminRepository.setStock(adminUid, product.id, row.stock)
                            } else {
                                AppResult.Success(Unit)
                            }
                            val relationsChanged = sheetHasRelations && (
                                brandId != product.brandId.ifBlank { null } ||
                                    categoryId != product.categoryId.ifBlank { null } ||
                                    gradeId != product.gradeId.ifBlank { null }
                                )
                            val priceResult = when {
                                stockResult is AppResult.Failure -> stockResult
                                row.price != product.price || relationsChanged ->
                                    CatalogAdminRepository.updateProduct(
                                        adminUid = adminUid,
                                        id = product.id,
                                        name = product.name,
                                        description = product.description,
                                        brandId = if (sheetHasRelations) brandId
                                        else product.brandId.ifBlank { null },
                                        categoryId = if (sheetHasRelations) categoryId
                                        else product.categoryId.ifBlank { null },
                                        gradeId = if (sheetHasRelations) gradeId
                                        else product.gradeId.ifBlank { null },
                                        price = row.price,
                                        imageUrl = product.imageUrl,
                                        expectedVersion = product.version,
                                    )
                                else -> AppResult.Success(Unit)
                            }
                            if (priceResult is AppResult.Failure) skipped++ else updated++
                        }
                        if (hideAfterCreate.isNotEmpty()) {
                            val reloaded = CatalogAdminRepository.listProducts()
                            if (reloaded is AppResult.Success) {
                                reloaded.value
                                    .filter { product ->
                                        product.isActive && hideAfterCreate.any {
                                            it.equals(product.name, ignoreCase = true)
                                        }
                                    }
                                    .forEach { product ->
                                        CatalogAdminRepository.setProductActive(
                                            adminUid, product.id, false,
                                        )
                                    }
                            }
                        }
                        sheetMessage = buildString {
                            append("Imported ${updated + created} product(s) from Excel.")
                            if (created > 0) append(" $created added.")
                            if (skipped > 0) append(" $skipped row(s) skipped.")
                        }
                        reloadKey++
                    }
                }
                isWorkingSheet = false
            }
        }
    }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null
        val productsResult = CatalogAdminRepository.listProducts()
        val brandsResult = CatalogAdminRepository.listBrands()
        val categoriesResult = CatalogAdminRepository.listCategories()
        val gradesResult = CatalogAdminRepository.listGrades()
        val failure = listOf(productsResult, brandsResult, categoriesResult, gradesResult)
            .filterIsInstance<AppResult.Failure>()
            .firstOrNull()
        if (failure != null) {
            errorMessage = failure.error.message
        } else {
            products = (productsResult as AppResult.Success).value
            rows = products.map { it.toCatalogRow() }
            brands = (brandsResult as AppResult.Success).value
            categories = (categoriesResult as AppResult.Success).value
            grades = (gradesResult as AppResult.Success).value
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        CatalogRepository.inventoryChanges().collect { change ->
            products = products.map { product ->
                if (product.id == change.productId) product.copy(stockQuantity = change.quantity) else product
            }
            rows = products.map { it.toCatalogRow() }
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Products",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp, lineHeight = 45.sp,
                modifier = Modifier.padding(8.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    if (spreadsheetFilesSupported && codec != null) {
                        Text(
                            text = if (isWorkingSheet) "Importing…" else "Import",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                                .clickable(enabled = !isWorkingSheet) { picker.launch() }
                        )

                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = "Export",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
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
                        fontSize = 15.sp, lineHeight = 22.5.sp,
                        color = Color(0xFFB91C1C),
                        modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        if (sheetMessage != null) {
            Text(
                text = sheetMessage!!,
                fontSize = 12.sp, lineHeight = 18.sp,
                color = Color(0xFF212121),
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
        when (val result = loadCatalogRows(CatalogKind.BRAND)) {
            is AppResult.Failure -> errorMessage = result.error.message
            is AppResult.Success -> {
                rows = result.value
                if (CatalogKind.BRAND.hasBrandAssociation) {
                    when (val brandsResult = CatalogAdminRepository.listBrands()) {
                        is AppResult.Success -> brands = brandsResult.value
                        is AppResult.Failure -> errorMessage = brandsResult.error.message
                    }
                }
            }
        }
        isLoading = false
    }
    val sheetActions = rememberCatalogSheetActions(CatalogKind.BRAND, adminUid, rows, brands) {
        reloadKey++
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Brands",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp, lineHeight = 45.sp,
                modifier = Modifier.padding(8.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    if (sheetActions.supported) {
                        Text(
                            text = if (sheetActions.isWorking) "Importing…" else "Import",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                                .clickable(enabled = !sheetActions.isWorking) { sheetActions.import() }
                        )

                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = "Export",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                                .clickable(enabled = !sheetActions.isWorking && rows.isNotEmpty()) {
                                    sheetActions.export()
                                }
                        )

                        Spacer(Modifier.size(10.dp))
                    }
                    Text(
                        text = "Back",
                        fontSize = 15.sp, lineHeight = 22.5.sp,
                        color = Color(0xFFB91C1C),
                        modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        sheetActions.message?.let { message ->
            Text(
                text = message,
                fontSize = 12.sp, lineHeight = 18.sp,
                color = Color(0xFF212121),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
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
        when (val result = loadCatalogRows(CatalogKind.GRADE)) {
            is AppResult.Failure -> errorMessage = result.error.message
            is AppResult.Success -> {
                rows = result.value
                if (CatalogKind.GRADE.hasBrandAssociation) {
                    when (val brandsResult = CatalogAdminRepository.listBrands()) {
                        is AppResult.Success -> brands = brandsResult.value
                        is AppResult.Failure -> errorMessage = brandsResult.error.message
                    }
                }
            }
        }
        isLoading = false
    }
    val sheetActions = rememberCatalogSheetActions(CatalogKind.GRADE, adminUid, rows, brands) {
        reloadKey++
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Grades",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp, lineHeight = 45.sp,
                modifier = Modifier.padding(8.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    if (sheetActions.supported) {
                        Text(
                            text = if (sheetActions.isWorking) "Importing…" else "Import",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                                .clickable(enabled = !sheetActions.isWorking) { sheetActions.import() }
                        )

                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = "Export",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                                .clickable(enabled = !sheetActions.isWorking && rows.isNotEmpty()) {
                                    sheetActions.export()
                                }
                        )

                        Spacer(Modifier.size(10.dp))
                    }
                    Text(
                        text = "Back",
                        fontSize = 15.sp, lineHeight = 22.5.sp,
                        color = Color(0xFFB91C1C),
                        modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        sheetActions.message?.let { message ->
            Text(
                text = message,
                fontSize = 12.sp, lineHeight = 18.sp,
                color = Color(0xFF212121),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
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
        when (val result = loadCatalogRows(CatalogKind.CATEGORY)) {
            is AppResult.Failure -> errorMessage = result.error.message
            is AppResult.Success -> {
                rows = result.value
                if (CatalogKind.CATEGORY.hasBrandAssociation) {
                    when (val brandsResult = CatalogAdminRepository.listBrands()) {
                        is AppResult.Success -> brands = brandsResult.value
                        is AppResult.Failure -> errorMessage = brandsResult.error.message
                    }
                }
            }
        }
        isLoading = false
    }
    val sheetActions = rememberCatalogSheetActions(CatalogKind.CATEGORY, adminUid, rows, brands) {
        reloadKey++
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
    )
    {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Categories",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp, lineHeight = 45.sp,
                modifier = Modifier.padding(8.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(){
                    if (sheetActions.supported) {
                        Text(
                            text = if (sheetActions.isWorking) "Importing…" else "Import",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                                .clickable(enabled = !sheetActions.isWorking) { sheetActions.import() }
                        )

                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = "Export",
                            fontSize = 15.sp, lineHeight = 22.5.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                                .clickable(enabled = !sheetActions.isWorking && rows.isNotEmpty()) {
                                    sheetActions.export()
                                }
                        )

                        Spacer(Modifier.size(10.dp))
                    }
                    Text(
                        text = "Back",
                        fontSize = 15.sp, lineHeight = 22.5.sp,
                        color = Color(0xFFB91C1C),
                        modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                            .clickable(onClick = backed)
                    )

                    Spacer(Modifier.size(10.dp))
                }
            }
        }
        sheetActions.message?.let { message ->
            Text(
                text = message,
                fontSize = 12.sp, lineHeight = 18.sp,
                color = Color(0xFF212121),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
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
fun ManageBanners(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    back: () -> Unit = {}
) {
    var banners by remember { mutableStateOf<List<Banner>>(emptyList()) }
    var deals by remember { mutableStateOf<List<Deal>>(emptyList()) }
    val draftStorage = rememberDraftStorage()
    val draftKey = "add_banner"
    val draft = remember { DraftStore.load<BannerDraft>(draftStorage, draftKey) }
    var dealId by remember { mutableStateOf(draft?.dealId.orEmpty()) }
    var title by remember { mutableStateOf(draft?.title.orEmpty()) }
    var subtitle by remember { mutableStateOf(draft?.subtitle.orEmpty()) }
    var sortOrder by remember { mutableStateOf(draft?.sortOrder ?: "0") }
    var isActive by remember { mutableStateOf(draft?.isActive ?: true) }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(title, subtitle, sortOrder, dealId, isActive) {
        DraftStore.save(
            draftStorage,
            draftKey,
            BannerDraft(title, subtitle, sortOrder, dealId, isActive),
        )
    }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val imagePickerLauncher = rememberImagePickerLauncher { bytes ->
        if (bytes != null && bytes.isNotEmpty()) {
            photoBytes = bytes
            errorMessage = null
        }
    }

    LaunchedEffect(reloadKey) {
        isLoading = true
        when (val result = BannersRepository.listAllBanners(adminUid)) {
            is AppResult.Success -> banners = result.value
            is AppResult.Failure -> errorMessage = result.error.message
        }
        deals = DealsRepository.listAllDeals(adminUid).getOrDefault(emptyList())
        isLoading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF5F5F5))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth, 12.dp), vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Promotional Banners",
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp, lineHeight = 36.sp,
                color = Color(0xFF212121),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Back",
                fontSize = 15.sp, lineHeight = 22.5.sp,
                color = Color(0xFFD71935),
                modifier = Modifier
                    .padding(8.dp)
                    .clickable(onClick = back)
            )
        }
        Text(
            text = "Active banners rotate as a slider at the top of the home screen.",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(bottom = 12.dp)
        )

        errorMessage?.let {
            Text(
                text = it,
                color = Color(0xFFB91C1C),
                fontSize = 13.sp, lineHeight = 19.5.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        successMessage?.let {
            Text(
                text = it,
                color = Color(0xFF2E7D32),
                fontSize = 13.sp, lineHeight = 19.5.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFF5F5F5), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Column {
                Text(
                    text = "New banner",
                    fontSize = 16.sp, lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF212121)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Deal / offer text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { sortOrder = it.filter(Char::isDigit).take(4) },
                    label = { Text("Display order") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                SearchableDropdown(
                    label = "Deal (optional)",
                    options = listOf(DropdownOption("", "No deal")) +
                        deals.map { DropdownOption(it.id, it.title.ifBlank { "Untitled deal" }) },
                    selectedId = dealId,
                    onSelect = { dealId = it.id },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (photoBytes == null) "No image chosen" else "Image ready to upload",
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        color = if (photoBytes == null) Color(0xFF6B7280) else Color(0xFF2E7D32)
                    )
                    Text(
                        text = if (isActive) "Shown to customers" else "Hidden",
                        fontSize = 13.sp, lineHeight = 19.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isActive) Color(0xFF2E7D32) else Color(0xFF6B7280),
                        modifier = Modifier.clickable { isActive = !isActive }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { imagePickerLauncher.launch() },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6B7280)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Choose Image")
                    }
                    Button(
                        onClick = {
                            if (photoBytes == null) {
                                errorMessage = "Choose a banner image first."
                                return@Button
                            }
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                successMessage = null
                                val imageResult = BannersRepository.uploadBannerImage(photoBytes!!)
                                val saveResult = when (imageResult) {
                                    is AppResult.Failure -> imageResult
                                    is AppResult.Success -> BannersRepository.createBanner(
                                        adminUid = adminUid,
                                        title = title,
                                        subtitle = subtitle,
                                        imageUrl = imageResult.value,
                                        sortOrder = sortOrder.toIntOrNull() ?: 0,
                                        isActive = isActive,
                                        dealId = dealId,
                                    )
                                }
                                when (saveResult) {
                                    is AppResult.Success -> {
                                        title = ""
                                        subtitle = ""
                                        sortOrder = "0"
                                        dealId = ""
                                        isActive = true
                                        photoBytes = null
                                        DraftStore.clear(draftStorage, draftKey)
                                        successMessage = "Banner added."
                                        reloadKey++
                                    }
                                    is AppResult.Failure -> errorMessage = saveResult.error.message
                                }
                                isSaving = false
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD71935)),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color(0xFF212121),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text("Add Banner")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "All banners",
            fontSize = 18.sp, lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF212121),
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFFD71935))
            }
        } else if (banners.isEmpty()) {
            Text(
                text = "There are no banners yet.",
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color(0xFF6B7280),
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            banners.forEach { banner ->
                BannerAdminRow(
                    banner = banner,
                    adminUid = adminUid,
                    deals = deals,
                    onChanged = { reloadKey++ },
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun BannerAdminRow(
    banner: Banner,
    adminUid: String,
    deals: List<Deal>,
    onChanged: () -> Unit,
) {
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDealPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val linkedDeal = deals.firstOrNull { it.id == banner.dealId }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F5F5), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = banner.imageUrl,
                contentDescription = banner.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 84.dp, height = 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE0E0E0))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = banner.title.ifBlank { "Untitled banner" },
                    fontSize = 14.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF212121)
                )
                if (banner.subtitle.isNotBlank()) {
                    Text(
                        text = banner.subtitle,
                        fontSize = 12.sp, lineHeight = 18.sp,
                        color = Color(0xFF6B7280)
                    )
                }
                Text(
                    text = if (banner.isActive) "Active" else "Hidden",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = if (banner.isActive) Color(0xFF2E7D32) else Color(0xFF6B7280)
                )
                Text(
                    text = if (linkedDeal != null) {
                        "Deal: ${linkedDeal.title.ifBlank { "Untitled deal" }}"
                    } else {
                        "No deal linked"
                    },
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = Color(0xFF6B7280),
                )
                errorMessage?.let {
                    Text(text = it, fontSize = 11.sp, lineHeight = 16.5.sp, color = Color(0xFFB91C1C))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Link deal",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFFD71935),
                    modifier = Modifier
                        .clickable(enabled = !isBusy) { showDealPicker = true }
                        .padding(vertical = 8.dp)
                )
                Text(
                    text = if (banner.isActive) "Hide" else "Show",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFFD71935),
                    modifier = Modifier
                        .clickable(enabled = !isBusy) {
                            scope.launch {
                                isBusy = true
                                errorMessage = null
                                when (val result = BannersRepository.setBannerActive(adminUid, banner.id, !banner.isActive)) {
                                    is AppResult.Success -> onChanged()
                                    is AppResult.Failure -> errorMessage = result.error.message
                                }
                                isBusy = false
                            }
                        }
                        .padding(vertical = 8.dp)
                )
                Text(
                    text = "Delete",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFF6B7280),
                    modifier = Modifier
                        .clickable(enabled = !isBusy) {
                            errorMessage = null
                            showDeleteConfirm = true
                        }
                        .padding(vertical = 8.dp)
                )
            }
        }
    }

    if (showDealPicker) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDealPicker = false },
            title = { Text("Link a deal") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    val options = listOf(DropdownOption("", "No deal")) +
                        deals.map { DropdownOption(it.id, it.title.ifBlank { "Untitled deal" }) }
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy) {
                                    scope.launch {
                                        isBusy = true
                                        errorMessage = null
                                        when (val result = BannersRepository.setBannerDeal(adminUid, banner.id, option.id)) {
                                            is AppResult.Success -> {
                                                showDealPicker = false
                                                onChanged()
                                            }
                                            is AppResult.Failure -> errorMessage = result.error.message
                                        }
                                        isBusy = false
                                    }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (option.id == banner.dealId) "● " else "○ ",
                                fontSize = 13.sp, lineHeight = 19.5.sp,
                                color = Color(0xFFD71935)
                            )
                            Text(
                                text = option.name,
                                fontSize = 14.sp, lineHeight = 21.sp,
                                color = Color(0xFF212121)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Text(
                    text = "Close",
                    fontSize = 14.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD71935),
                    modifier = Modifier
                        .clickable { showDealPicker = false }
                        .padding(8.dp)
                )
            },
        )
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "Delete banner?",
            message = "This banner will be removed from the home page. This cannot be undone.",
            isWorking = isBusy,
            errorMessage = errorMessage,
            onConfirm = {
                scope.launch {
                    isBusy = true
                    errorMessage = null
                    when (val result = BannersRepository.deleteBanner(adminUid, banner.id)) {
                        is AppResult.Success -> {
                            showDeleteConfirm = false
                            onChanged()
                        }
                        is AppResult.Failure -> errorMessage = result.error.message
                    }
                    isBusy = false
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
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
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF93051B), Color(0xFFC41036), Color(0xFFC62A4E))))
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ){
    // Scrollable so the Save and Back buttons stay reachable when the keyboard is open.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Admin Create",
            fontSize = 35.sp, lineHeight = 52.5.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color.White)
                Text("Number:",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color=Color(0xFFFFD4D4))
            }
            BasicTextField(
                value = number,
                onValueChange = {
                    number = it.filter(Char::isDigit).take(10)
                    errorMessage = ""
                    successMessage = ""
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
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
                    fontSize = 15.sp, lineHeight = 22.5.sp,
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
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
                cursorBrush = SolidColor(Color(0xFFEC5F5F)),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (password.isEmpty()) {
                                Text(
                                    text = "Password",
                                    fontSize = 14.sp, lineHeight = 21.sp,
                                    color = Color.White
                                )
                            }
                            innerTextField()
                        }
                        Text(
                            text = if (passwordVisible) "Hide" else "Show",
                            fontSize = 13.sp, lineHeight = 19.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier
                                .clickable { passwordVisible = !passwordVisible }
                                .padding(start = 8.dp)
                        )
                    }
                }
            )
        }
        if (errorMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage,
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color(0xFFFFD4D4)
            )
        }
        if (successMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = successMessage,
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color(0xFFB9F6CA)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                if (!isValidPhoneNumber(number)) {
                    errorMessage = "Enter a 10-digit phone number"
                    return@Button
                }
                if (password.isBlank()) {
                    errorMessage = "Please set a password"
                    return@Button
                }
                if (!isValidPassword(password)) {
                    errorMessage = PASSWORD_RULE_MESSAGE
                    return@Button
                }
                scope.launch {
                    isLoading = true
                    errorMessage = ""
                    successMessage = ""
                    when (val result = AuthRepository.createAdmin(adminUid, number, password)) {
                        is AppResult.Success -> {
                            successMessage = "Admin account created."
                            number = ""
                            password = ""
                        }
                        is AppResult.Failure -> errorMessage = result.error.message
                    }
                    isLoading = false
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
                    fontSize = 16.sp, lineHeight = 24.sp,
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
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

    }
    }
}

/**
 * Random 6-digit code the admin reads to the customer over the phone. There is no
 * SMS provider, so this code is the whole reset handshake.
 */
fun generateResetCode(): String = Random.nextInt(100_000, 1_000_000).toString()

/**
 * Admin side of the forget-password flow: pick the customer's phone number,
 * generate a 6-digit code, and read it out. The code is stored server-side
 * (hashed, 15-minute expiry) so the customer's reset screen can verify it.
 */
@Composable
fun ForgetPasswordProcess(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    back: () -> Unit = {}
) {
    var number by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF93051B), Color(0xFFC41036), Color(0xFFC62A4E))))
            .safeDrawingPadding()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Forget Password",
            fontSize = 35.sp, lineHeight = 52.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Generate a 6-digit code and read it to the customer.",
            fontSize = 14.sp, lineHeight = 21.sp,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(30.dp))
        Row() {
            Spacer(Modifier.size(10.dp))
            Column() {
                Spacer(Modifier.size(10.dp))
                Text(
                    "Customer",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "Number:",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            BasicTextField(
                value = number,
                onValueChange = {
                    number = it.filter(Char::isDigit).take(10)
                    errorMessage = ""
                    successMessage = ""
                    code = ""
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, lineHeight = 27.sp, color = Color(0xFF2D2D2D)),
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
                                fontSize = 14.sp, lineHeight = 21.sp,
                                color = Color.White
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        if (code.isNotEmpty()) {
            Spacer(modifier = Modifier.height(30.dp))
            Text(
                text = "Reset code",
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = code,
                fontSize = 40.sp, lineHeight = 60.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 8.sp,
                color = Color.White,
                modifier = Modifier
                    .border(
                        width = 2.dp,
                        color = Color.White,
                        shape = RoundedCornerShape(0.dp)
                    )
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            )
        }
        if (errorMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage,
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color(0xFFFFD4D4)
            )
        }
        if (successMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = successMessage,
                fontSize = 14.sp, lineHeight = 21.sp,
                color = Color(0xFFB9F6CA)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                if (!isValidPhoneNumber(number)) {
                    errorMessage = "Enter the customer's 10-digit phone number"
                    return@Button
                }
                scope.launch {
                    isLoading = true
                    errorMessage = ""
                    successMessage = ""
                    code = ""
                    val generated = generateResetCode()
                    when (val result = AuthRepository.createResetCode(adminUid, number, generated)) {
                        is AppResult.Success -> {
                            code = generated
                            successMessage = "Valid for 15 minutes. Read this code to the customer."
                        }
                        is AppResult.Failure -> errorMessage = result.error.message
                    }
                    isLoading = false
                }
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(200.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = "Generate Code",
                    fontSize = 16.sp, lineHeight = 24.sp,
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
        ) {
            Text(
                text = "Back",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}

@Composable
fun ViewAllUsers(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    backed: () -> Unit
) {
    var users by remember { mutableStateOf<List<AdminUserRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey, adminUid) {
        isLoading = true
        errorMessage = null
        when (val result = AdminUsersRepository.listUsers(adminUid)) {
            is AppResult.Success -> users = result.value
            is AppResult.Failure -> errorMessage = result.error.message
        }
        isLoading = false
    }

    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
    ) {
        Spacer(Modifier.size(10.dp))
        Row {
            Text(
                text = "Users and Admins",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp, lineHeight = 45.sp,
                modifier = Modifier.padding(8.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back",
                    fontSize = 15.sp, lineHeight = 22.5.sp,
                    color = Color(0xFFB91C1C),
                    modifier = Modifier
                        .padding(top = 12.dp, end = 8.dp)
                        .clickable(onClick = backed)
                )
            }
        }

        val error = errorMessage
        if (error != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = error,
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFFD71935),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Retry",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFB91C1C),
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .clickable { reloadKey++ }
                )
            }
        }

        if (isLoading) {
            ListSkeleton(rows = 4, contentPadding = AppSpacing.M)
        } else {
            LazyColumn(Modifier.padding(12.dp)) {
                if (users.isEmpty()) {
                    item {
                        Text(
                            text = "There are no users yet.",
                            fontSize = 14.sp, lineHeight = 21.sp,
                            color = Color(0xFF6B7280),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    items(users) { user ->
                        val displayName = user.representativeName.trim()
                            .ifBlank { if (user.role == Roles.ADMIN) "Admin" else "Customer" }
                        val roleLabel = if (user.role == Roles.ADMIN) "Admin" else "Customer"
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .background(Color.White)
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayName,
                                    fontSize = 16.sp, lineHeight = 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF212121),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = roleLabel,
                                    fontSize = 12.sp, lineHeight = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (user.role == Roles.ADMIN) {
                                        Color(0xFFB91C1C)
                                    } else {
                                        Color(0xFF6B7280)
                                    }
                                )
                            }
                            Text(
                                text = user.phoneNumber,
                                fontSize = 14.sp, lineHeight = 21.sp,
                                color = Color(0xFF212121)
                            )
                            if (user.companyName.isNotBlank()) {
                                Text(
                                    text = user.companyName,
                                    fontSize = 12.sp, lineHeight = 18.sp,
                                    color = Color(0xFF6B7280)
                                )
                            }
                            if (user.accountStatus != "ACTIVE") {
                                Text(
                                    text = "Status: ${user.accountStatus}",
                                    fontSize = 12.sp, lineHeight = 18.sp,
                                    color = Color(0xFFD71935)
                                )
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
fun AdminFunctionView(modifier: Modifier= Modifier){
    AddAdmin(modifier = Modifier)
}
