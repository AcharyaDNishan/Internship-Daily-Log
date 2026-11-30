package com.nishan.shubhampowerconnect.model

import kotlinx.serialization.Serializable

@Serializable
enum class AppRole {
    CUSTOMER,
    ADMIN,
    SUPERADMIN
}
