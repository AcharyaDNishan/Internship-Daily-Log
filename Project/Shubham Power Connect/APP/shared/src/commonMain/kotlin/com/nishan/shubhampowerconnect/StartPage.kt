package com.nishan.shubhampowerconnect

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nishan.shubhampowerconnect.ui.StartPageBG
import org.jetbrains.compose.resources.painterResource
import shubhampowerconnect.shared.generated.resources.Res
import shubhampowerconnect.shared.generated.resources.logophoto

@Composable
fun StartPage(
    modifier: Modifier = Modifier,
    onFirstButtonClick: () -> Unit = {},
    onSecondButtonClick: () -> Unit = {}
){
    Box(modifier = modifier.fillMaxSize()) {
        StartPageBG()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ){
            Image(
                painterResource(Res.drawable.logophoto),
                "Start Company Logo"
            )
            Spacer(Modifier.size(20.dp))
            Text(
                text = "Shubham Power",
                fontSize = 35.sp,
                fontWeight = FontWeight.Bold,
                color=Color.White
            )
            Text(
                text = "Connect",
                fontSize = 35.sp,
                fontWeight = FontWeight.Bold,
                color=Color.White
            )
            Spacer(modifier = Modifier.height(35.dp))
            Button(
                onClick = onFirstButtonClick,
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
                    text = "Log In",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color=Color.White
                )
            }
            Spacer(modifier = Modifier.height(35.dp))
            Button(
                onClick = onSecondButtonClick,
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
                    text = "Sign Up",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color=Color.White
                )
            }
        }
    }
}


@Preview(showBackground = true)
@Composable
fun startview(modifier: Modifier = Modifier) {
    StartPage(Modifier)
}
