package com.nishan.shubhampowerconnect

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.logophoto

@Composable
fun AdminPannel(
    modifier: Modifier = Modifier,
    addcategory: () -> Unit = {},
    addproduct: () -> Unit = {},
    addgrade: () -> Unit = {},
    addbrand: () -> Unit = {},
    viewall: () -> Unit = {},
    addbanners: () -> Unit = {},
    managedeals: () -> Unit = {},
    createadmin: () -> Unit = {},
    forgetpassword: () -> Unit = {},
    viewcompany: () -> Unit = {},
    messages: () -> Unit = {},
    paymentqr: () -> Unit = {},
    deliverysettings: () -> Unit = {},
    analytics: () -> Unit = {}
){
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(brush = Brush.verticalGradient(colors = listOf(Color(0xFF93051B), Color(0xFFC41036), Color(0xFFC62A4E))))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ){
        Text(
            text = "Admin Pannel",
            fontSize = 35.sp, lineHeight = 52.5.sp,
            fontWeight = FontWeight.Bold,
            color=Color.White
        )
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = addbrand,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "+ Add Brand",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = addcategory,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "+ Add Category",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = addgrade,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "+ Add Grade",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = addproduct,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "+ Add Product",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = addbanners,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Manage Banners",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = managedeals,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Manage Deals",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = createadmin,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "+ Add New Admin",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = forgetpassword,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Forget Password Process",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = viewall,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "View Users and Admins",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = viewcompany,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "View Companies",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = messages,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Customer Messages",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        // No fill of its own: the panel's red gradient shows through, so the
        // button sits in the background instead of on top of it.
        Button(
            onClick = paymentqr,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Payment QR Code",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = analytics,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Analytics",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }
        Spacer(modifier = Modifier.height(35.dp))
        Button(
            onClick = deliverysettings,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFC41036)
            ),
            modifier = Modifier
                .width(275.dp)
                .height(50.dp)
                .border(
                    width = 2.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(0.dp)
                )
        ){
            Text(
                text = "Delivery Settings",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color=Color.White
            )
        }

    }
}

/** Shown when a non-admin account reaches an admin-only route. */
@Composable
fun AdminAccessDenied(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFFFFFF))
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Admins only",
            fontSize = 24.sp, lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFD71935)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "This area is restricted to admin accounts.",
            fontSize = 14.sp, lineHeight = 21.sp,
            color = Color(0xFF6B7280)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onBack,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD71935))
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

@Preview(showBackground = true)
@Composable
fun AdminPannelView(modifier: Modifier= Modifier){
    AdminPannel(modifier = modifier)
}
