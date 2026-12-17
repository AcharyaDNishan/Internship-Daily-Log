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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

/**
 * Opened by tapping the company name on the profile screen: everyone registered
 * under that company, with the name and phone number of each representative.
 */
@Composable
fun CompanyMembersDialog(
    companyName: String,
    onDismiss: () -> Unit
) {
    var members by remember(companyName) { mutableStateOf<List<CompanyMember>>(emptyList()) }
    var isLoading by remember(companyName) { mutableStateOf(true) }
    var errorMessage by remember(companyName) { mutableStateOf<String?>(null) }

    LaunchedEffect(companyName) {
        isLoading = true
        errorMessage = null
        try {
            members = listCompanyMembers(companyName)
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load the people for this company."
        } finally {
            isLoading = false
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Text(
                text = companyName,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF111827)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "People representing this company",
                fontSize = 12.sp,
                color = Color.Gray
            )
            Spacer(Modifier.height(12.dp))
            when {
                isLoading -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFF93051B),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }

                errorMessage != null -> Text(
                    text = errorMessage.orEmpty(),
                    fontSize = 13.sp,
                    color = Color(0xFF93051B)
                )

                members.isEmpty() -> Text(
                    text = "No one is registered under this company yet.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )

                else -> LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(members) { member ->
                        Column {
                            Text(
                                text = member.representativeName
                                    .takeIf { it.isNotBlank() } ?: "Representative",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF111827)
                            )
                            Text(
                                text = member.phoneNumber,
                                fontSize = 13.sp,
                                color = Color(0xFF93051B)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Close",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF93051B),
                modifier = Modifier
                    .align(Alignment.End)
                    .clickable(onClick = onDismiss)
                    .padding(4.dp)
            )
        }
    }
}

/**
 * Shown in place of the home screen when the signed-in user's company has been
 * blacklisted. The admin's reason is the point of the screen.
 */
@Composable
fun CompanyBlacklistedScreen(
    modifier: Modifier = Modifier,
    companyName: String = "",
    reason: String = "",
    onLogout: () -> Unit = {}
) {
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
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Account Blacklisted",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        if (companyName.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = companyName,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = reason.ifBlank { "This company has been blacklisted." },
            fontSize = 15.sp,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Orders are blocked until this is resolved.\nContact Shubham Power.",
            fontSize = 13.sp,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "9851143617   9761611492",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onLogout,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF93051B)),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
                .border(width = 2.dp, color = Color.White, shape = RoundedCornerShape(0.dp))
        ) {
            Text(
                text = "Logout",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}

/**
 * Loads the blacklist state for [uid]'s company and swaps the home screen for the
 * notice above when it is blacklisted. The rest of the app is untouched.
 */
@Composable
fun CompanyBlacklistGate(
    uid: String,
    modifier: Modifier = Modifier,
    onLogout: () -> Unit = {},
    content: @Composable () -> Unit
) {
    var status by remember(uid) { mutableStateOf<CompanyBlacklistStatus?>(null) }
    var isLoading by remember(uid) { mutableStateOf(uid.isNotBlank()) }

    LaunchedEffect(uid) {
        if (uid.isBlank()) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        // A failed check must not lock the customer out of the shop.
        status = try {
            loadCompanyBlacklist(uid)
        } catch (e: Exception) {
            null
        } finally {
            isLoading = false
        }
    }

    val current = status
    when {
        current?.isBlacklisted == true -> CompanyBlacklistedScreen(
            modifier = modifier,
            companyName = current.companyName,
            reason = current.reason,
            onLogout = onLogout,
        )

        isLoading -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Color(0xFF93051B))
        }

        else -> content()
    }
}

/**
 * Admin panel: every company in the database with its head count and blacklist
 * state, and a button to blacklist it (with a written reason) or remove the
 * blacklist once it is resolved.
 */
@Composable
fun ViewCompanies(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    back: () -> Unit = {}
) {
    var companies by remember { mutableStateOf<List<CompanyRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<CompanyRow?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey, adminUid) {
        isLoading = true
        errorMessage = null
        try {
            companies = listCompanies(adminUid)
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load the companies."
        } finally {
            isLoading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Companies",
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
                    modifier = Modifier
                        .padding(top = 10.dp, end = 15.dp)
                        .clickable(onClick = back)
                )
            }
        }
        Text(
            text = "Tap a company to blacklist it or lift its blacklist.",
            fontSize = 12.sp,
            color = Color.Gray,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )

        val error = errorMessage
        if (error != null) {
            Text(
                text = error,
                color = Color(0xFF93051B),
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                CircularProgressIndicator(color = Color(0xFF93051B))
            }
        } else {
            LazyColumn(Modifier.padding(10.dp)) {
                if (companies.isEmpty()) {
                    item {
                        Text(
                            text = "There are no companies yet.",
                            fontSize = 14.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    items(companies) { company ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .background(Color.White)
                                .clickable { selected = company }
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = company.companyName,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF111827)
                                    )
                                    Text(
                                        text = "${company.memberCount} representative(s)",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                    if (company.isBlacklisted) {
                                        Text(
                                            text = "Reason: ${company.reason}",
                                            fontSize = 12.sp,
                                            color = Color(0xFF93051B)
                                        )
                                    }
                                }
                                Text(
                                    text = if (company.isBlacklisted) {
                                        "Lift Blacklist"
                                    } else {
                                        "Blacklist"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (company.isBlacklisted) {
                                        Color(0xFF1B7A31)
                                    } else {
                                        Color(0xFF93051B)
                                    },
                                    modifier = Modifier.padding(start = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { company ->
        CompanyBlacklistDialog(
            adminUid = adminUid,
            company = company,
            onFinished = {
                selected = null
                reloadKey++
            },
            onDismiss = { selected = null },
        )
    }
}

@Composable
private fun CompanyBlacklistDialog(
    adminUid: String,
    company: CompanyRow,
    onFinished: () -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember(company.companyName, company.isBlacklisted) {
        mutableStateOf(company.reason)
    }
    var isWorking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun run(block: suspend () -> Unit, failure: String) {
        scope.launch {
            isWorking = true
            errorMessage = null
            try {
                block()
                onFinished()
            } catch (e: Exception) {
                errorMessage = e.message ?: failure
            } finally {
                isWorking = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = {
            Text(if (company.isBlacklisted) "Blacklisted company" else "Blacklist company")
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = company.companyName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${company.memberCount} representative(s) will see this reason instead of the home screen.",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        errorMessage = null
                    },
                    label = { Text("Reason (e.g. tax not paid)") },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth(),
                )
                val error = errorMessage
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = error, fontSize = 12.sp, color = Color(0xFF93051B))
                }
            }
        },
        confirmButton = {
            if (company.isBlacklisted) {
                TextButton(
                    onClick = {
                        run({ liftCompanyBlacklist(adminUid, company.companyName) }, "Could not remove the blacklist.")
                    },
                    enabled = !isWorking
                ) {
                    Text("Lift Blacklist")
                }
            } else {
                TextButton(
                    onClick = {
                        run(
                            { blacklistCompany(adminUid, company.companyName, reason) },
                            "Could not blacklist the company.",
                        )
                    },
                    enabled = !isWorking && reason.isNotBlank()
                ) {
                    Text("Blacklist")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) {
                Text("Cancel")
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
fun ViewCompaniesPreview(modifier: Modifier = Modifier) {
    ViewCompanies(modifier = modifier)
}
