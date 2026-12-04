package com.nishan.shubhampowerconnect

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.collections.emptyList


@Composable
fun AdminListScreen(
    modifier: Modifier= Modifier,
    back: () -> Unit={}
) {
    var admins by remember { mutableStateOf("") }
    var adminstaus by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        if(adminstaus){
            Row() {
                Text(
                    text = "Admin List",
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
            Text(
            text = "Select a Admin to start chatroom",
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 8.dp),
        )
            if (admins.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No Admin registered yet.")
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(admins.count()) { targetUser ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    onClick = {
                                    }//appropriate function to extract names and uid to connect too.
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Admin name", //replace with names from db
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text("Chat ->", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }else{
            //make like above but there will be users messages instead and after each message is answered, the customer can close chat. only customer can see their own message
        }

    }
}

@Composable
fun ChatScreen(
) {
    /*edit and use this for chat screen all
    var messages by remember { mutableStateOf("") }
    var inputMessage by remember { mutableStateOf("") }
    DisposableEffect(chatroom.chatroomId) {
        val listener = FirebaseManager.listenToMessages(chatroom.chatroomId) { updated ->
            messages = updated
        }
        onDispose {
            listener.remove()
        }
    }

    val isCurrentUser1 = currentUser.uid == chatroom.user1Uid
    val partnerNickname = if (isCurrentUser1) chatroom.user2Nickname else chatroom.user1Nickname

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Top Header
        Surface(
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onBack) {
                    Text("< Back")
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Chat with $partnerNickname",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "Chatroom ID: ${chatroom.chatroomId}",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }
        }

        // Messages Stream
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            reverseLayout = false,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { msg ->
                val isMe = msg.userId == currentUser.uid || msg.senderNickname == currentUser.nickname
                val displayMsg = msg.msg

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
                ) {
                    Text(
                        text = msg.senderNickname,
                        fontSize = 11.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = displayMsg,
                            color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Message Input Box
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputMessage,
                onValueChange = { inputMessage = it },
                label = { Text("Type a message") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val text = inputMessage.trim()
                    if (text.isNotEmpty()) {
                        FirebaseManager.sendMessage(chatroom, currentUser, text)
                        inputMessage = ""
                    }
                },
                enabled = inputMessage.isNotBlank()
            ) {
                Text("Send")
            }
        }
    }*/
}
