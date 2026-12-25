package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable

/** Returns a function that opens the platform dialer with a phone number. */
@Composable
expect fun rememberPhoneDialer(): (String) -> Unit
