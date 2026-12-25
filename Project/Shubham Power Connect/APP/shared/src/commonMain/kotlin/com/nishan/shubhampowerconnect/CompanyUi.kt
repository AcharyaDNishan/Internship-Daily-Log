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
    val dialer = rememberPhoneDialer()
    var members by remember(companyName) { mutableStateOf<List<CompanyMember>>(emptyList()) }
    var isLoading by remember(companyName) { mutableStateOf(true) }
    var errorMessage by remember(companyName) { mutableStateOf<String?>(null) }

    LaunchedEffect(companyName) {
        isLoading = true
        errorMessage = null
        when (val result = CompanyRepository.listCompanyMembers(companyName)) {
            is AppResult.Success -> members = result.value
            is AppResult.Failure -> errorMessage = result.error.message
        }
        isLoading = false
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
                fontSize = 20.sp, lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF212121)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "People representing this company",
                fontSize = 12.sp, lineHeight = 18.sp,
                color = Color(0xFF6B7280)
            )
            Spacer(Modifier.height(12.dp))
            when {
                isLoading -> ListSkeleton(rows = 2, contentPadding = 0.dp)

                errorMessage != null -> Text(
                    text = errorMessage.orEmpty(),
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFFD71935)
                )

                members.isEmpty() -> Text(
                    text = "No one is registered under this company yet.",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFF6B7280)
                )

                else -> LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(members) { member ->
                        Column {
                            Text(
                                text = member.representativeName
                                    .takeIf { it.isNotBlank() } ?: "Representative",
                                fontSize = 15.sp, lineHeight = 22.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF212121)
                            )
                            Text(
                                text = member.phoneNumber,
                                fontSize = 13.sp, lineHeight = 19.5.sp,
                                color = Color(0xFFD71935),
                                modifier = Modifier.clickable { dialer(member.phoneNumber) }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Close",
                fontSize = 15.sp, lineHeight = 22.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFD71935),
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
    val dialer = rememberPhoneDialer()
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
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth, 24.dp), vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Account Blacklisted",
            fontSize = 28.sp, lineHeight = 42.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        if (companyName.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = companyName,
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = reason.ifBlank { "This company has been blacklisted." },
            fontSize = 15.sp, lineHeight = 22.5.sp,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Orders are blocked until this is resolved.\nContact Shubham Power.",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("9851143617", "9761611492").forEach { number ->
                Text(
                    text = number,
                    fontSize = 14.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.clickable { dialer(number) }
                )
            }
            InfoTooltip("Tap a number to call Shubham Power.")
        }
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onLogout,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFFD71935),
            ),
            modifier = Modifier
                .width(150.dp)
                .height(50.dp)
        ) {
            Text(
                text = "Logout",
                fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFD71935)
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
        status = CompanyRepository.loadBlacklistStatus(uid).getOrNull()
        isLoading = false
    }

    val current = status
    when {
        current?.isBlacklisted == true -> CompanyBlacklistedScreen(
            modifier = modifier,
            companyName = current.companyName,
            reason = current.reason,
            onLogout = onLogout,
        )

        isLoading -> ListSkeleton(rows = 4, modifier = modifier, contentPadding = AppSpacing.L)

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
        when (val result = CompanyRepository.listCompanies(adminUid)) {
            is AppResult.Success -> companies = result.value
            is AppResult.Failure -> errorMessage = result.error.message
        }
        isLoading = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth))
    ) {
        Spacer(Modifier.size(10.dp))
        Row() {
            Text(
                text = "All Companies",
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
                        .padding(top = 12.dp, end = 16.dp)
                        .clickable(onClick = back)
                )
            }
        }
        Text(
            text = "Tap a company to blacklist it or lift its blacklist.",
            fontSize = 12.sp, lineHeight = 18.sp,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )

        val error = errorMessage
        if (error != null) {
            Text(
                text = error,
                color = Color(0xFFD71935),
                fontSize = 13.sp, lineHeight = 19.5.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        if (isLoading) {
            ListSkeleton(rows = 4, contentPadding = AppSpacing.M)
        } else {
            LazyColumn(Modifier.padding(12.dp)) {
                if (companies.isEmpty()) {
                    item {
                        Text(
                            text = "There are no companies yet.",
                            fontSize = 14.sp, lineHeight = 21.sp,
                            color = Color(0xFF6B7280),
                            modifier = Modifier.padding(12.dp)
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
                                        fontSize = 16.sp, lineHeight = 24.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF212121)
                                    )
                                    Text(
                                        text = "${company.memberCount} representative(s)",
                                        fontSize = 12.sp, lineHeight = 18.sp,
                                        color = Color(0xFF6B7280)
                                    )
                                    if (company.isBlacklisted) {
                                        Text(
                                            text = "Reason: ${company.reason}",
                                            fontSize = 12.sp, lineHeight = 18.sp,
                                            color = Color(0xFFD71935)
                                        )
                                    }
                                }
                                Text(
                                    text = if (company.isBlacklisted) {
                                        "Lift Blacklist"
                                    } else {
                                        "Blacklist"
                                    },
                                    fontSize = 13.sp, lineHeight = 19.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (company.isBlacklisted) {
                                        Color(0xFF2E7D32)
                                    } else {
                                        Color(0xFFD71935)
                                    },
                                    modifier = Modifier.padding(start = 12.dp)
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

    fun run(block: suspend () -> AppResult<Unit>) {
        scope.launch {
            isWorking = true
            errorMessage = null
            when (val result = block()) {
                is AppResult.Success -> onFinished()
                is AppResult.Failure -> errorMessage = result.error.message
            }
            isWorking = false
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
                    fontSize = 16.sp, lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${company.memberCount} representative(s) will see this reason instead of the home screen.",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = Color(0xFF6B7280),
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
                    Text(text = error, fontSize = 12.sp, lineHeight = 18.sp, color = Color(0xFFD71935))
                }
            }
        },
        confirmButton = {
            if (company.isBlacklisted) {
                TextButton(
                    onClick = {
                        run({ CompanyRepository.liftBlacklist(adminUid, company.companyName) })
                    },
                    enabled = !isWorking
                ) {
                    Text("Lift Blacklist")
                }
            } else {
                TextButton(
                    onClick = {
                        run({ CompanyRepository.blacklistCompany(adminUid, company.companyName, reason) })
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
