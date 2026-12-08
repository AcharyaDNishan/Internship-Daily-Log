package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TrackOrder(
    modifier: Modifier=Modifier,
    back:()->Unit={}
){
    val orderpresent by remember { mutableStateOf(false) }
    Column(
        Modifier.padding(top=20.dp,start=10.dp,end=10.dp)
            .fillMaxSize()
    ){
        Row() {
            Text(
                text = "Track Order",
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
        }
        LazyColumn {
            if(orderpresent){
                item{
                    Box(
                        Modifier
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable(onClick = {}),//should take to a Pop up display with an image of the inovice posted by the admin- it should have the current state {processing payment,received, item not in stock, packing, ready for delivery, on route, complete}
                    ){

                    }
                    //extract from db and fill
                }
            }else{
                item{
                    Box(
                        Modifier
                            .padding(10.dp)
                            .fillMaxWidth()
                            .height(50.dp)
                    ){
                        Text("No Order Active")
                    }
                }
            }
        }
    }
}